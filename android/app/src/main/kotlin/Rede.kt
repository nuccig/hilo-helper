package io.github.nuccig.hilohelper

import java.io.InputStream
import java.io.OutputStream
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/** Porte de `_abrir` (hol/rede.py). */
object Rede {
    private val AGENTE = "HiLo-Helper/${BuildConfig.VERSAO} (+https://github.com/${BuildConfig.REPO})"

    fun copiar(de: InputStream, para: OutputStream, maximo: Long, progresso: (Long) -> Unit = {}): Long {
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

    /** Escreve em `para`. `progresso` recebe os bytes lidos e o total, ou -1 quando o servidor não diz. */
    fun abrir(url: String, timeout: Int, para: OutputStream, maximo: Long, progresso: (Long, Long) -> Unit = { _, _ -> }) {
        val conexao = URL(url).openConnection() as HttpsURLConnection       // outro protocolo não passa do cast
        try {
            conexao.setRequestProperty("User-Agent", AGENTE)
            conexao.connectTimeout = timeout
            conexao.readTimeout = timeout
            check(conexao.responseCode == 200) { "HTTP ${conexao.responseCode} em $url" }
            check(conexao.url.protocol == "https") { "redirecionou para fora do HTTPS" }
            val total = conexao.contentLengthLong
            conexao.inputStream.use { entrada -> copiar(entrada, para, maximo) { progresso(it, total) } }
        } finally {
            conexao.disconnect()
        }
    }
}
