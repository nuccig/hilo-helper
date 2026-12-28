package io.github.nuccig.hilohelper

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.security.DigestOutputStream
import java.security.MessageDigest
import kotlin.concurrent.thread

/** Uma subclasse só nossa, como a documentação pede: expõe o que `res/xml/arquivos.xml` diz. */
class Arquivos : FileProvider()

/** Escreve em `para` o que há no endereço; os testes trocam. */
typealias Servidor = (url: String, para: OutputStream, progresso: (Long, Long) -> Unit) -> Unit

/** Porte de `programa_novo` e `instalar_programa` (hol/rede.py) e do fluxo de `procurar_programa` (hol/painel.py). */
object Programa {
    private const val ARQUIVO = "HiLo-Helper.apk"
    private const val MARCADOR = "pronto.json"               // existe enquanto há APK à espera do instalador
    private val API = "https://api.github.com/repos/${BuildConfig.REPO}/releases/latest"

    /* O APK tem 75 MB. Acima disto é lixo. */
    private const val MAXIMO_APK = 300L * 1024 * 1024
    private const val MAXIMO_RESPOSTA = 5L * 1024 * 1024
    private const val INTERVALO_CALADA = 3_600_000L

    data class Nova(val versao: String, val url: String, val sha256: String)

    enum class Fase { PROCURANDO, EM_DIA, SEM_INTERNET, NOVA, BAIXANDO, FALHOU }

    /** O que a linha do menu mostra. `porcento` -1: não se sabe. */
    data class Estado(val fase: Fase, val versao: String = "", val porcento: Int = -1)

    /** Nulo: o nome da linha. */
    var naLinha by mutableStateOf<Estado?>(null)
        private set

    private var oferta: Nova? = null
    private var buscando = false
    private var baixando = false
    private var pedida = false
    private var espera: Pair<String, File>? = null          // versão e APK baixado que o instalador ainda não viu
    private var menu: ((File) -> Unit)? = null

    /** Quando a última busca terminou bem (`SystemClock.elapsedRealtime`). Nulo: nenhuma neste processo. */
    @Volatile
    internal var buscouEm: Long? = null

    /** Para os testes: o processo é um só. */
    @Synchronized
    internal fun esquecer() {
        naLinha = null
        oferta = null
        buscouEm = null
        espera = null
        menu = null
    }

    /** O menu em primeiro plano diz como abrir o instalador; nulo, ele saiu da frente. */
    @Synchronized
    fun naFrente(instalar: ((File) -> Unit)?) {
        menu = instalar
        abrir()
    }

    /** Sob a trava. O APK sai da espera antes: o instalador pausa o menu, e fechá-lo o retoma. */
    private fun abrir() {
        val instalar = menu ?: return
        val (versao, apk) = espera ?: return
        espera = null
        File(apk.parentFile, MARCADOR).delete()
        try {
            check(apk.isFile) { "o APK sumiu do cache" }
            instalar(apk)
        } catch (e: Exception) {
            Log.w("HiLo", "instalador", e)
            naLinha = Estado(Fase.FALHOU, versao)
        }
    }

    /** Num processo novo, o APK que esperava volta à espera. Sem rede: o marcador e o sha256 bastam. */
    fun retomar(pasta: File, instalada: String = BuildConfig.VERSAO) {
        thread(name = "retomada") {
            val marcador = File(pasta, MARCADOR)
            if (!marcador.isFile) return@thread
            val achado = runCatching {                       // fora da trava: o sha256 de 75 MB demora
                val lido = JSONObject(marcador.readText())
                val numeros = numeros(lido.getString("versao"))
                val nova = Nova(numeros.joinToString("."), lido.getString("url"), lido.getString("sha256"))
                val apk = pronto(pasta, nova.versao)
                require(maior(numeros, numeros(instalada)) && sha(apk).equals(nova.sha256, ignoreCase = true))
                nova to apk
            }.getOrNull()
            synchronized(this) {
                if (baixando || espera != null || !marcador.isFile) return@synchronized
                if (achado == null) {
                    marcador.delete()
                    return@synchronized
                }
                val (nova, apk) = achado
                if (oferta == null) {                        // a busca que já respondeu vale mais
                    oferta = nova
                    naLinha = Estado(Fase.NOVA, nova.versao)
                }
                espera = nova.versao to apk
                abrir()
            }
        }
    }

    private fun numeros(versao: String) = Regex("""\d+""").findAll(versao).take(3).map { it.value.toLong() }.toList()

    /** A ordem das tuplas do Python. */
    private fun maior(a: List<Long>, b: List<Long>): Boolean {
        for ((x, y) in a.zip(b)) if (x != y) return x > y
        return a.size > b.size
    }

    /** O último release, se é maior que a versão instalada e tem o APK. */
    fun novo(release: JSONObject, instalada: String): Nova? {
        val numeros = numeros(release.getString("tag_name"))
        if (!maior(numeros, numeros(instalada))) return null
        val arquivos = release.optJSONArray("assets") ?: return null
        val apk = (0 until arquivos.length()).map(arquivos::getJSONObject).firstOrNull { it.optString("name") == ARQUIVO }
            ?: return null
        // a versão sai dos números: o texto da tag nunca vira nome de arquivo
        return Nova(numeros.joinToString("."), apk.optString("browser_download_url"),
            apk.optString("digest").removePrefix("sha256:"))
    }

    private fun doServidor(url: String, para: OutputStream, progresso: (Long, Long) -> Unit) =
        if (url == API) Rede.abrir(url, 10_000, para, MAXIMO_RESPOSTA, progresso)
        else Rede.abrir(url, 30_000, para, MAXIMO_APK, progresso)

    private fun sha(arquivo: File): String {
        val resumo = MessageDigest.getInstance("SHA-256")
        arquivo.inputStream().use { entrada ->
            val bloco = ByteArray(64 * 1024)
            while (true) {
                val n = entrada.read(bloco)
                if (n < 0) break
                resumo.update(bloco, 0, n)
            }
        }
        return hex(resumo)
    }

    private fun hex(resumo: MessageDigest) = resumo.digest().joinToString("") { "%02x".format(it) }

    /** O APK conferido. Ele só ganha o nome final depois do sha256, e o que já está pronto é conferido de novo. */
    fun baixar(
        nova: Nova, pasta: File, servidor: Servidor = ::doServidor, abrir: (File) -> OutputStream = { it.outputStream() },
        progresso: (Long, Long) -> Unit = { _, _ -> },
    ): File {
        require(nova.sha256.matches(Regex("[0-9a-fA-F]{64}"))) { "release sem sha256" }
        val pronto = pronto(pasta, nova.versao)
        if (pronto.isFile && sha(pronto).equals(nova.sha256, ignoreCase = true)) return pronto
        pronto.delete()
        pasta.mkdirs()
        val parte = File(pasta, pronto.name + ".parte")
        try {
            val resumo = MessageDigest.getInstance("SHA-256")
            abrir(parte).use { servidor(nova.url, DigestOutputStream(it, resumo), progresso) }
            require(hex(resumo).equals(nova.sha256, ignoreCase = true)) { "o arquivo baixado não confere (sha256)" }
            check(parte.renameTo(pronto)) { "não deu para renomear $parte" }
        } finally {
            parte.delete()
        }
        return pronto
    }

    private fun pronto(pasta: File, versao: String) = File(pasta, "HiLo-Helper-$versao.apk")

    fun pasta(contexto: Context) = File(contexto.cacheDir, "versoes")

    /** Sai o download parcial e todo APK que não é mais novo que o instalado. */
    @Synchronized
    fun limpar(pasta: File, instalada: String = BuildConfig.VERSAO) {
        if (baixando) return                                     // o parcial é o que está chegando
        pasta.listFiles()?.filter { !it.name.endsWith(".apk") || !maior(numeros(it.name), numeros(instalada)) }
            ?.filter { it.name != MARCADOR }?.forEach { it.delete() }
    }

    /** O instalador do sistema. Sem app que abra o arquivo, lança. */
    fun instalar(contexto: Context, apk: File) {
        val endereco = FileProvider.getUriForFile(contexto, "${contexto.packageName}.arquivos", apk)
        contexto.startActivity(
            Intent(Intent.ACTION_VIEW).setDataAndType(endereco, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /** O toque na linha: com versão na mão, baixa e instala; senão, procura. `segurar` cerca o download. */
    fun tocar(
        pasta: File, instalada: String = BuildConfig.VERSAO, servidor: Servidor = ::doServidor,
        segurar: (Boolean) -> Unit = {},
    ) {
        val fase = naLinha?.fase
        if (fase == Fase.NOVA || fase == Fase.FALHOU) atualizar(pasta, servidor, segurar)
        else buscar(aPedido = true, instalada, servidor)
    }

    /** Uma de cada vez. Sem `aPedido` ela é calada: só mostra versão nova, e não repete dentro do intervalo. */
    fun buscar(aPedido: Boolean, instalada: String = BuildConfig.VERSAO, servidor: Servidor = ::doServidor) {
        synchronized(this) {
            if (baixando) return
            if (!aPedido && buscouEm?.let { SystemClock.elapsedRealtime() - it < INTERVALO_CALADA } == true) return
            if (aPedido) {
                pedida = true
                naLinha = Estado(Fase.PROCURANDO)
            }
            if (buscando) return
            buscando = true
            pedida = aPedido
        }
        thread(name = "programa") {
            val achado = runCatching {
                val resposta = ByteArrayOutputStream()
                servidor(API, resposta) { _, _ -> }
                novo(JSONObject(resposta.toByteArray().decodeToString()), instalada)
            }
            synchronized(this) {
                buscando = false
                achado.onSuccess { nova ->
                    buscouEm = SystemClock.elapsedRealtime()
                    if (baixando) return@synchronized
                    oferta = nova
                    naLinha = when {
                        nova != null -> Estado(Fase.NOVA, nova.versao)
                        pedida -> Estado(Fase.EM_DIA)
                        else -> null
                    }
                }.onFailure {
                    Log.w("HiLo", "versão nova", it)
                    // a oferta que há (a da retomada) vale mais que o "sem internet"
                    if (pedida && !baixando) {
                        naLinha = oferta?.let { nova -> Estado(Fase.NOVA, nova.versao) } ?: Estado(Fase.SEM_INTERNET)
                    }
                }
            }
        }
    }

    private fun atualizar(pasta: File, servidor: Servidor, segurar: (Boolean) -> Unit) {
        val nova = synchronized(this) {
            val nova = oferta.takeUnless { baixando } ?: return
            baixando = true
            naLinha = Estado(Fase.BAIXANDO, nova.versao)
            nova
        }
        segurar(true)
        thread(name = "atualizacao") {
            var apk: File? = null
            try {
                apk = baixar(nova, pasta, servidor) { lido, total ->
                    if (total > 0) naLinha = Estado(Fase.BAIXANDO, nova.versao, (lido * 100 / total).toInt().coerceIn(0, 100))
                }
            } catch (e: Exception) {
                Log.w("HiLo", "atualização", e)
            } finally {
                synchronized(this) {
                    baixando = false
                    // quem cancela o instalador continua com a oferta
                    naLinha = Estado(if (apk != null) Fase.NOVA else Fase.FALHOU, nova.versao)
                    espera = apk?.let { nova.versao to it }
                    val marcador = File(pasta, MARCADOR)
                    if (apk == null) marcador.delete()
                    else runCatching {                       // disco cheio: só perde a retomada
                        marcador.writeText(
                            JSONObject().put("versao", nova.versao).put("url", nova.url).put("sha256", nova.sha256).toString(),
                        )
                    }
                    segurar(false)                           // sob a trava: não desliga o de um toque seguinte
                    abrir()
                }
            }
        }
    }
}
