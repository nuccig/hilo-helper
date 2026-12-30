package io.github.nuccig.hilohelper

import android.content.Context
import android.os.SystemClock
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Porte de hol/visao.py: a leitura se ancora nos textos que o OCR acha (a pergunta e a linha PAC SHO PAS DRI DEF PHY)
 * e nos círculos da aba NEXT CARD na borda direita. Os quadros são BGR.
 */
private val POSICOES = setOf("ST", "CF", "LW", "RW", "LM", "RM", "CAM", "CM", "CDM", "LB", "RB", "LWB", "RWB", "CB", "GK")
private val ROTULOS = listOf("PAC", "SHO", "PAS", "DRI", "DEF", "PHY")
private val PERGUNTA = mapOf("RATING" to "ovr", "OVERALL" to "ovr", "OVR" to "ovr", "GERAL" to "ovr", "NOTA" to "ovr",
    "PAC" to "pac", "SHO" to "sho", "PAS" to "pas", "DRI" to "dri", "DEF" to "def", "PHY" to "phy",
    "PACE" to "pac", "SHOOTING" to "sho", "PASSING" to "pas", "DRIBBLING" to "dri",
    "DEFENDING" to "def", "DEFENSE" to "def", "PHYSICAL" to "phy", "PHYSICALITY" to "phy")

private val NAO_LETRA = Regex("[^A-Z]")
private val ROTULO = Regex("PAC|SHO|PAS|DRI|DEF|PHY")
private val SO_ROTULOS = Regex("(?:PAC|SHO|PAS|DRI|DEF|PHY)+")
private val DIGITOS = Regex("\\p{Nd}+")              // o \d do Python: dígitos de qualquer alfabeto, mas não ①

private val Caixa.cx get() = (x0 + x1) / 2
private val Caixa.cy get() = (y0 + y1) / 2
private val Caixa.h get() = y1 - y0
private val Caixa.w get() = x1 - x0
private val Caixa.letras get() = texto.uppercase().replace(NAO_LETRA, "")

data class Circulo(val cx: Double, val cy: Double, val r: Double)

data class Dica(
    val campo: String,                          // tipo | clube | liga | nacao | posicao | desconhecida
    val valor: Any?,                            // id (Int), nome do tipo ou posição (String)
    val conf: Double,                           // 0..1
    val circulo: Circulo,                       // no recorte útil
    val segundo: Candidato? = null,             // 2º colocado, para depuração
    val alternativas: List<Any> = emptyList(),  // outros valores quase empatados (leitura em dúvida)
)

data class Leitura(
    var ok: Boolean = false,                    // true quando dá para aconselhar
    var motivo: String = "",                    // por que não deu: código de "estado.<motivo>" nos textos
    var stat: String? = null,                   // ovr, pac, ...
    var atual: Int? = null,                     // valor do status na carta atual
    var nome: String? = null,
    var ovr: Int? = null,
    var pos: String? = null,
    var stats: Map<String, Int> = emptyMap(),
    var dicas: List<Dica> = emptyList(),
    var sequencia: Int? = null,                 // STREAK, se lido
    var pontos: Int? = null,                    // CURRENT POINTS, se lido
    var pulos: Int? = null,                     // bolinhas acesas do painel SKIPS, se ele apareceu
    var recorde: Int? = null,                   // BEST STREAK do menu ou PERSONAL BEST do fim, se lido
    var resultado: Boolean = false,             // tela RESULTS: a run acabou e os pontos foram creditados
    var caixas: List<Caixa> = emptyList(),
    var recorte: List<Int> = listOf(0, 0, 0, 0),    // x0,y0,x1,y1 da área útil dentro do quadro
    var largura: Int = 0,                       // largura (px) da área útil: abaixo de ~450 a leitura fica frágil
) {
    fun assinatura(): List<Any?> = listOf(stat, atual, nome, ovr, dicas.map { Triple(it.campo, it.valor, it.alternativas) })
}

/** A linha de rótulos: onde está, quantos rótulos tem (`n`) e de que caixas saiu. */
data class Linha(
    val x0: Double, val x1: Double, val y0: Double, val y1: Double, val h: Double, val n: Int, val caixas: List<Caixa>,
)

class Leitor(
    private val contexto: Context, pasta: File,
    private val larguraOcr: Int = 640, private val notaMinima: Double = 0.50, threadsOcr: Int = 6,
) : AutoCloseable {
    private val ocr = Ocr(contexto, threadsOcr)
    private var banco = try {
        BancoDicas(pasta, contexto.assets)
    } catch (e: Throwable) {
        ocr.close()
        throw e
    }
    private var fechado = false
    private val memo = HashMap<ByteBuffer, List<Candidato>>()
    internal val fundo = Executors.newSingleThreadExecutor()

    /* Tempos do último quadro que chegou ao OCR, para a medição. A thread das dicas corre junto com o OCR. */
    internal var msOcr = 0L
    internal var msDicas = 0L        // círculos e imagens, na thread
    internal var msDepois = 0L       // o que ainda faltou das dicas depois do OCR e das etapas de texto

    /* Um quadro, uma troca ou o fechamento de cada vez: o banco e o OCR soltam memória nativa.
       A thread das dicas não pega este lock: `ler` espera por ela com ele na mão. */

    /** Depois de trocar a base de cartas. Se o banco novo não carrega, o antigo fica. */
    @Synchronized
    fun recarregar(pasta: File) {
        conferirAberto()
        val novo = BancoDicas(pasta, contexto.assets)
        banco.close()
        banco = novo
        esquecer()
    }

    private fun conferirAberto() = check(!fechado) { "o leitor já foi fechado" }

    internal fun esquecer() {
        memo.clear()
        ocr.esquecer()
    }

    /** A primeira inferência é ~2x mais lenta: gasta ela aqui, antes da primeira rodada. */
    @Synchronized
    fun aquecer() {
        conferirAberto()
        for ((h, w) in listOf(1280 to 592, 48 to 320)) {
            val preta = Mat.zeros(h, w, CvType.CV_8UC3)
            if (h > 48) ocr.texto(preta, larguraOcr) else soReconhecer(preta)
            preta.release()
        }
    }

    private fun soReconhecer(img: Mat?): String =
        if (img == null) "" else try {
            ocr.reconhecer(img).first
        } catch (e: Exception) {
            ""
        }

    private fun notas(rec: Mat, semNota: Set<Int> = emptySet()): List<Candidato> {
        val mini = Mat()
        Imgproc.resize(rec, mini, Size(12.0, 12.0), 0.0, 0.0, Imgproc.INTER_AREA)
        val px = bytes(mini)
        mini.release()
        val chave = ByteBuffer.wrap(ByteArray(px.size) { ((px[it].toInt() and 0xff) shr 4).toByte() })
        memo[chave]?.let { return it }                   // mesma rodada relida: não recalcula
        if (memo.size > 64) memo.clear()
        return banco.identificar(rec, semNota).also { memo[chave] = it }
    }

    /** Acha os círculos e já reconhece as imagens das dicas enquanto o OCR trabalha. */
    private fun adiantar(img: Mat): List<Circulo> {
        val inicio = SystemClock.elapsedRealtime()
        val circulos = circulos(img)
        for (circ in circulos) {
            val rec = recorteDica(img, circ) ?: continue
            if (!pareceTexto(rec)) notas(rec)
            rec.release()
        }
        msDicas = SystemClock.elapsedRealtime() - inicio
        return circulos
    }

    /** `semNota`, para os testes: itens do banco que ficam sem modelo. */
    internal fun lerDica(img: Mat, circ: Circulo, caixas: List<Caixa>, semNota: Set<Int> = emptySet()): Dica {
        val (cx, cy, r) = circ
        val dentro = caixas.filter { abs(it.cx - cx) < r * 0.9 && abs(it.cy - cy) < r * 0.8 }
        for (c in dentro) {
            val t = c.letras
            if (t in POSICOES) return Dica("posicao", t, maxOf(0.5, c.conf), circ)
        }
        val rec = recorteDica(img, circ) ?: return Dica("desconhecida", null, 0.0, circ)

        /** Só o miolo do recorte, sem `my` em cima e embaixo nem `mx` dos lados. */
        fun lerMiolo(my: Int, mx: Int): String {
            val miolo = fatia(rec, my, rec.rows() - my, mx, rec.cols() - mx)
            val t = soReconhecer(miolo).uppercase().replace(NAO_LETRA, "")
            miolo?.release()
            return t
        }
        try {
            if (pareceTexto(rec)) {
                // letras brancas no fundo escuro: é a posição (o OCR geral pode ter colado a borda da aba, "LMB")
                val m = (r * 0.22).toInt()
                val t = lerMiolo(m * 2, m)
                if (t in POSICOES) return Dica("posicao", t, 0.9, circ)
                for (c in dentro) {                  // último recurso: prefixo do que o OCR geral leu
                    val bruto = c.letras
                    for (n in intArrayOf(3, 2)) {
                        if (bruto.take(n) in POSICOES) return Dica("posicao", bruto.take(n), 0.6, circ)
                    }
                }
            }
            val notas = notas(rec, semNota)
            val melhor = notas.firstOrNull()
            if (melhor != null && melhor.nota >= notaMinima) {
                val alt = notas.drop(1).take(3)
                    .filter { it.campo == melhor.campo && melhor.nota - it.nota < MARGEM_DUVIDA }.map { it.valor }
                return Dica(melhor.campo, melhor.valor, melhor.nota, circ, notas.getOrNull(1), alt)
            }
            // sem imagem que bata: pode ser a posição que o OCR geral deixou passar
            val m = (r * 0.18).toInt()
            val t = lerMiolo(m, m)
            if (t in POSICOES) return Dica("posicao", t, 0.5, circ)
            return Dica("desconhecida", null, melhor?.nota ?: 0.0, circ, melhor)
        } finally {
            rec.release()
        }
    }

    @Synchronized
    fun ler(quadro: Mat): Leitura {
        conferirAberto()
        require(quadro.type() == CvType.CV_8UC3) {
            "o leitor só lê quadro BGR de 3 canais (CV_8UC3); veio ${CvType.typeToString(quadro.type())}"
        }
        val l = Leitura()
        val area = areaUtil(quadro)
        l.recorte = area
        val (x0, y0, x1, y1) = area
        val img = quadro.submat(y0, y1, x0, x1)
        l.largura = img.cols()
        if (img.rows() < 200 || img.cols() < 150) {
            img.release()
            l.motivo = "janela_pequena"
            return l
        }
        val adiantado = fundo.submit(Callable { adiantar(img) })
        try {
            var inicio = SystemClock.elapsedRealtime()
            val caixas = ocr.texto(img, larguraOcr)
            msOcr = SystemClock.elapsedRealtime() - inicio
            inicio = SystemClock.elapsedRealtime()
            l.caixas = caixas
            if (caixas.isEmpty()) return l.apply { motivo = "procurando" }

            val (sequencia, pontos, resultado) = placar(caixas)
            l.sequencia = sequencia
            l.pontos = pontos
            l.resultado = resultado
            l.recorde = recorde(caixas)
            l.pulos = pulos(img, caixas)

            val rot = linhaRotulos(caixas)
            l.stat = pergunta(caixas, rot)
            if (rot == null) return l.apply { motivo = "procurando" }
            if (rot.n > 6) return l.apply { motivo = "revelando" }
            l.stats = valores(caixas, rot)
            val (ovr, pos, nome) = cabecalho(caixas, rot)
            l.ovr = ovr
            l.pos = pos
            l.nome = nome
            val stat = l.stat ?: return l.apply { motivo = "sem_pergunta" }

            l.dicas = adiantado.get().map { lerDica(img, it, caixas) }
            msDepois = SystemClock.elapsedRealtime() - inicio
            if (l.dicas.isEmpty()) l.motivo = "sem_dicas"      // o app ainda dá a taxa geral, com aviso

            l.atual = if (stat == "ovr") l.ovr else l.stats[stat]
            l.ok = true                                       // o app ainda pode completar 'atual' pela base
            return l
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()                // o `get` e o `invokeAll` apagam a marca ao lançar
            throw e
        } finally {
            // a thread usa o recorte: só solta depois dela, também quando a leitura para no meio
            runCatching { semInterromper { adiantado.get() } }
            img.release()
        }
    }

    @Synchronized
    override fun close() {
        if (fechado) return
        fechado = true
        fundo.shutdown()
        banco.close()
        ocr.close()
    }

    companion object {
        private fun bytes(img: Mat) = ByteArray((img.total() * img.channels()).toInt()).also { img.get(0, 0, it) }

        /** O `img[y0:y1, x0:x1]` do numpy: corta no limite da imagem; vazio vira `null`. */
        private fun fatia(img: Mat, y0: Int, y1: Int, x0: Int, x1: Int): Mat? {
            val (a, b) = y0.coerceIn(0, img.rows()) to y1.coerceIn(0, img.rows())
            val (c, d) = x0.coerceIn(0, img.cols()) to x1.coerceIn(0, img.cols())
            return if (b > a && d > c) img.submat(a, b, c, d) else null
        }

        private fun mediana(v: List<Double>): Double = v.sorted().let { (it[(it.size - 1) / 2] + it[it.size / 2]) / 2 }

        /**
         * Acha a tela do celular dentro do quadro: tira margens lisas e, se o programa de espelhamento mostrar o celular
         * pequeno no meio da janela (barras pretas, barra de ferramentas), recorta só ele. Devolve x0, y0, x1, y1.
         */
        internal fun areaUtil(quadro: Mat): List<Int> {
            val altura = quadro.rows()
            val largura = quadro.cols()
            // colunas/linhas com desvio padrão > 8 em algum canal, sobre um pixel a cada dois (frame[::2, ::2])
            val w = (largura + 1) / 2
            val h = (altura + 1) / 2
            val somaCol = LongArray(w * 3)
            val quadCol = LongArray(w * 3)
            val somaLin = LongArray(h * 3)
            val quadLin = LongArray(h * 3)
            val linha = ByteArray(largura * 3)
            for (y in 0 until h) {
                quadro.get(y * 2, 0, linha)
                for (x in 0 until w) for (c in 0 until 3) {
                    val v = (linha[x * 6 + c].toInt() and 0xff).toLong()
                    somaCol[x * 3 + c] += v
                    quadCol[x * 3 + c] += v * v
                    somaLin[y * 3 + c] += v
                    quadLin[y * 3 + c] += v * v
                }
            }
            fun comDesenho(soma: LongArray, quad: LongArray, n: Int) = (0 until soma.size / 3).filter { i ->
                (0 until 3).any { c ->
                    val media = soma[i * 3 + c] / n.toDouble()
                    quad[i * 3 + c] / n.toDouble() - media * media > 64.0
                }
            }.map { it * 2 }

            val cols = comDesenho(somaCol, quadCol, h)
            val lins = comDesenho(somaLin, quadLin, w)
            if (cols.size < 25 || lins.size < 25) return listOf(0, 0, largura, altura)
            val x0 = cols.first()
            val y0 = lins.first()
            val x1 = minOf(largura, cols.last() + 2)
            val y1 = minOf(altura, lins.last() + 2)

            // Maior mancha "acesa" em formato de retrato = a tela do jogo.
            val sub = quadro.submat(y0, y1, x0, x1)
            val f = 320.0 / sub.cols()
            val peq = Mat()
            val alturaPeq = maxOf(8, Math.rint(sub.rows() * f).toInt())
            Imgproc.resize(sub, peq, Size(320.0, alturaPeq.toDouble()), 0.0, 0.0, Imgproc.INTER_AREA)
            sub.release()
            val px = bytes(peq)
            peq.release()
            val m = Mat(alturaPeq, 320, CvType.CV_8U)
            m.put(0, 0, ByteArray(alturaPeq * 320) { i ->
                if ((0 until 3).any { (px[i * 3 + it].toInt() and 0xff) > 34 }) 1 else 0
            })
            for ((op, lado) in listOf(Imgproc.MORPH_CLOSE to 9, Imgproc.MORPH_OPEN to 5)) {
                val nucleo = Mat.ones(lado, lado, CvType.CV_8U)
                Imgproc.morphologyEx(m, m, op, nucleo)
                nucleo.release()
            }
            var melhor: IntArray? = null
            for (e in manchas(m)) {
                val (_, _, cw, ch, area) = e
                if (ch >= 1.25 * cw && area >= 0.04 * m.total() && area >= 0.6 * cw * ch) {
                    if (melhor == null || area > melhor[4]) melhor = e
                }
            }
            m.release()
            if (melhor != null && melhor[2] < 0.92 * 320) {
                val (cx, cy, cw, ch) = melhor
                val folga = (ch * 0.15).toInt()
                val nx0 = x0 + (cx / f).toInt()
                val nx1 = x0 + Math.rint((cx + cw) / f).toInt()
                val ny0 = y0 + (maxOf(0, cy - folga) / f).toInt()
                val ny1 = y0 + Math.rint(minOf(alturaPeq, cy + ch + folga) / f).toInt()
                return listOf(nx0, ny0, minOf(largura, nx1), minOf(altura, ny1))
            }
            return listOf(x0, y0, x1, y1)
        }

        /** connectedComponentsWithStats sem o fundo: x, y, largura, altura e área de cada mancha. */
        private fun manchas(mascara: Mat): List<IntArray> {
            val rotulos = Mat()
            val est = Mat()
            val centros = Mat()
            val n = Imgproc.connectedComponentsWithStats(mascara, rotulos, est, centros, 8)
            val saida = (1 until n).map { k -> IntArray(5).also { est.get(k, 0, it) } }
            listOf(rotulos, est, centros).forEach { it.release() }
            return saida
        }

        /** Dica de posição = poucas letras brancas sobre fundo escuro (sem cor). */
        internal fun pareceTexto(rec: Mat): Boolean {
            val m = (minOf(rec.rows(), rec.cols()) * 0.18).toInt()
            val miolo = fatia(rec, m, rec.rows() - m, m, rec.cols() - m) ?: return false
            val hsv = Mat()
            Imgproc.cvtColor(miolo, hsv, Imgproc.COLOR_BGR2HSV)
            miolo.release()
            val px = bytes(hsv)
            hsv.release()
            val n = px.size / 3
            val brilho = IntArray(n) { px[it * 3 + 2].toInt() and 0xff }
            val claros = (0 until n).filter { brilho[it] > 150 }
            val claro = claros.size / n.toDouble()
            if (claro < 0.04 || claro > 0.55) return false
            val saturacao = mediana(claros.map { (px[it * 3 + 1].toInt() and 0xff).toDouble() })
            return saturacao < 40 && brilho.count { it < 70 } / n.toDouble() > 0.35
        }

        /** Caixas da linha PAC SHO PAS DRI DEF PHY (pode vir em mais de uma caixa). */
        internal fun linhaRotulos(caixas: List<Caixa>): Linha? {
            fun achados(c: Caixa) = ROTULO.findAll(c.letras).map { it.value }.toList()
            fun junta(grupo: List<Caixa>, h: Double, n: (Double) -> Int): Linha {
                val x0 = grupo.minOf { it.x0 }
                val x1 = grupo.maxOf { it.x1 }
                return Linha(x0, x1, grupo.minOf { it.y0 }, grupo.maxOf { it.y1 }, h, n(x1 - x0), grupo)
            }

            val linha = mutableListOf<Pair<Caixa, List<String>>>()
            for (c in caixas) {
                val letras = c.letras                               // o OCR às vezes cola: "PACSHO PAS"
                val achados = achados(c)
                if (SO_ROTULOS.matches(letras) && DIGITOS.find(c.texto) == null) {
                    linha += c to achados
                } else if (achados.toSet().size >= 3 && letras.length <= 20) {
                    // imagem ruim: o OCR errou um ou dois rótulos ("DR D4F"), mas é a linha inteira
                    linha += c to ROTULOS
                }
            }
            if (linha.isEmpty()) {
                // último recurso (imagem muito ruim): pedaços soltos com pelo menos um rótulo cada,
                // na mesma altura, que juntos somem 3 ou mais rótulos diferentes
                val soltos = caixas.filter { achados(it).isNotEmpty() && it.letras.length <= 20 }
                for (ref in soltos) {
                    val grupo = soltos.filter { abs(it.cy - ref.cy) < ref.h * 0.8 }
                    if (grupo.flatMap(::achados).toSet().size >= 3) {
                        val tela = caixas.maxOf { it.x1 }
                        return junta(grupo, ref.h) { if (it > 0.62 * tela) 12 else 6 }      // largo demais = duas cartas
                    }
                }
                return null
            }
            // fica com o grupo de mesma altura que tiver mais rótulos
            linha.sortByDescending { it.second.size }
            val ref = linha[0].first
            val grupo = linha.filter { abs(it.first.cy - ref.cy) < ref.h * 0.8 }
            // Duas cartas na tela repetem rótulo. Sem repetição é uma só, mesmo que a soma passe de 6: a linha lida pela metade
            // ("DRI9DEF PHY") conta como inteira e se somaria aos outros pedaços, e a rodada toda pareceria revelação.
            val lidos = grupo.flatMap { achados(it.first) }
            val total = if (lidos.size > lidos.toSet().size) grupo.sumOf { it.second.size } else 6
            return junta(grupo.map { it.first }, ref.h) { total }
        }

        /** (sequência, pontos, é a tela RESULTS), cada número null se não lido. Ignora BEST/AVERAGE/WIN STREAK, do menu e do fim. */
        internal fun placar(caixas: List<Caixa>): Triple<Int?, Int?, Boolean> {
            fun embaixo(rotulo: String, numero: Regex): Int? {
                for (c in caixas) {
                    if (c.letras != rotulo) continue
                    val emb = caixas.mapNotNull { o ->
                        val m = if (o !== c) numero.matchEntire(o.texto) else null
                        if (m != null && o.cy - c.cy > 0 && o.cy - c.cy < c.h * 3.5 && abs(o.cx - c.cx) < c.w * 0.7) {
                            o.cy to m.groupValues[1]
                        } else null
                    }
                    val primeiro = emb.minWithOrNull(compareBy<Pair<Double, String>>({ it.first }, { it.second })) ?: continue
                    return DIGITOS.findAll(primeiro.second).joinToString("") { it.value }.toIntOrNull()
                }
                return null
            }
            val rotulos = caixas.mapTo(HashSet()) { it.letras }
            return Triple(embaixo("STREAK", Regex("(\\p{Nd}{1,4})")),
                embaixo("CURRENTPOINTS", Regex("\\P{Nd}{0,2}(\\p{Nd}{1,3}(?:[.,]?\\p{Nd}{3})*)")),
                "RESULTS" in rotulos && listOf("WINSTREAK", "PERSONALBEST", "LTMPOINTS").any { it in rotulos })  // entram um a um
        }

        /** BEST STREAK tem o número embaixo; PERSONAL BEST, ao lado. */
        internal fun recorde(caixas: List<Caixa>): Int? {
            val numero = Regex("\\p{Nd}{1,4}")
            for (c in caixas) {
                val rotulo = c.letras
                for (o in caixas) {
                    if (numero.matches(o.texto) && (
                            rotulo == "BESTSTREAK" && o.cy - c.cy > 0 && o.cy - c.cy < c.h * 3.5 && abs(o.cx - c.cx) < c.w * 0.7
                                || rotulo == "PERSONALBEST" && abs(o.cy - c.cy) < c.h && o.x0 - c.x1 > 0 && o.x0 - c.x1 < c.w)
                    ) return o.texto.toInt()
                }
            }
            return null
        }

        /** Conta as bolinhas acesas (laranja) logo abaixo da palavra SKIPS. */
        internal fun pulos(img: Mat, caixas: List<Caixa>): Int? {
            val c = caixas.firstOrNull { it.letras == "SKIPS" } ?: return null
            val rec = fatia(img, c.y1.toInt(), (c.y1 + c.h * 1.7).toInt(),
                maxOf(0.0, c.cx - c.w * 0.7).toInt(), (c.cx + c.w * 0.8).toInt()) ?: return null
            val hsv = Mat()
            Imgproc.cvtColor(rec, hsv, Imgproc.COLOR_BGR2HSV)
            val aceso = Mat()
            Core.inRange(hsv, Scalar(8.0, 130.0, 170.0), Scalar(30.0, 255.0, 255.0), aceso)
            val minimo = (c.w * 0.13).let { it * it }
            val n = manchas(aceso).count { (_, _, w, h, area) -> area >= minimo && w / h.toDouble() > 0.6 && w / h.toDouble() < 1.6 }
            listOf(rec, hsv, aceso).forEach { it.release() }
            return minOf(3, n)
        }

        private fun pergunta(caixas: List<Caixa>, rot: Linha?): String? {
            var melhor: Pair<Int, String>? = null
            for (c in caixas) {
                if (rot != null && rot.caixas.any { it === c }) continue
                val txt = c.texto.uppercase()
                val pal = Regex("[A-Z]+").findAll(txt).map { it.value }.toList()
                val achados = pal.mapNotNull { PERGUNTA[it] }
                if (achados.toSet().size != 1 || pal.size < 4) continue
                var pts = listOf("?" in txt, "NEXT" in pal, "HIGHER" in pal, "LOWER" in pal).count { it }
                if (rot != null && c.cy > rot.y1) pts++
                if (melhor == null || pts > melhor.first) melhor = pts to achados[0]
            }
            return melhor?.takeIf { it.first >= 1 }?.second
        }

        /** Números logo abaixo da linha de rótulos -> {pac: 87, ...} */
        private fun valores(caixas: List<Caixa>, rot: Linha): Map<String, Int> {
            val cand = caixas.filter {
                it.cy > rot.y1 - rot.h * 0.4 && it.cy < rot.y1 + rot.h * 2.2 && it.x1 > rot.x0 - rot.h &&
                    it.x0 < rot.x1 + rot.h && DIGITOS.find(it.texto) != null && it !in rot.caixas
            }.sortedBy { it.x0 }
            val fichas = cand.flatMap { c -> DIGITOS.findAll(c.texto.replace('O', '0').replace('o', '0')).map { it.value } }
            val nums = if (fichas.size == 6 && fichas.all { it.length in 1..2 }) {
                fichas.map { it.toInt() }
            } else {
                val dig = fichas.joinToString("")
                if (dig.length != 12) return emptyMap()
                dig.chunked(2).map { it.toInt() }
            }
            return ROTULOS.map { it.lowercase() }.zip(nums).toMap()
        }

        /** Overall, posição e nome da carta atual. */
        private fun cabecalho(caixas: List<Caixa>, rot: Linha): Triple<Int?, String?, String?> {
            val cxCarta = (rot.x0 + rot.x1) / 2
            val larg = rot.x1 - rot.x0
            val acima = caixas.filter {
                it.y1 <= rot.y0 + rot.h * 0.3 && it.cy > rot.y0 - larg * 1.3 &&
                    it.cx > rot.x0 - larg * 0.25 && it.cx < rot.x1 + larg * 0.25
            }
            var ovr: Int? = null
            var pos: String? = null
            val doisDigitos = Regex("\\p{Nd}{2}")
            val cov = acima.filter { doisDigitos.matches(it.texto) && it.cx < cxCarta && it.h > rot.h * 1.4 }.maxByOrNull { it.h }
            if (cov != null) {
                ovr = cov.texto.toInt()
                pos = acima.filter { it.texto.uppercase() in POSICOES && it.cy > cov.cy && abs(it.cx - cov.cx) < cov.w * 1.2 }
                    .minByOrNull { it.cy }?.texto?.uppercase()
            }
            val letras = Regex("[A-Za-zÀ-ÿ]{2}")
            val nome = acima.filter {
                rot.y0 - it.y1 < rot.h * 1.6 && letras.containsMatchIn(it.texto) && it.texto.uppercase() !in POSICOES
            }.maxByOrNull { it.y1 }?.texto                      // o texto mais colado nos rótulos (não o da camisa)
            return Triple(ovr, pos, nome)
        }

        /** O HoughCircles da aba: candidatos (x, y, r) no cinza da borda direita. */
        private fun hough(cinza: Mat): List<FloatArray> {
            val c = Mat()
            Imgproc.HoughCircles(cinza, c, Imgproc.HOUGH_GRADIENT, 1.2, 480 * 0.085, 120.0, 22.0,
                (480 * 0.036).toInt(), (480 * 0.078).toInt())
            val saida = List(if (c.empty()) 0 else c.cols()) { i -> FloatArray(3).also { c.get(0, i, it) } }
            c.release()
            return saida
        }

        /** Círculos da aba NEXT CARD (borda direita), de cima para baixo. */
        internal fun circulos(img: Mat, hough: (Mat) -> List<FloatArray> = ::hough): List<Circulo> {
            val f = 480.0 / img.cols()
            val peq = Mat()
            Imgproc.resize(img, peq, Size(480.0, Math.rint(img.rows() * f)), 0.0, 0.0,
                if (f < 1) Imgproc.INTER_AREA else Imgproc.INTER_LINEAR)
            val x0 = (480 * 0.68).toInt()
            val borda = peq.submat(0, peq.rows(), x0, 480)
            val g = Mat()
            Imgproc.cvtColor(borda, g, Imgproc.COLOR_BGR2GRAY)
            Imgproc.GaussianBlur(g, g, Size(5.0, 5.0), 1.2)
            borda.release()
            peq.release()
            val c = hough(g)
            if (c.isEmpty()) {
                g.release()
                return emptyList()
            }
            val bordas = Mat()
            Imgproc.Canny(g, bordas, 60.0, 120.0)
            g.release()
            val px = bytes(bordas)
            val altura = bordas.rows()
            val largura = bordas.cols()
            bordas.release()

            /* Fração do contorno que tem borda de verdade (anel completo ~1; arco solto ~0,4). */
            fun inteiro(x: Double, y: Double, r: Double) = (0 until 48).count { k ->
                val a = k * (2 * PI / 48)
                (-2..2).any { dr ->
                    val u = Math.rint(x + (r + dr) * cos(a)).toInt()
                    val v = Math.rint(y + (r + dr) * sin(a)).toInt()
                    v in 0 until altura && u in 0 until largura && px[v * largura + u].toInt() != 0
                }
            } / 48.0

            class Cand(val x: Double, val y: Double, val r: Double, val pts: Double)

            val cand = c.filter { it[0] + x0 >= 480 * 0.74 }.map { (x, y, r) ->
                Cand(x.toDouble(), y.toDouble(), r.toDouble(), inteiro(x.toDouble(), y.toDouble(), r.toDouble()))
            }
            var melhor: List<Cand>? = null
            var melhorPts = 0.0
            for (base in cand) {
                val alin = cand.filter { abs(it.x - base.x) <= 0.30 * maxOf(it.r, base.r) }.sortedBy { it.y }
                for (a in alin) for (b in alin) {
                    val passo = b.y - a.y
                    val rPar = maxOf(a.r, b.r)
                    if (passo < 2.0 * rPar || passo > 3.3 * rPar) continue
                    // todos os círculos alinhados que caem na "régua" a + k*passo
                    val membros = HashMap<Int, Cand>()
                    for (o in alin) {
                        val k = (o.y - a.y) / passo
                        val n = Math.rint(k)
                        if (abs(k - n) <= 0.13 && n >= -3 && n <= 4 && o.r >= 0.55 * rPar && o.r <= 1.3 * rPar) {
                            membros[n.toInt()] = o
                        }
                    }
                    if (0 !in membros) continue          // o raio do próprio `a` destoa do par
                    val ks = membros.keys.sorted()
                    // só o trecho sem falhas que contém k=0. São no máximo 3 dicas: um par vizinho e mais um depois
                    // de uma falha já seriam 4 lugares, e o que sobra é outra coisa (o canto do painel SKIPS)
                    val trecho = mutableListOf(0)
                    for (k in ks.filter { it > 0 }) if (k - trecho.last() == 1) trecho += k
                    for (k in ks.filter { it < 0 }.reversed()) if (trecho.first() - k == 1) trecho.add(0, k)
                    val pts = trecho.sumOf { membros.getValue(it).pts }
                    if (trecho.size >= 2 && pts > melhorPts) {
                        melhorPts = pts
                        melhor = trecho.map { membros.getValue(it) }
                    }
                }
            }
            val pontos = melhor ?: return emptyList()
            if (melhorPts / pontos.size < 0.55) return emptyList()
            val rRef = pontos.map { it.r }.sorted()[pontos.size / 2]
            val xm = mediana(pontos.map { it.x })
            return pontos.map { Circulo((xm + x0) / f, it.y / f, rRef / f) }
        }

        private fun recorteDica(img: Mat, circ: Circulo): Mat? {
            val (cx, cy, r) = circ
            return fatia(img, maxOf(0.0, cy - r).toInt(), minOf(img.rows().toDouble(), cy + r).toInt(),
                maxOf(0.0, cx - r).toInt(), minOf(img.cols().toDouble(), cx + r).toInt())
        }
    }
}
