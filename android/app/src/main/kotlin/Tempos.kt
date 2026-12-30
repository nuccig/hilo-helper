package io.github.nuccig.hilohelper

/*
 * Os tempos de leitura de cada resposta, para o relato. Toda hora aqui é em ns, do relógio de `System.nanoTime`
 * (o do `Image.timestamp`), e vem de fora. Nada vai para o disco.
 */

/** A resposta em andamento, como estava numa leitura. */
data class Medida(val inicio: Long, val leituras: Int = 0, val msOcr: Long = 0, val msDicas: Long = 0)

/** Segue as leituras até a resposta. Só a thread de leitura usa. */
class Cronometro {
    private var anterior = 0L                    // a captura da leitura anterior
    private var igualAte = 0L                    // a última vez, depois dela, em que a tela foi vista igual
    private var pergunta: Any? = null
    private var respondida: Any? = null
    private var medida: Medida? = null

    fun igual(agora: Long) {
        igualAte = agora
    }

    /**
     * Uma leitura, pronta ou não, do `quadro` capturado agora. Devolve o início de uma resposta que comece nela.
     * Mudança do painel depois da última vez em que a tela estava igual (`mudouEm` passa de `igualAte`): os 500 ms
     * sem captura contam, porque a tela pode ter mudado dentro deles.
     */
    fun ler(captura: Long, quadro: Long, mudouEm: Long): Long {
        val inicio = when {
            igualAte == 0L -> if (anterior == 0L) captura else anterior
            mudouEm > igualAte -> igualAte
            else -> quadro
        }
        anterior = captura
        igualAte = 0
        return inicio
    }

    /** `recomecou`: o `Firme` recomeçou nesta leitura. A mesma pergunta já respondida não conta de novo. */
    fun pronta(inicio: Long, recomecou: Boolean, pergunta: Any, msOcr: Long, msDicas: Long) {
        if (recomecou) {
            this.pergunta = pergunta
            medida = if (pergunta == respondida) null else Medida(inicio)
        }
        medida = medida?.let {
            Medida(it.inicio, it.leituras + 1, maxOf(it.msOcr, msOcr), maxOf(it.msDicas, msDicas))
        }
    }

    /** A leitura deu a resposta: o que guardar quando ela chegar ao painel. Nulo: esta pergunta já contou. */
    fun responder(): Medida? = medida?.also { respondida = pergunta }

    /** A demonstração ou a base de cartas trocou a rodada. */
    fun outraRodada() {
        respondida = null
    }
}

/** As últimas respostas. Do processo, e não do serviço: parar a leitura não as apaga. */
object Tempos {
    data class Resposta(val msTotal: Long, val leituras: Int, val msOcr: Long, val msDicas: Long, val painel: Int)

    private const val GUARDADAS = 5
    private val respostas = ArrayDeque<Resposta>()
    private val mudancas = ArrayDeque<Long>()       // as horas: o início de uma resposta é contado para trás

    val ultimas: List<Resposta> @Synchronized get() = respostas.toList()

    @Synchronized
    fun mudou(agora: Long) {
        mudancas.addLast(agora)
        if (mudancas.size > 64) mudancas.removeFirst()
    }

    /** `fim`: a hora em que o painel recebeu a resposta. */
    @Synchronized
    fun guardar(m: Medida, fim: Long): Resposta {
        val r = Resposta((fim - m.inicio) / 1_000_000, m.leituras, m.msOcr, m.msDicas,
            mudancas.count { it in m.inicio..fim })
        respostas.addLast(r)
        if (respostas.size > GUARDADAS) respostas.removeFirst()
        return r
    }

    /** Para os testes. */
    @Synchronized
    internal fun limpar() {
        respostas.clear()
        mudancas.clear()
    }
}
