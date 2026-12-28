package io.github.nuccig.hilohelper

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import io.github.nuccig.hilohelper.Textos.t
import java.io.File
import java.io.IOException
import java.math.BigDecimal
import java.math.RoundingMode
import java.nio.file.Files
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.time.DateTimeException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A sequência a partir da qual a run é boa. */
const val MARCO = 50

/** Uma run que terminou. */
data class Fim(
    val sequencia: Int,
    val pontos: Int,
    var recorde: Int? = null,               // o que o jogo mostra, já contando esta run
    var novoRecorde: Boolean = false,
    val carta: Leitura? = null,             // a carta que encerrou a run
    val resposta: Conselho? = null,         // o que o app disse nessa rodada
    val certezas: Int = 0,                  // respostas de um lado só (verde ou azul)
    val riscos: Int = 0,                    // rodadas divididas em que a run seguiu
    val pulos: Int = 0,
    val sufoco: Double? = null,             // a menor chance que o lado que saiu tinha, entre os riscos vencidos
    val segundos: Double = 0.0,
)

/** Uma linha do histórico. Coluna que não existia na época vem nula. */
data class Run(
    val quando: LocalDateTime, val sequencia: Int, val pontos: Int, val certezas: Int?, val riscos: Int?, val pulos: Int?,
    val sufoco: Double?, val segundos: Double?,
)

/** runs.csv: os números de cada run terminada. Só a tela RESULTS conta: sair no meio perde os pontos.
 *  `relogio` dá o tempo monotônico em segundos. */
class Runs(internal val arq: File, private val relogio: () -> Double = { System.nanoTime() / 1e9 }) {
    private var ultima: Pair<Int, Int>? = null
    private var fim: Fim? = null            // run já gravada, esperando a tela mostrar o recorde
    private var recorde: Int? = null
    private var resposta: Conselho? = null
    private var carta: Leitura? = null
    private var pergunta: Leitura? = null
    internal val respostas = mutableListOf<Conselho>()      // uma por rodada da run em andamento
    private var inicio = 0.0

    /** Recebe cada leitura e a resposta na tela; devolve a run que acabou de terminar. */
    @Synchronized
    fun ver(l: Leitura, resposta: Conselho? = null): Fim? {
        recorde = l.recorde ?: recorde
        val placar = ultima
        if (l.resultado && placar != null) {
            val novo = comNumeros(Fim(placar.first, placar.second, carta = carta, resposta = daRodada()))
            fim = novo
            respostas.clear()
            val antes = melhor()
            ultima = null
            carta = null
            this.resposta = null
            pergunta = null
            try {
                gravar(novo)
            } catch (e: IOException) {      // o resumo aparece mesmo assim
                Log.e("HiLo", "não gravei a run em runs.csv: ${linha(novo)}", e)
            }
            novo.novoRecorde = novo.sequencia > antes       // falta conferir com o recorde do jogo
        }
        fim?.let {
            if (l.resultado && l.recorde == null) return null        // a tela ainda está entrando
            fim = null
            // sem saber o recorde do jogo não dá para comemorar: o histórico do app pode ser mais curto
            val doJogo = recorde
            it.novoRecorde = it.novoRecorde && doJogo != null && it.sequencia >= doJogo
            it.recorde = doJogo?.let { r -> maxOf(r, it.sequencia) }
            return it
        }
        if (l.resultado) return null
        val sequencia = l.sequencia
        val pontos = l.pontos
        if (sequencia != null && pontos != null) ultima = sequencia to pontos
        if (resposta != null && resposta !== this.resposta) {
            this.resposta = resposta
            carta = null
            anotar(resposta)
        }
        if (l.ok) pergunta = l
        // entre as rodadas só a carta que acabou de sair fica na tela
        else if (l.motivo == "sem_pergunta" && !l.nome.isNullOrEmpty()) carta = l
        return null
    }

    private fun rodada(l: Leitura) = Triple(l.sequencia, l.stat, semAcento(l.nome).replace(" ", ""))

    private fun anotar(c: Conselho) {
        val l = c.leitura!!
        val sequencia = l.sequencia ?: return
        // saiu no meio e começou outra
        if (respostas.isNotEmpty() && sequencia < respostas.last().leitura!!.sequencia!!) respostas.clear()
        if (respostas.isEmpty()) inicio = relogio()
        else if (rodada(respostas.last().leitura!!) == rodada(l)) respostas.removeAt(respostas.lastIndex)    // relida
        respostas.add(c)
    }

    /** Números da run. O que aconteceu em cada rodada sai da seguinte: sequência maior é acerto; igual, pulo. */
    private fun comNumeros(f: Fim): Fim {
        var certezas = 0
        var riscos = 0
        var pulos = 0
        var sufoco: Double? = null
        for ((i, c) in respostas.withIndex()) {
            val d = respostas.getOrNull(i + 1)?.leitura
            val seq = c.leitura!!.sequencia!!
            val depois = d?.sequencia ?: f.sequencia
            if (c.veredito != "PULAR") certezas++
            if (d != null && depois == seq) pulos++
            if (c.veredito != "PULAR" || depois <= seq) continue
            riscos++
            val previsao = c.previsao!!
            if (d == null || depois != seq + 1) continue
            val valor = (if (previsao.stat == "ovr") d.ovr else d.stats[previsao.stat]) ?: continue
            if (valor == previsao.atual) continue
            val chance = if ((valor > previsao.atual) == (c.lado == "ACIMA")) c.confianca else 1 - c.confianca
            sufoco = minOf(sufoco ?: chance, chance)
        }
        return f.copy(certezas = certezas, riscos = riscos, pulos = pulos, sufoco = sufoco,
            segundos = if (respostas.isEmpty()) 0.0 else relogio() - inicio)
    }

    /** A resposta mostrada, se foi mesmo para a última pergunta: o app pode não ter respondido a tempo. */
    private fun daRodada(): Conselho? {
        val c = resposta ?: return null
        val p = pergunta ?: return null
        return c.takeIf { rodada(it.leitura!!) == rodada(p) }
    }

    private fun linha(f: Fim): String = listOf(
        LocalDateTime.now().format(QUANDO), f.sequencia, f.pontos, f.certezas, f.riscos, f.pulos,
        f.sufoco?.let { BigDecimal(it).setScale(3, RoundingMode.HALF_EVEN).toDouble() } ?: "", Math.rint(f.segundos).toLong(),
    ).joinToString(";")

    internal fun gravar(f: Fim) = synchronized(Runs) {
        arq.parentFile?.mkdirs()
        val cabecalho = COLUNAS.joinToString(";")
        val texto = if (arq.exists()) arq.readText() else ""
        val antigas = texto.lines().filter { it.isNotEmpty() }
        if (antigas.firstOrNull() == cabecalho) {
            // uma linha cortada pela metade não pode levar a nova junto
            arq.appendText((if (texto.endsWith("\n")) "" else "\n") + linha(f) + "\n")
        } else {
            // arquivo novo, ou com outras colunas: reescreve inteiro, sem perder nada
            val temp = File(arq.parentFile, arq.nameWithoutExtension + ".tmp")
            temp.writeText((listOf(cabecalho) + antigas.drop(1) + linha(f)).joinToString("\n", postfix = "\n"))
            Files.move(temp.toPath(), arq.toPath(), REPLACE_EXISTING)
        }
        versao++
    }

    /** Uma por run, da mais antiga para a mais nova. Linha estragada fica de fora. */
    fun historico(): List<Run> {
        val linhas = synchronized(Runs) {
            try {
                arq.readText().lines()
            } catch (e: IOException) {
                return emptyList()
            }
        }
        val colunas = linhas.first().split(";")
        return linhas.drop(1).mapNotNull { lerRun(colunas.zip(it.split(";")).toMap()) }
    }

    private fun lerRun(linha: Map<String, String>): Run? {
        fun <T> campo(nome: String, tipo: (String) -> T): T? = linha[nome]?.takeIf { it.isNotEmpty() }?.let(tipo)
        return try {
            Run(
                campo("quando", LocalDateTime::parse) ?: return null,
                campo("sequencia", String::toInt) ?: return null,
                campo("pontos", String::toInt) ?: return null,
                campo("certezas", String::toInt), campo("riscos", String::toInt), campo("pulos", String::toInt),
                campo("sufoco", String::toDouble), campo("segundos", String::toDouble),
            )
        } catch (e: NumberFormatException) {
            null
        } catch (e: DateTimeException) {
            null
        }
    }

    fun melhor(): Int = historico().maxOfOrNull { it.sequencia } ?: 0

    companion object {
        val COLUNAS = listOf("quando", "sequencia", "pontos", "certezas", "riscos", "pulos", "sufoco", "segundos")
        private val QUANDO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT)

        /** Soma um a cada gravação: a tela que o lê é redesenhada. Do processo, como a trava do arquivo: o serviço e a
         *  tela têm cada um o seu `Runs`. */
        var versao by mutableIntStateOf(0)
            private set
    }
}

data class Resumo(
    val runs: Int, val pontos: Long, val tempo: Double, val media: Double, val melhor: Int, val porRun: Long,
    val certezas: Int, val riscos: Int, val pulos: Int, val boas: Int, val sufoco: Double?,
)

/** Totais e médias. Runs antigas não têm certezas, riscos, pulos e tempo: ficam fora dessas somas. */
fun resumir(runs: List<Run>): Resumo {
    val pontos = runs.sumOf { it.pontos.toLong() }
    return Resumo(
        runs = runs.size, pontos = pontos, tempo = runs.sumOf { it.segundos ?: 0.0 },
        media = if (runs.isEmpty()) 0.0 else runs.sumOf { it.sequencia }.toDouble() / runs.size,
        melhor = runs.maxOfOrNull { it.sequencia } ?: 0,
        porRun = if (runs.isEmpty()) 0 else Math.rint(pontos.toDouble() / runs.size).toLong(),
        certezas = runs.sumOf { it.certezas ?: 0 }, riscos = runs.sumOf { it.riscos ?: 0 }, pulos = runs.sumOf { it.pulos ?: 0 },
        boas = runs.count { it.sequencia >= MARCO }, sufoco = runs.mapNotNull { it.sufoco }.minOrNull(),
    )
}

fun milhar(n: Number): String = "%,d".format(Locale.ROOT, n.toLong()).replace(",", t("milhar"))

/** Uma casa, com o meio para o par como o Python. Só o inglês usa ponto. */
fun decimal(v: Double): String =
    BigDecimal(v).setScale(1, RoundingMode.HALF_EVEN).toPlainString().replace(".", if (t("milhar") == ",") "." else ",")

fun duracao(s: Double): String {
    val segundos = Math.rint(s).toLong()
    val m = Math.rint(s / 60).toLong()
    return when {
        s < 60 -> "$segundos s"
        m < 60 -> "$m min"
        else -> "${m / 60} h ${(m % 60).toString().padStart(2, '0')}"
    }
}

/** `estat.data` é um formato do strftime. */
fun dataHora(quando: LocalDateTime): String = Regex("%(.)").replace(t("estat.data")) {
    val n = when (it.groupValues[1]) {
        "d" -> quando.dayOfMonth
        "m" -> quando.monthValue
        "H" -> quando.hour
        "M" -> quando.minute
        else -> error("código de data desconhecido: ${it.value}")
    }
    n.toString().padStart(2, '0')
}

fun tituloFim(f: Fim): String = t(
    when {
        f.novoRecorde -> "fim.recorde"
        f.sequencia >= 100 -> "fim.otima"
        f.sequencia >= MARCO -> "fim.boa"
        else -> "fim.titulo"
    },
)

/** Uma frase só, porque o cartão tem uma linha: recorde novo, quanto faltou, menor chance vencida. */
fun fraseFim(f: Fim): String {
    val falta = (f.recorde ?: 0) - f.sequencia
    return when {
        f.novoRecorde -> t("fim.melhor")
        falta > 0 -> t("fim.falta", "n" to falta)
        f.sufoco != null -> t("fim.sufoco", "chance" to maxOf(1L, Math.rint(f.sufoco * 100).toLong()))
        else -> ""
    }
}
