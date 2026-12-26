package io.github.nuccig.hilohelper

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream
import javax.net.ssl.HttpsURLConnection

/** Porte de `instalar_cartas` e `baixar_cartas` (hol/rede.py). */
object Cartas {
    private val CARTAS_URL = "https://github.com/${BuildConfig.REPO}/releases/download/cards/"
    private val AGENTE = "HiLo-Helper/${BuildConfig.VERSAO} (+https://github.com/${BuildConfig.REPO})"

    /* Hoje o pacote tem 3,6 MB (5 MB aberto). Acima disto é lixo. */
    private const val MAXIMO_PACOTE = 100L * 1024 * 1024
    private const val MAXIMO_ABERTO = 200L * 1024 * 1024

    fun prontas(dados: File) = File(dados, "cartas.json").isFile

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
            if (dados.exists()) check(renomear(dados, velho)) { "não deu para mover a base antiga" }
            if (!renomear(novo, dados)) {
                if (velho.exists()) renomear(velho, dados)
                error("não deu para trocar a base de cartas")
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
}
