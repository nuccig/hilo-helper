package io.github.nuccig.hilohelper

import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import java.util.zip.ZipInputStream
import javax.net.ssl.HttpsURLConnection

/** Porte de `instalar_cartas`, `cartas_novas` e `baixar_cartas` (hol/rede.py). */
object Cartas {
    private val CARTAS_URL = "https://github.com/${BuildConfig.REPO}/releases/download/cards/"
    private val AGENTE = "HiLo-Helper/${BuildConfig.VERSAO} (+https://github.com/${BuildConfig.REPO})"

    /* Hoje o pacote tem 3,6 MB (5 MB aberto). Acima disto é lixo. */
    private const val MAXIMO_PACOTE = 100L * 1024 * 1024
    private const val MAXIMO_ABERTO = 200L * 1024 * 1024

    fun prontas(dados: File) = File(dados, "cartas.json").isFile

    /** Base sem o nosso `cards.json` (montada à mão): nunca é trocada. */
    private fun locais(dados: File) = prontas(dados) && !File(dados, "cards.json").exists()

    private fun versaoLocal(dados: File) =
        runCatching { JSONObject(File(dados, "cards.json").readText()).getString("versao") }.getOrDefault("")

    /* Só para a troca da pasta e para quem a lê inteira (o `Ajudante` do serviço). Nunca durante o download. */
    val troca = Any()

    /** Quantas vezes a base foi trocada: quem tem uma carregada compara com o que viu ao carregar. */
    @Volatile
    var trocas = 0
        private set

    /** Confere e troca a pasta inteira de uma vez; se algo falhar, a base antiga continua no lugar. */
    fun instalarCartas(
        pacote: ByteArray, info: JSONObject, dados: File, maximo: Long = MAXIMO_ABERTO,
        renomear: (File, File) -> Boolean = { de, para -> de.renameTo(para) },
    ) {
        val sha = MessageDigest.getInstance("SHA-256").digest(pacote).joinToString("") { "%02x".format(it) }
        require(sha.equals(info.getString("sha256"), ignoreCase = true)) { "o arquivo baixado não confere (sha256)" }
        val novo = File(dados.parentFile, "dados.novo")
        val velho = File(dados.parentFile, "dados.velho")
        novo.deleteRecursively()
        velho.deleteRecursively()
        try {
            abrirZip(pacote, novo, maximo)
            JSONObject(File(novo, "cartas.json").readText()).getJSONArray("cartas").get(0)        // vazia ou ilegível: lança
            File(novo, "cards.json").writeText(info.toString())
            synchronized(troca) {
                if (dados.exists()) check(renomear(dados, velho)) { "não deu para mover a base antiga" }
                if (!renomear(novo, dados)) {
                    if (velho.exists()) renomear(velho, dados)
                    error("não deu para trocar a base de cartas")
                }
                trocas++
            }
        } finally {
            novo.deleteRecursively()
        }
        velho.deleteRecursively()
    }

    private fun abrirZip(pacote: ByteArray, pasta: File, maximo: Long) {
        check(pasta.mkdirs()) { "não criou $pasta" }
        val raiz = pasta.canonicalPath + File.separator
        var total = 0L
        ZipInputStream(pacote.inputStream()).use { zip ->
            generateSequence { zip.nextEntry }.filterNot { it.isDirectory }.forEach { entrada ->
                val arquivo = File(pasta, entrada.name)
                require(arquivo.canonicalPath.startsWith(raiz)) { "caminho fora da pasta: ${entrada.name}" }
                arquivo.parentFile!!.mkdirs()
                arquivo.outputStream().use { total += copiar(zip, it, maximo - total) }
            }
        }
    }

    private fun copiar(de: InputStream, para: OutputStream, maximo: Long, progresso: (Long) -> Unit = {}): Long {
        val bloco = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val n = de.read(bloco)
            if (n < 0) return total
            total += n
            require(total <= maximo) { "arquivo grande demais" }
            para.write(bloco, 0, n)
            progresso(total)
        }
    }

    /** Baixa em memória. `progresso` recebe os bytes lidos e o total, ou -1 quando o servidor não diz. */
    private fun abrir(url: String, timeout: Int, progresso: (Long, Long) -> Unit = { _, _ -> }): ByteArray {
        val conexao = URL(url).openConnection() as HttpsURLConnection       // outro protocolo não passa do cast
        try {
            conexao.setRequestProperty("User-Agent", AGENTE)
            conexao.connectTimeout = timeout
            conexao.readTimeout = timeout
            check(conexao.responseCode == 200) { "HTTP ${conexao.responseCode} em $url" }
            check(conexao.url.protocol == "https") { "redirecionou para fora do HTTPS" }
            val total = conexao.contentLengthLong
            val saida = ByteArrayOutputStream()
            conexao.inputStream.use { entrada -> copiar(entrada, saida, MAXIMO_PACOTE) { progresso(it, total) } }
            return saida.toByteArray()
        } finally {
            conexao.disconnect()
        }
    }

    /** Só baixa quando não há cartas. Um de cada vez: a tela pode pedir de novo com o anterior ainda no ar. */
    @Synchronized
    fun baixarCartas(dados: File, progresso: (Long, Long) -> Unit) {
        if (prontas(dados)) return
        val info = JSONObject(abrir(CARTAS_URL + "cards.json", 5_000).decodeToString())
        instalarCartas(abrir(CARTAS_URL + "cards.zip", 30_000, progresso), info, dados)
    }

    private fun doServidor(nome: String) = abrir(CARTAS_URL + nome, if (nome.endsWith(".zip")) 30_000 else 5_000)

    /** Instala o pacote se o do servidor for mais novo. `servidor` entrega um arquivo pelo nome; os testes trocam. */
    @Synchronized
    fun atualizar(dados: File, servidor: (String) -> ByteArray = ::doServidor, aoBaixar: () -> Unit = {}) {
        if (locais(dados)) return
        val info = JSONObject(servidor("cards.json").decodeToString())
        if (info.getString("versao") <= versaoLocal(dados)) return
        aoBaixar()
        instalarCartas(servidor("cards.zip"), info, dados)
    }

    /** Segundos de espera da primeira tela depois da falha número `falhas`: 5, 10, 20 … 300. */
    fun espera(falhas: Int) = minOf(5L shl (falhas - 1).coerceIn(0, 6), 300L)

    private var fase by mutableStateOf<Pair<String, Int>?>(null)
    private var pedida by mutableStateOf(false)
    private val buscando = AtomicBoolean()

    /* O último resultado pedido: a busca calada que vem depois não o tira da linha. */
    private var respondido by mutableStateOf<Pair<String, Int>?>(null)

    private const val INTERVALO_CALADA = 3_600_000L

    /** Quando a última busca terminou bem (`SystemClock.elapsedRealtime`). Nulo: nenhuma neste processo. */
    @Volatile
    internal var buscouEm: Long? = null

    /** O que a linha "Update cards" mostra: a chave de `recado.*` e a quantidade. Nulo: o nome da linha. */
    val naLinha get() = if (pedida) fase else respondido

    /** A busca com o app aberto, uma de cada vez. Sem `aPedido` ela é calada, e não repete dentro do intervalo;
     *  tocar durante ela passa a mostrá-la. */
    fun buscar(dados: File, aPedido: Boolean, servidor: (String) -> ByteArray = ::doServidor) {
        if (!aPedido && buscouEm?.let { SystemClock.elapsedRealtime() - it < INTERVALO_CALADA } == true) return
        if (!buscando.compareAndSet(false, true)) {
            if (aPedido) pedida = true
            return
        }
        if (pedida) respondido = fase
        pedida = aPedido
        fase = "procurando_cartas" to 0
        thread(name = "cartas") {
            fase = try {
                atualizar(dados, servidor) { fase = "baixando_cartas" to 0 }
                val n = JSONObject(File(dados, "cartas.json").readText()).getJSONArray("cartas").length()
                buscouEm = SystemClock.elapsedRealtime()
                "cartas_ok" to n
            } catch (e: Exception) {
                Log.w("HiLo", "cartas novas", e)
                "cartas_erro" to 0
            } finally {
                buscando.set(false)
            }
        }
    }
}
