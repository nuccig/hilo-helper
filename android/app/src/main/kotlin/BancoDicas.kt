package io.github.nuccig.hilohelper

import android.content.res.AssetManager
import android.os.SystemClock
import android.util.LruCache
import org.opencv.android.OpenCVLoader
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfByte
import org.opencv.core.Size
import org.opencv.imgcodecs.Imgcodecs
import org.opencv.imgproc.Imgproc
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sqrt

private val PASTAS = listOf("tipos" to "tipo", "clubes" to "clube", "ligas" to "liga", "nacoes" to "nacao")

const val LADO = 96                                  // tamanho canônico do recorte de uma dica
const val LADO_MINI = 32                             // tamanho da miniatura usada na triagem
private val ESCALAS_MINI = doubleArrayOf(0.50, 0.64, 0.78, 0.92)
private val ESCALAS = doubleArrayOf(0.46, 0.54, 0.62, 0.66, 0.70, 0.78, 0.86, 0.94)   // 0,66: o tamanho em que o jogo desenha os escudos
const val MARGEM_DUVIDA = 0.05                       // diferença de nota abaixo da qual dois modelos contam como empate
private const val PESO_SOBRA = 0.35                  // desconto pela fração do desenho que o modelo não cobre
private const val PESO_COR = 0.004                   // desconto por unidade de diferença média de cor (0-255)

/** Tipos com o mesmo desenho em outra cor: a faixa da carta onde medir e o matiz de cada um ali, em graus. */
private val MESMO_DESENHO = listOf(
    (0.38 to 0.62) to mapOf("rare_gold" to 47.0, "rare_bronze" to 29.0),
    (0.56 to 0.70) to mapOf("hall_of_fut_upgraded" to 40.5, "heritage" to 24.0),    // à esquerda o Upgraded é vermelho
)
private const val LIMITE_ESCALADOS = 32 shl 20      // bytes de modelos da nota fina guardados: uns 75 itens
private const val FOLGA_MATIZ = 4.0                  // tão perto do meio entre os dois matizes, a dúvida continua

/** `valor`: id (Int) ou nome do tipo (String). */
data class Candidato(val campo: String, val valor: Any, val nota: Double)

/** Um desenho já escalado: cor premultiplicada (BGR) e alfa de 0 a 1, linha a linha. */
internal class Modelo(val h: Int, val w: Int, val cor: FloatArray, val a: FloatArray) {
    /** O modelo composto sobre a cor do fundo. */
    fun sobre(fundo: FloatArray, saida: FloatArray = FloatArray(cor.size)): FloatArray {
        for (p in a.indices) {
            val resto = 1f - a[p]
            for (c in 0 until 3) saida[p * 3 + c] = cor[p * 3 + c] + resto * fundo[c]
        }
        return saida
    }
}

/** Espera até o fim mesmo com a thread interrompida; a interrupção volta para a thread depois. */
internal fun <T> semInterromper(espera: () -> T): T {
    var interrompida = false
    try {
        while (true) {
            try {
                return espera()
            } catch (e: InterruptedException) {
                interrompida = true
            }
        }
    } finally {
        if (interrompida) Thread.currentThread().interrupt()
    }
}

/** Imagens de referência (escudos, bandeiras, ligas, tipos de carta). */
class BancoDicas(pasta: File, referencias: AssetManager) : AutoCloseable {
    val itens: List<Pair<String, Any>>               // (campo, valor)
    private val imagens = mutableListOf<Mat>()       // BGRA recortado; os tamanhos finos saem daqui, só para os finalistas
    internal val minis: List<List<Modelo>>
    private val grupos: List<List<Pair<Int, Modelo>>>    // miniaturas do mesmo tamanho dividem as janelas da triagem
    private val pool = Executors.newFixedThreadPool(4)
    private var fechado = false
    /* Os tamanhos finos dos últimos finalistas: `escalar` pesa perto de metade da nota fina. Serve as 4 threads. */
    private val escalados = object : LruCache<Int, List<Modelo>>(LIMITE_ESCALADOS) {
        override fun sizeOf(key: Int, value: List<Modelo>) = value.sumOf { (it.cor.size + it.a.size) * Float.SIZE_BYTES }
    }

    private fun finos(i: Int) = escalados[i] ?: ESCALAS.map { escalar(imagens[i], it) }.also { escalados.put(i, it) }

    val size get() = itens.size
    internal var msTriagem = 0L     // da última dica
    internal var msFina = 0L

    internal companion object {
        val abertos = AtomicInteger()                // no processo, para os testes
    }

    init {
        abertos.incrementAndGet()
        check(OpenCVLoader.initLocal()) { "OpenCV não carregou" }
        val itens = mutableListOf<Pair<String, Any>>()
        val minis = mutableListOf<List<Modelo>>()
        try {
            var daPasta = 0
            for ((sub, campo) in PASTAS) {
                // na ordem do sorted() de um Path do Windows, que não distingue maiúsculas
                val doPacote = File(pasta, sub).listFiles().orEmpty().filter { it.name.endsWith(".png", true) }
                    .sortedBy { it.name.lowercase() }.map { it.name to { it.readBytes() } }
                val doApp = referencias.list(sub).orEmpty().filter { it.endsWith(".png", true) }.sortedBy { it.lowercase() }
                    .map { nome -> nome to { referencias.open("$sub/$nome").use { it.readBytes() } } }
                (doPacote + doApp).forEachIndexed forEach@{ i, (nome, ler) ->
                    val img = normalizar(ler()) ?: return@forEach
                    if (i < doPacote.size) daPasta++
                    val stem = nome.substringBeforeLast('.')
                    val numero = if (campo != "tipo" && stem.all { it.isDigit() }) stem.toIntOrNull() else null
                    itens += campo to (numero ?: stem)
                    imagens += img
                    minis += ESCALAS_MINI.map { escalar(img, it, LADO_MINI) }
                }
            }
            // as do app sempre vêm junto: sem as da pasta, o pacote de cartas não chegou
            require(daPasta > 0) { "nenhuma imagem de dica em $pasta" }
        } catch (e: Throwable) {
            close()
            throw e
        }
        this.itens = itens
        this.minis = minis
        grupos = minis.flatMapIndexed { i, ms -> ms.map { i to it } }.groupBy { it.second.h to it.second.w }.values.toList()
    }

    override fun close() {
        if (fechado) return
        fechado = true
        abertos.decrementAndGet()
        pool.shutdown()
        // um `invokeAll` interrompido larga tarefas rodando, e elas usam as imagens
        semInterromper { pool.awaitTermination(1, TimeUnit.MINUTES) }
        imagens.forEach { it.release() }
    }

    /** O PNG em BGRA, cortado no que não é transparente. `null`: não abriu ou não tem desenho. */
    private fun normalizar(bytes: ByteArray): Mat? {
        if (bytes.isEmpty()) return null
        val dados = MatOfByte(*bytes)
        val img = Imgcodecs.imdecode(dados, Imgcodecs.IMREAD_UNCHANGED)
        dados.release()
        if (img.empty()) return null
        if (img.channels() == 1) Imgproc.cvtColor(img, img, Imgproc.COLOR_GRAY2BGRA)
        else if (img.channels() == 3) Imgproc.cvtColor(img, img, Imgproc.COLOR_BGR2BGRA)
        val px = bytesDe(img)
        var x0 = img.cols()
        var x1 = -1
        var y0 = img.rows()
        var y1 = -1
        var n = 0
        for (y in 0 until img.rows()) for (x in 0 until img.cols()) {
            if (px[(y * img.cols() + x) * 4 + 3].toInt() and 0xff > 24) {
                n++
                x0 = minOf(x0, x)
                x1 = maxOf(x1, x)
                y0 = minOf(y0, y)
                y1 = maxOf(y1, y)
            }
        }
        val saida = if (n < 20) null else img.submat(y0, y1 + 1, x0, x1 + 1).let { corte -> corte.clone().also { corte.release() } }
        img.release()
        return saida
    }

    private fun escalar(img: Mat, escala: Double, lado: Int = LADO): Modelo {
        val f = (lado * escala) / maxOf(img.rows(), img.cols())
        val nw = maxOf(4, Math.rint(img.cols() * f).toInt())
        val nh = maxOf(4, Math.rint(img.rows() * f).toInt())
        val r = redimensionar(img, nw, nh)
        val px = bytesDe(r)
        r.release()
        val a = FloatArray(nw * nh)
        val cor = FloatArray(nw * nh * 3)
        for (p in a.indices) {
            a[p] = (px[p * 4 + 3].toInt() and 0xff) / 255f
            for (c in 0 until 3) cor[p * 3 + c] = (px[p * 4 + c].toInt() and 0xff) * a[p]
        }
        return Modelo(nh, nw, cor, a)
    }

    /** A melhor nota dos modelos num alvo quadrado (BGR float, `lado` x `lado`). */
    internal fun nota(
        alvo: FloatArray, lado: Int, modelos: List<Modelo>, fundo: FloatArray, frente: BooleanArray,
        totalFrente: Double = contar(frente),
    ): Double {
        var melhor = -1.0
        val imagem = Mat(lado, lado, CvType.CV_32FC3).apply { put(0, 0, alvo) }
        val r = Mat()
        for (m in modelos) {
            if (m.h > lado || m.w > lado) continue
            val t = m.sobre(fundo)
            val molde = Mat(m.h, m.w, CvType.CV_32FC3).apply { put(0, 0, t) }
            Imgproc.matchTemplate(imagem, molde, r, Imgproc.TM_CCOEFF_NORMED)
            molde.release()
            val achado = Core.minMaxLoc(r)
            val canto = achado.maxLoc.y.toInt() * lado + achado.maxLoc.x.toInt()
            melhor = maxOf(melhor, comDescontos(achado.maxVal, alvo, lado, canto, m, t, frente, totalFrente))
        }
        imagem.release()
        r.release()
        return melhor
    }

    private fun contar(frente: BooleanArray) = frente.count { it }.coerceAtLeast(1).toDouble()

    /**
     * A correlação quase não enxerga cor (ouro x prata x bronze têm a mesma forma): desconta a diferença média
     * de cor nos pixels opacos do modelo. E desconta o que sobra do desenho fora do modelo (ex.: bandeira da
     * Alemanha encaixada em 2/3 da da Espanha, com a faixa preta caindo no fundo escuro).
     * `t`: o modelo já sobre o fundo; `canto`: o pixel do alvo onde ele começa.
     */
    private fun comDescontos(
        forma: Double, alvo: FloatArray, lado: Int, canto: Int, m: Modelo, t: FloatArray, frente: BooleanArray,
        totalFrente: Double,
    ): Double {
        var dif = 0.0
        var opacos = 0
        var coberto = 0
        var i = 0
        for (y in 0 until m.h) {
            var p = canto + y * lado
            for (x in 0 until m.w) {
                if (m.a[i] > 0.6f) {
                    opacos++
                    for (c in 0 until 3) dif += abs(alvo[p * 3 + c] - t[i * 3 + c])
                }
                if (m.a[i] > 0.3f && frente[p]) coberto++
                i++
                p++
            }
        }
        val cor = if (opacos > 0) dif / (opacos * 3) else 255.0
        return forma - PESO_COR * cor - PESO_SOBRA * (1.0 - coberto / totalFrente)
    }

    /**
     * A mesma conta de [nota] para todas as miniaturas, aproveitando as janelas do alvo entre os modelos
     * do mesmo tamanho. Devolve a melhor nota de cada item.
     */
    internal fun triagem(alvo: FloatArray, fundo: FloatArray, frente: BooleanArray): FloatArray {
        val totalFrente = contar(frente)
        val partes = mutableListOf<List<Pair<Int, Modelo>>>()
        // `submit`, e não `invokeAll`: a tarefa que terminou solta as janelas, sem uma lista que as segure todas
        val notas = grupos.flatMap { grupo ->
            val janelas = lazy { Janelas(alvo, grupo[0].second.h, grupo[0].second.w) }
            grupo.chunked(64).map { parte ->
                partes += parte
                pool.submit(Callable { triar(parte, janelas.value, alvo, fundo, frente, totalFrente) })
            }
        }
        val saida = FloatArray(size) { -1f }
        partes.zip(notas).forEach { (parte, futuro) ->
            val n = futuro.get()
            parte.forEachIndexed { k, (i, _) -> saida[i] = maxOf(saida[i], n[k]) }
        }
        return saida
    }

    /** As janelas do alvo de um tamanho de modelo, já sem a média, e a norma de cada uma. */
    private inner class Janelas(alvo: FloatArray, th: Int, tw: Int) {
        val colunas = LADO_MINI - tw + 1
        val posicoes = (LADO_MINI - th + 1) * colunas
        val v = FloatArray(th * tw * 3 * posicoes)     // o elemento i da janela p fica em [i * posicoes + p]
        val normas = DoubleArray(posicoes)

        init {
            val janela = FloatArray(th * tw * 3)
            for (p in 0 until posicoes) {
                for (y in 0 until th) {
                    val inicio = ((p / colunas + y) * LADO_MINI + p % colunas) * 3
                    alvo.copyInto(janela, y * tw * 3, inicio, inicio + tw * 3)
                }
                normas[p] = centrar(janela)
                for (i in janela.indices) v[i * posicoes + p] = janela[i]
            }
        }
    }

    private fun triar(
        parte: List<Pair<Int, Modelo>>, janelas: Janelas, alvo: FloatArray, fundo: FloatArray, frente: BooleanArray,
        totalFrente: Double,
    ): FloatArray {
        val posicoes = janelas.posicoes
        val v = janelas.v
        val t = FloatArray(parte[0].second.cor.size)     // os três servem a todos os modelos do bloco
        val tc = FloatArray(t.size)
        val soma = FloatArray(posicoes)

        return FloatArray(parte.size) { k ->
            val m = parte[k].second
            m.sobre(fundo, t).copyInto(tc)
            val norma = centrar(tc)
            // todas as posições juntas, e cada soma na ordem dos elementos
            soma.fill(0f)
            for (i in tc.indices) {
                val x = tc[i]
                val base = i * posicoes
                for (p in 0 until posicoes) soma[p] += x * v[base + p]
            }
            var pos = 0
            var forma = Double.NEGATIVE_INFINITY
            for (p in 0 until posicoes) {
                val r = soma[p] / maxOf(norma * janelas.normas[p], 1e-6)
                if (r > forma) {
                    forma = r
                    pos = p
                }
            }
            val canto = pos / janelas.colunas * LADO_MINI + pos % janelas.colunas
            comDescontos(forma, alvo, LADO_MINI, canto, m, t, frente, totalFrente).toFloat()
        }
    }

    /** Tira a média de cada canal e devolve a norma do que sobrou. */
    private fun centrar(v: FloatArray): Double {
        for (c in 0 until 3) {
            var soma = 0.0
            for (i in c until v.size step 3) soma += v[i]
            val media = (soma / (v.size / 3)).toFloat()
            for (i in c until v.size step 3) v[i] -= media
        }
        var quadrados = 0.0
        for (x in v) quadrados += x * x
        return sqrt(quadrados)
    }

    /** `recorte`: quadrado BGR em volta do círculo da dica (qualquer tamanho). Candidatos em ordem decrescente. */
    fun identificar(recorte: Mat, pre: Int = 40): List<Candidato> = identificar(recorte, emptySet(), pre)

    /** `semNota`, para os testes: itens que ficam sem modelo na nota fina. */
    internal fun identificar(recorte: Mat, semNota: Set<Int>, pre: Int = 40): List<Candidato> {
        if (itens.isEmpty()) return emptyList()
        val rec = redimensionar(recorte, LADO, LADO)
        val bytes = bytesDe(rec)
        rec.release()
        val limpo = FloatArray(LADO * LADO * 3) { (bytes[it].toInt() and 0xff).toFloat() }
        val d2 = IntArray(LADO * LADO) { (it % LADO - LADO / 2).let { x -> x * x } + (it / LADO - LADO / 2).let { y -> y * y } }
        val dentro = d2.indices.filter { d2[it] <= (LADO * 0.40) * (LADO * 0.40) }
        val brilho = FloatArray(dentro.size) { k -> dentro[k].let { limpo[it * 3] + limpo[it * 3 + 1] + limpo[it * 3 + 2] } }
        val corte = percentil(brilho.sortedArray(), 0.12)
        val escuros = dentro.filterIndexed { k, _ -> brilho[k] <= corte }
        val fundo = FloatArray(3) { c -> percentil(FloatArray(escuros.size) { limpo[escuros[it] * 3 + c] }.sortedArray(), 0.5).toFloat() }
        fun destoa(i: Int) = (0 until 3).any { abs(limpo[i * 3 + it] - fundo[it]) > 34f }
        if (dentro.count(::destoa) < 60) return emptyList()      // círculo vazio
        // Lado de fora do círculo pintado da cor do fundo: o anel não atrapalha.
        val raio = (LADO * 0.43) * (LADO * 0.43)
        for (i in d2.indices) if (d2[i] > raio) fundo.copyInto(limpo, i * 3)
        // Triagem em miniatura com todos os modelos; depois nota fina só nos melhores.
        val frente = BooleanArray(LADO * LADO) { destoa(it) && d2[it] <= raio }
        val inicio = SystemClock.elapsedRealtime()
        val tri = triagem(miniatura(limpo), fundo, miniatura(frente))
        val meio = SystemClock.elapsedRealtime()
        val totalFrente = contar(frente)
        val finas = pool.invokeAll((0 until size).sortedByDescending { tri[it] }.take(pre).map { i ->
            Callable {
                val modelos = if (i in semNota) emptyList() else finos(i)
                Candidato(itens[i].first, itens[i].second, nota(limpo, LADO, modelos, fundo, frente, totalFrente))
            }
        })
        // duas referências do mesmo clube contam uma vez, com a melhor nota
        val notas = finas.map { it.get() }.sortedByDescending { it.nota }.distinctBy { it.campo to it.valor }
        msTriagem = meio - inicio
        msFina = SystemClock.elapsedRealtime() - meio
        return mesmoDesenho(notas, limpo, fundo)
    }

    private fun miniatura(limpo: FloatArray): FloatArray {
        val img = Mat(LADO, LADO, CvType.CV_32FC3).apply { put(0, 0, limpo) }
        val mini = redimensionar(img, LADO_MINI, LADO_MINI)
        val saida = FloatArray(LADO_MINI * LADO_MINI * 3)
        mini.get(0, 0, saida)
        img.release()
        mini.release()
        return saida
    }

    private fun miniatura(frente: BooleanArray): BooleanArray {
        val img = Mat(LADO, LADO, CvType.CV_8UC1).apply { put(0, 0, ByteArray(frente.size) { if (frente[it]) 1 else 0 }) }
        val mini = redimensionar(img, LADO_MINI, LADO_MINI)
        val px = bytesDe(mini)
        img.release()
        mini.release()
        return BooleanArray(px.size) { px[it] > 0 }
    }

    /**
     * Entre dois tipos de mesmo desenho (ouro e bronze, Heritage e Hall of FUT Upgraded) quem decide é o matiz
     * da carta: o outro sai do empate. Sem o fundo na conta, a carta que ainda está aparecendo (meio transparente)
     * dá o mesmo matiz.
     */
    private fun mesmoDesenho(notas: List<Candidato>, limpo: FloatArray, fundo: FloatArray): List<Candidato> {
        for ((faixa, matiz) in MESMO_DESENHO) {
            val par = notas.filter { it.campo == "tipo" && it.valor in matiz }
            if (par.size < 2 || par[0] != notas[0]) continue
            val linhas = Math.rint(LADO * 0.38).toInt() until Math.rint(LADO * 0.62).toInt()
            val colunas = Math.rint(LADO * faixa.first).toInt() until Math.rint(LADO * faixa.second).toInt()
            val (b, g, r) = FloatArray(3) { c ->
                var soma = 0f
                for (y in linhas) for (x in colunas) soma += limpo[(y * LADO + x) * 3 + c]
                soma / (linhas.count() * colunas.count()) - fundo[c]
            }
            if (!(r > g && g > b)) return notas          // nenhum dos dois: fica a dúvida
            val desvio = 60.0 * (g - b) / (r - b) - matiz.values.sum() / 2
            if (abs(desvio) < FOLGA_MATIZ) return notas
            val certo = if (desvio > 0) matiz.maxBy { it.value }.key else matiz.minBy { it.value }.key
            val nota = par.first { it.valor == certo }.nota
            return notas.map {
                if (it.campo == "tipo" && it.valor in matiz && it.valor != certo) {
                    it.copy(nota = minOf(it.nota, nota - 2 * MARGEM_DUVIDA))
                } else it
            }.sortedByDescending { it.nota }
        }
        return notas
    }

    private fun redimensionar(img: Mat, w: Int, h: Int) =
        Mat().also { Imgproc.resize(img, it, Size(w.toDouble(), h.toDouble()), 0.0, 0.0, Imgproc.INTER_AREA) }

    private fun bytesDe(img: Mat) = ByteArray((img.total() * img.channels()).toInt()).also { img.get(0, 0, it) }

    /** np.percentile (e, em 0,5, np.median): interpola entre os dois vizinhos. `v` já em ordem. */
    private fun percentil(v: FloatArray, q: Double): Double {
        val pos = q * (v.size - 1)
        val i = floor(pos).toInt()
        return v[i] + (v[minOf(i + 1, v.lastIndex)] - v[i]) * (pos - i)
    }
}
