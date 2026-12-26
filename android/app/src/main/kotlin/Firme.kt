package io.github.nuccig.hilohelper

import org.opencv.core.Core
import org.opencv.core.Mat
import kotlin.math.max
import kotlin.math.min

/** Porte de `Firme` (hol/app.py): segura a resposta até a leitura assentar e não a troca por uma pior. */
class Firme {
    private var pergunta: Pair<String, Int>? = null
    private var resposta: Conselho? = null
    private var lida: Set<Pair<String, Set<Any?>>>? = null
    private var desde = 0.0

    fun recomecar(agora: Double) {
        resposta = null
        lida = null
        desde = agora
    }

    /** Recebe cada leitura, com a hora do quadro lido, e devolve a resposta que vale para a tela (nulo: ainda lendo). */
    fun ler(c: Conselho, agora: Double, parada: Boolean = false): Conselho? {
        val previsao = c.previsao!!
        val atual = previsao.stat to previsao.atual
        val dicas = dicas(c)
        val nova = resposta?.let { r ->
            val antigas = dicas(r)
            !dicas.all { (campo, valores) -> antigas.any { (outro, antes) -> campo == outro && valores.any { it in antes } } }
        } ?: false
        if (atual != pergunta || nova) {
            pergunta = atual
            recomecar(agora)
        }
        if (resposta == null && (dicas.size >= DICAS && (parada || dicas == lida) || dicas == lida && agora - desde >= INSISTIR)) {
            resposta = c
        }
        lida = dicas
        return resposta
    }

    /** Quando ler de novo com a tela parada: já, enquanto não há resposta; de vez em quando, se falta dica. */
    fun reler(agora: Double): Double = when {
        resposta == null -> 0.0
        lida!!.size >= DICAS -> Double.POSITIVE_INFINITY
        else -> agora + 1.0
    }

    companion object {
        private const val DICAS = 3
        private const val INSISTIR = 1.2

        /** Sem ordem e sem as não reconhecidas: França/Nova Caledônia em dúvida é igual a Nova Caledônia/França. */
        fun dicas(c: Conselho): Set<Pair<String, Set<Any?>>> = c.leitura!!.dicas.filter { it.campo != "desconhecida" }
            .map { it.campo to (listOf(it.valor) + it.alternativas).toSet() }.toSet()

        /** Os círculos das dicas não mudaram do quadro lido para o de agora: ler de novo daria o mesmo. */
        fun paradas(l: Leitura, antes: Mat, depois: Mat?): Boolean {
            if (depois == null || depois.size() != antes.size() || depois.type() != antes.type()) return false
            for (d in l.dicas) {
                val x = l.recorte[0] + d.circulo.cx.toInt()
                val y = l.recorte[1] + d.circulo.cy.toInt()
                val r = d.circulo.r.toInt()
                val y0 = max(0, y - r)
                val y1 = min(antes.rows(), y + r)
                val x0 = max(0, x - r)
                val x1 = min(antes.cols(), x + r)
                if (y1 <= y0 || x1 <= x0) continue
                val a = antes.submat(y0, y1, x0, x1)
                val b = depois.submat(y0, y1, x0, x1)
                val dif = Mat()
                Core.absdiff(a, b, dif)
                val media = Core.mean(dif).`val`.take(dif.channels()).average()
                a.release()
                b.release()
                dif.release()
                if (media > 8) return false      // o ruído do vídeo fica bem abaixo disso
            }
            return true
        }
    }
}
