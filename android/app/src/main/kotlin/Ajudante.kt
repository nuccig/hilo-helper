package io.github.nuccig.hilohelper

import android.content.Context
import org.opencv.core.Mat
import java.io.File

/** O que a leitura concluiu. Nada aqui é texto de tela: status e avisos são chaves de hol/idiomas/. */
data class Conselho(
    val pronto: Boolean = false,
    val lado: String = "",                 // ACIMA | ABAIXO: para onde a conta pende, mesmo quando o melhor é pular
    val veredito: String = "",             // ACIMA | ABAIXO | PULAR: o que fazer
    val certeza: Boolean = false,          // indica um lado e a carta da tela confere com a base
    val confianca: Double = 0.0,
    val avisos: List<Pair<String, Map<String, Any>>> = emptyList(),
    val status: String = "",               // código de "estado.<status>"
    val assinatura: List<Any?> = emptyList(),
    val leitura: Leitura? = null,
    val previsao: Previsao? = null,
)

/** Junta leitura da tela + base de cartas. Não depende de janela nem de captura. */
class Ajudante(
    contexto: Context, private val pasta: File, private val pesos: Map<String, Double> = emptyMap(),
    larguraOcr: Int = 640, notaMinima: Double = 0.50, threadsOcr: Int = 6,
) : AutoCloseable {
    val leitor = Leitor(contexto, File(pasta, "assets"), larguraOcr, notaMinima, threadsOcr)
    internal var motor = try {
        lerBase()
    } catch (e: Throwable) {
        leitor.close()
        throw e
    }
        private set

    private fun lerBase() = Motor(File(pasta, "cartas.json"), pesos)

    /** Depois de trocar a base de cartas, sem carregar de novo o leitor de texto. Trocam as duas, ou nenhuma. */
    @Synchronized
    fun recarregar() {
        val novo = lerBase()
        leitor.recarregar(File(pasta, "assets"))
        motor = novo
    }

    /** A leitura e a conta saem da mesma base: `recarregar` espera. */
    @Synchronized
    fun analisar(quadro: Mat): Conselho = analisar(leitor.ler(quadro))

    /** A parte depois da leitura, também para os testes com a leitura pronta. */
    internal fun analisar(l: Leitura): Conselho {
        if (!l.ok) return Conselho(status = l.motivo, leitura = l)
        val stat = requireNotNull(l.stat)

        val idx = motor.identificar(l.nome, l.ovr, l.pos, l.stats.ifEmpty { null })
        val carta = idx?.let { motor.carta(it) }
        // a tela não deu o número: usa o da base
        val atual = l.atual ?: carta?.get(stat) as Int? ?: return Conselho(status = "sem_numero", leitura = l)

        val reconhecidas = l.dicas.filter { it.campo != "desconhecida" }
        val dicas = reconhecidas.associate {
            it.campo to if (it.alternativas.isEmpty()) it.valor else listOf(it.valor) + it.alternativas
        }
        val prev = motor.prever(stat, atual, dicas, ordemDescarte = reconhecidas.sortedBy { it.conf }.map { it.campo },
            excluirId = carta?.get("id") as String?)

        val avisos = mutableListOf<Pair<String, Map<String, Any>>>()
        fun avisar(chave: String, vararg valores: Pair<String, Any>) = avisos.add("aviso.$chave" to mapOf(*valores))
        if (l.dicas.isEmpty()) avisar("sem_dicas")
        val desconhecidas = l.dicas.size - reconhecidas.size
        if (desconhecidas > 0) avisar("desconhecidas", "n" to desconhecidas)
        if (prev.ignoradas.isNotEmpty()) avisar("ignoradas", "campos" to prev.ignoradas.toList())
        if (prev.n == 0) avisar("sem_cartas")
        if (l.largura in 1 until 450) avisar("janela_pequena")
        // Certeza exige também que o número na tela seja o da carta na base (protege contra dígito mal lido).
        val certeza = prev.unanime && carta != null && carta[stat] == atual
        // Só indica um lado quando todas as cartas possíveis estão nele; dividiu, o melhor é pular.
        return Conselho(pronto = true, lado = prev.lado, veredito = if (prev.unanime) prev.lado else "PULAR",
            certeza = certeza, confianca = minOf(prev.confianca, 0.99), avisos = avisos,
            assinatura = l.assinatura(), leitura = l, previsao = prev)
    }

    @Synchronized
    override fun close() = leitor.close()
}
