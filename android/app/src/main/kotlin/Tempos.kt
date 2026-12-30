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
    private var falha = false                    // a última leitura falhou com a rodada na tela: a conta segue
    private var zerado = false                   // a próxima leitura pronta começa uma conta, com o `Firme` ou sem

    fun igual(agora: Long) {
        igualAte = agora
    }

    /**
     * Uma leitura, pronta ou não, do `quadro` capturado agora. Devolve o início de uma resposta que comece nela.
     * Mudança do painel depois da última vez em que a tela estava igual (`mudouEm` passa de `igualAte`): os 500 ms
     * sem captura contam, porque a tela pode ter mudado dentro deles. `porPrazo`: a releitura veio do prazo, e não
     * de uma mudança vista, então a tela pode ter mudado logo depois da captura anterior.
     */
    fun ler(captura: Long, quadro: Long, mudouEm: Long, porPrazo: Boolean = false): Long {
        val inicio = when {
            porPrazo || igualAte == 0L -> if (anterior == 0L) captura else anterior
            mudouEm > igualAte -> igualAte
            else -> quadro
        }
        anterior = captura
        igualAte = 0
        return inicio
    }

    /** `recomecou`: o `Firme` recomeçou nesta leitura. A mesma pergunta já respondida não conta de novo. */
    fun pronta(inicio: Long, recomecou: Boolean, pergunta: Any, msOcr: Long, msDicas: Long) {
        if (recomecou || zerado) {
            this.pergunta = pergunta
            medida = if (pergunta == respondida) null else medida.takeIf { falha } ?: Medida(inicio)
        }
        falha = false
        zerado = false
        somar(msOcr, msDicas)
    }

    /** A leitura falhou com a rodada provavelmente na tela: a conta segue, ou começa nela. */
    fun falhou(inicio: Long, msOcr: Long = 0, msDicas: Long = 0) {
        medida = medida ?: Medida(inicio)
        falha = true
        somar(msOcr, msDicas)
    }

    /** A leitura não achou a rodada na tela: o que estava em andamento não vale. */
    fun semRodada() {
        medida = null
        falha = false
    }

    private fun somar(msOcr: Long, msDicas: Long) {
        medida = medida?.let {
            Medida(it.inicio, it.leituras + 1, maxOf(it.msOcr, msOcr), maxOf(it.msDicas, msDicas))
        }
    }

    /** A leitura deu a resposta: o que guardar quando ela chegar ao painel. Nulo: esta pergunta já contou. */
    fun responder(): Medida? = medida?.also {
        respondida = pergunta
        medida = null
    }

    /** A tela apagou: a medida em andamento e as capturas anteriores não valem mais. */
    fun zerar() {
        anterior = 0
        igualAte = 0
        semRodada()
        zerado = true
    }

    /** A demonstração trocou a rodada. */
    fun outraRodada() {
        respondida = null
        semRodada()
    }
}

/** As últimas respostas. Do processo, e não do serviço: parar a leitura não as apaga. */
object Tempos {
    data class Resposta(val msTotal: Long, val leituras: Int, val msOcr: Long, val msDicas: Long, val painel: Int)

    private const val GUARDADAS = 5
    private val respostas = ArrayDeque<Resposta>()
    private val mudancas = ArrayDeque<Long>()       // as horas: o início de uma resposta é contado para trás

    private var arrasto: Any? = null                // o da última mudança

    val ultimas: List<Resposta> @Synchronized get() = respostas.toList()

    /** `arrasto`: o mesmo objeto do começo ao fim de um arraste, que conta uma vez, na hora do último aviso (o de soltar). */
    @Synchronized
    fun mudou(agora: Long, arrasto: Any? = null) {
        if (arrasto != null && arrasto === this.arrasto) mudancas.removeLast()
        this.arrasto = arrasto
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
        arrasto = null
    }
}
