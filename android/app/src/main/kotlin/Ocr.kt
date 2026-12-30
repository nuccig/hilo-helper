package io.github.nuccig.hilohelper

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.util.LruCache
import org.opencv.android.OpenCVLoader
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.geometry.Geometry
import org.opencv.imgproc.Imgproc
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/** Uma linha de texto lida, na imagem que entrou. */
data class Caixa(val x0: Double, val y0: Double, val x1: Double, val y1: Double, val texto: String, val conf: Double)

/** Porte do RapidOCR 3.10.1: mesmos modelos, mesma conta antes e depois da rede. */
class Ocr(
    contexto: Context, threads: Int = 6, modeloDet: String = "modelos/PP-OCRv6_det_small.onnx",
) : AutoCloseable {
    internal companion object {
        private const val SEGURA = 0.9f              // confiança para guardar uma linha
        val sessoes = AtomicInteger()                // abertas no processo, para os testes

        /* O valor de cada pixel na entrada das redes. As contas são as do RapidOCR, uma em cada rede. */
        private val NORMAL_DET = FloatArray(256) { (it * (1f / 255f) - 0.5f) / 0.5f }
        private val NORMAL_REC = FloatArray(256) { (it / 255f - 0.5f) / 0.5f }
    }

    private val env = OrtEnvironment.getEnvironment()
    private val abertas = mutableListOf<OrtSession>()
    private val rec: OrtSession
    private val det: OrtSession
    val alfabeto: List<String>

    /* No jogo, a maior parte das linhas fica igual, byte a byte, de uma leitura para a outra: só as novas vão à rede.
       O lote muda a folga de cada linha, e com ela a confiança na 2ª casa: a guardada é a da primeira vez.
       Leitura em dúvida não fica: em outro lote ela pode sair certa. */
    private class Recorte(val altura: Int, val largura: Int, val pixels: ByteArray) {
        private val hash = (altura * 31 + largura) * 31 + pixels.contentHashCode()
        override fun hashCode() = hash
        override fun equals(other: Any?) = other is Recorte && hash == other.hash && altura == other.altura &&
            largura == other.largura && pixels.contentEquals(other.pixels)
    }

    private val linhas = object : LruCache<Recorte, Pair<String, Float>>(8 shl 20) {
        override fun sizeOf(key: Recorte, value: Pair<String, Float>) = key.pixels.size
    }
    private var ultima: Pair<Recorte, List<Caixa>>? = null       // a última imagem inteira de `ler`

    internal var naRede = 0                                      // linhas que foram à rede, para os testes
        private set

    /** A próxima leitura não aproveita nada das anteriores. */
    internal fun esquecer() {
        linhas.evictAll()
        ultima = null
    }

    private fun chave(img: Mat) = Recorte(img.rows(), img.cols(), bytes(img))

    private fun bytes(img: Mat) = ByteArray(img.rows() * img.cols() * 3).also { img.get(0, 0, it) }

    init {
        check(OpenCVLoader.initLocal()) { "OpenCV não carregou" }
        try {
            rec = sessao(contexto, "modelos/PP-OCRv6_rec_small.onnx", threads)
            det = sessao(contexto, modeloDet, threads)
            // as mesmas quebras do splitlines() do Python
            val linhas = rec.metadata.customMetadata.getValue("character")
                .split(Regex("\r\n|[\n\r\u000B\u000C\u001C\u001D\u001E\u0085\u2028\u2029]"))
            alfabeto = listOf("blank") + (if (linhas.last().isEmpty()) linhas.dropLast(1) else linhas) + " "
        } catch (e: Throwable) {
            close()
            throw e
        }
    }

    private fun sessao(contexto: Context, modelo: String, threads: Int): OrtSession {
        val bytes = contexto.assets.open(modelo).use { it.readBytes() }
        return OrtSession.SessionOptions().use {
            // sem isto, as threads da rede giram à espera de trabalho e tomam os núcleos do jogo e das dicas
            it.addConfigEntry("session.intra_op.allow_spinning", "0")
            it.setIntraOpNumThreads(threads.coerceIn(1, Runtime.getRuntime().availableProcessors()))
            env.createSession(bytes, it).also { nova ->
                abertas += nova
                sessoes.incrementAndGet()
            }
        }
    }

    /** Leitor._texto: põe a imagem na largura em que o OCR enxerga e devolve as caixas na escala original. */
    fun texto(img: Mat, largura: Int = 640): List<Caixa> {
        val f = minOf(2.0, largura / img.cols().toDouble())    // janela pequena: amplia para o OCR enxergar as letras
        if (f >= 1 && f <= 1.15) return ler(img)
        val peq = Mat()
        val tamanho = Size(Math.rint(img.cols() * f), Math.rint(img.rows() * f))
        Imgproc.resize(img, peq, tamanho, 0.0, 0.0, if (f < 1) Imgproc.INTER_AREA else Imgproc.INTER_CUBIC)
        val caixas = ler(peq)
        peq.release()
        return caixas.map { it.copy(x0 = div(it.x0, f), y0 = div(it.y0, f), x1 = div(it.x1, f), y1 = div(it.y1, f)) }
    }

    /** No PC a coordenada é float32, e a divisão também. */
    private fun div(v: Double, f: Double) = (v.toFloat() / f.toFloat()).toDouble()

    /** Detecção e reconhecimento de uma imagem BGR, como a chamada do RapidOCR sem o classificador. */
    fun ler(img: Mat): List<Caixa> {
        if (img.empty()) return emptyList()
        val chave = chave(img)
        ultima?.let { (antes, caixas) -> if (antes == chave) return caixas }
        return lerNova(img).also { ultima = chave to it }
    }

    private fun lerNova(img: Mat): List<Caixa> {
        val pronta = preprocessar(img)
        val razaoW = (img.cols() / pronta.cols().toDouble()).toFloat()
        val razaoH = (img.rows() / pronta.rows().toDouble()).toFloat()

        // apply_vertical_padding: imagem baixa ou muito larga ganha faixas pretas em cima e embaixo
        var topo = 0
        var base = pronta
        if (pronta.rows() <= 30 || pronta.cols() / pronta.rows().toDouble() > 8) {
            topo = abs(maxOf((pronta.cols() / 8.0).toInt(), 30) * 2 - pronta.rows()) / 2
            base = Mat()
            Core.copyMakeBorder(pronta, base, topo, topo, 0, 0, Core.BORDER_CONSTANT, Scalar(0.0, 0.0, 0.0))
        }

        val caixas = detectar(base)
        val recortes = caixas.map { recortar(base, it) }
        val lidas = reconhecerNovas(recortes)
        recortes.forEach { it.release() }
        if (base !== pronta) base.release()
        if (pronta !== img) pronta.release()

        return caixas.zip(lidas).mapNotNull { (b, lida) ->
            val (texto, conf) = lida
            if (texto.isBlank() || conf < 0.5f) return@mapNotNull null
            val xs = FloatArray(4) { (b[it * 2] * razaoW).coerceIn(0f, img.cols().toFloat()) }
            val ys = FloatArray(4) { ((b[it * 2 + 1] - topo) * razaoH).coerceIn(0f, img.rows().toFloat()) }
            Caixa(xs.min().toDouble(), ys.min().toDouble(), xs.max().toDouble(), ys.max().toDouble(), texto, conf.toDouble())
        }
    }

    private fun reconhecerNovas(recortes: List<Mat>): List<Pair<String, Float>> {
        val chaves = recortes.map(::chave)
        val lidas = chaves.map { linhas.get(it) }.toMutableList()
        val novas = lidas.indices.filter { lidas[it] == null }
        naRede += novas.size
        reconhecerLotes(novas.map { recortes[it] }).forEachIndexed { n, lida ->
            lidas[novas[n]] = lida
            if (lida.second >= SEGURA) linhas.put(chaves[novas[n]], lida)
        }
        return lidas.map { it!! }
    }

    /** ch_ppocr_det: as caixas (4 cantos em x,y, do alto à esquerda em sentido horário) na ordem de leitura. */
    private fun detectar(img: Mat): List<FloatArray> {
        val h = img.rows()
        val w = img.cols()
        val razao = if (minOf(h, w) < 736) 736.0 / minOf(h, w) else 1.0
        fun lado(v: Int) = Math.rint((v * razao).toInt() / 32.0).toInt() * 32
        val altura = lado(h)
        val largura = lado(w)
        if (altura <= 0 || largura <= 0) return emptyList()

        val menor = Mat()
        Imgproc.resize(img, menor, Size(largura.toDouble(), altura.toDouble()))
        val pixels = bytes(menor)
        menor.release()
        val dados = floats(3 * altura * largura)
        val plano = FloatArray(altura * largura)               // um `put` por plano: por número, pesa como a rede
        for (c in 0 until 3) {
            for (i in plano.indices) plano[i] = NORMAL_DET[pixels[i * 3 + c].toInt() and 0xFF]
            dados.put(plano)
        }
        dados.rewind()

        val mapa = FloatArray(altura * largura)
        OnnxTensor.createTensor(env, dados, longArrayOf(1, 3, altura.toLong(), largura.toLong())).use { entrada ->
            det.run(mapOf(det.inputNames.first() to entrada)).use { saida -> (saida[0] as OnnxTensor).floatBuffer.get(mapa) }
        }
        val pred = Mat(altura, largura, CvType.CV_32F)
        pred.put(0, 0, mapa)
        val caixas = posprocessar(pred, w, h)
        pred.release()
        return ordenar(caixas)
    }

    /** DBPostProcess: mancha acima de 0,3, retângulo mínimo, nota média de 0,5 e folga de 1,6. */
    private fun posprocessar(pred: Mat, larguraFinal: Int, alturaFinal: Int): List<FloatArray> {
        val acima = Mat()
        Imgproc.threshold(pred, acima, 0.3, 255.0, Imgproc.THRESH_BINARY)
        val mancha = Mat()
        acima.convertTo(mancha, CvType.CV_8U)
        val nucleo = Mat.ones(2, 2, CvType.CV_8U)
        Imgproc.dilate(mancha, mancha, nucleo)
        val contornos = mutableListOf<MatOfPoint>()
        val hierarquia = Mat()
        Imgproc.findContours(mancha, contornos, hierarquia, Imgproc.RETR_LIST, Imgproc.CHAIN_APPROX_SIMPLE)

        val caixas = mutableListOf<FloatArray>()
        for (contorno in contornos.take(1000)) {
            val (pontos, lado) = retangulo(contorno.toList())
            if (lado < 3 || nota(pred, pontos) < 0.5) continue
            val folgada = unclip(pontos, distancia(pontos))
            if (folgada.isEmpty()) continue
            val (caixa, maior) = retangulo(folgada)
            if (maior < 5) continue
            for (i in 0 until 4) {
                caixa[i * 2] = Math.rint((caixa[i * 2] / pred.cols() * larguraFinal).toDouble()).toInt()
                    .coerceIn(0, larguraFinal).toFloat()
                caixa[i * 2 + 1] = Math.rint((caixa[i * 2 + 1] / pred.rows() * alturaFinal).toDouble()).toInt()
                    .coerceIn(0, alturaFinal).toFloat()
            }
            val final = horario(caixa, larguraFinal, alturaFinal)
            if (norma(final, 0, 1).toInt() > 3 && norma(final, 0, 3).toInt() > 3) caixas += final
        }
        (contornos + listOf(acima, mancha, nucleo, hierarquia)).forEach { it.release() }
        return caixas
    }

    /** get_mini_boxes: os cantos do minAreaRect (alto-esq, alto-dir, baixo-dir, baixo-esq) e o menor lado. */
    private fun retangulo(pontos: List<Point>): Pair<FloatArray, Double> {
        val entrada = MatOfPoint2f(*pontos.toTypedArray())
        val ret = Geometry.minAreaRect(entrada)
        val cantos = Mat()
        Geometry.boxPoints(ret, cantos)
        val xy = FloatArray(8)
        cantos.get(0, 0, xy)
        entrada.release()
        cantos.release()
        val p = List(4) { xy[it * 2] to xy[it * 2 + 1] }.sortedBy { it.first }
        val (a, d) = if (p[1].second > p[0].second) p[0] to p[1] else p[1] to p[0]
        val (b, c) = if (p[3].second > p[2].second) p[2] to p[3] else p[3] to p[2]
        return floatArrayOf(a.first, a.second, b.first, b.second, c.first, c.second, d.first, d.second) to
            minOf(ret.size.width, ret.size.height)
    }

    /** box_score_fast: média do mapa dentro da caixa. */
    private fun nota(pred: Mat, caixa: FloatArray): Double {
        val xs = FloatArray(4) { caixa[it * 2] }
        val ys = FloatArray(4) { caixa[it * 2 + 1] }
        val x0 = floor(xs.min()).toInt().coerceIn(0, pred.cols() - 1)
        val x1 = ceil(xs.max()).toInt().coerceIn(0, pred.cols() - 1)
        val y0 = floor(ys.min()).toInt().coerceIn(0, pred.rows() - 1)
        val y1 = ceil(ys.max()).toInt().coerceIn(0, pred.rows() - 1)
        val mascara = Mat.zeros(y1 - y0 + 1, x1 - x0 + 1, CvType.CV_8U)
        val poligono = MatOfPoint(*Array(4) { Point((xs[it] - x0).toInt().toDouble(), (ys[it] - y0).toInt().toDouble()) })
        Imgproc.fillPoly(mascara, listOf(poligono), Scalar(1.0))
        val regiao = pred.submat(Rect(x0, y0, x1 - x0 + 1, y1 - y0 + 1))
        val media = Core.mean(regiao, mascara).`val`[0]
        listOf(mascara, poligono, regiao).forEach { it.release() }
        return media
    }

    /** Quanto a caixa cresce: área × 1,6 / perímetro. */
    private fun distancia(caixa: FloatArray): Double {
        var area = 0.0
        var perimetro = 0.0
        for (i in 0 until 4) {
            val j = (i + 1) % 4
            val (x, y) = caixa[i * 2].toDouble() to caixa[i * 2 + 1].toDouble()
            val (u, v) = caixa[j * 2].toDouble() to caixa[j * 2 + 1].toDouble()
            area += x * v - u * y
            perimetro += hypot(u - x, v - y)
        }
        return abs(area) / 2 * 1.6 / perimetro
    }

    /** order_points_clockwise e clip_det_res. */
    private fun horario(caixa: FloatArray, largura: Int, altura: Int): FloatArray {
        val p = List(4) { caixa[it * 2] to caixa[it * 2 + 1] }.sortedBy { it.first }
        val (tl, bl) = p.take(2).sortedBy { it.second }
        val (tr, br) = p.drop(2).sortedBy { it.second }
        val saida = FloatArray(8)
        listOf(tl, tr, br, bl).forEachIndexed { i, (x, y) ->
            saida[i * 2] = x.coerceIn(0f, largura - 1f).toInt().toFloat()
            saida[i * 2 + 1] = y.coerceIn(0f, altura - 1f).toInt().toFloat()
        }
        return saida
    }

    /** sorted_boxes: por linha (salto de 10 px ou mais no y), e da esquerda para a direita. */
    private fun ordenar(caixas: List<FloatArray>): List<FloatArray> {
        val porY = caixas.sortedBy { it[1] }
        var linha = 0
        return porY.mapIndexed { i, c ->
            if (i > 0 && c[1] - porY[i - 1][1] >= 10) linha++
            linha to c
        }.sortedWith(compareBy({ it.first }, { it.second[0] })).map { it.second }
    }

    private fun norma(c: FloatArray, i: Int, j: Int): Float {
        val dx = c[i * 2] - c[j * 2]
        val dy = c[i * 2 + 1] - c[j * 2 + 1]
        return sqrt(dx * dx + dy * dy)
    }

    /** get_rotate_crop_image: endireita a caixa; a que fica em pé é deitada. */
    private fun recortar(img: Mat, caixa: FloatArray): Mat {
        val largura = maxOf(norma(caixa, 0, 1), norma(caixa, 2, 3)).toInt()
        val altura = maxOf(norma(caixa, 0, 3), norma(caixa, 1, 2)).toInt()
        val de = MatOfPoint2f(*Array(4) { Point(caixa[it * 2].toDouble(), caixa[it * 2 + 1].toDouble()) })
        val para = MatOfPoint2f(Point(0.0, 0.0), Point(largura.toDouble(), 0.0),
            Point(largura.toDouble(), altura.toDouble()), Point(0.0, altura.toDouble()))
        val m = Geometry.getPerspectiveTransform(de, para)
        val saida = Mat()
        Imgproc.warpPerspective(img, saida, m, Size(largura.toDouble(), altura.toDouble()), Imgproc.INTER_CUBIC,
            Core.BORDER_REPLICATE)
        listOf(de, para, m).forEach { it.release() }
        if (saida.rows() / saida.cols().toDouble() >= 1.5) Core.rotate(saida, saida, Core.ROTATE_90_COUNTERCLOCKWISE)
        return saida
    }

    /** Só o reconhecimento de uma imagem BGR, sem detecção: (texto, confiança). */
    fun reconhecer(img: Mat): Pair<String, Float> {
        if (img.empty()) return "" to 0f
        val pronta = preprocessar(img)
        try {
            return reconhecerLotes(listOf(pronta)).first()
        } finally {
            if (pronta !== img) pronta.release()
        }
    }

    /** resize_image_within_bounds: maior lado até 2000, menor a partir de 30, lados múltiplos de 32. */
    private fun preprocessar(img: Mat): Mat {
        var atual = img
        if (maxOf(atual.rows(), atual.cols()) > 2000) atual = escalar(atual, 2000.0 / maxOf(atual.rows(), atual.cols()))
        if (minOf(atual.rows(), atual.cols()) < 30) {
            val antes = atual
            atual = escalar(antes, 30.0 / minOf(antes.rows(), antes.cols()))
            if (antes !== img) antes.release()
        }
        return atual
    }

    private fun escalar(img: Mat, razao: Double): Mat {
        fun lado(v: Int) = Math.rint((v * razao).toInt() / 32.0).toInt() * 32
        val saida = Mat()
        Imgproc.resize(img, saida, Size(lado(img.cols()).toDouble(), lado(img.rows()).toDouble()))
        return saida
    }

    /** Lotes de 6, das mais estreitas para as mais largas; cada lote tem a largura da maior. */
    private fun reconhecerLotes(imgs: List<Mat>): List<Pair<String, Float>> {
        val altura = 48
        val razoes = imgs.map { it.cols() / it.rows().toDouble() }
        val saidas = MutableList(imgs.size) { "" to 0f }
        for (lote in imgs.indices.sortedBy { razoes[it] }.chunked(6)) {
            val largura = (altura * maxOf(320.0 / altura, lote.maxOf { razoes[it] })).toInt()
            val dados = floats(lote.size * 3 * altura * largura)
            lote.forEachIndexed { n, i ->
                val nova = minOf(ceil(altura * razoes[i]).toInt(), largura)
                val menor = Mat()
                Imgproc.resize(imgs[i], menor, Size(nova.toDouble(), altura.toDouble()))
                val pixels = bytes(menor)
                menor.release()
                val fila = FloatArray(nova)
                for (c in 0 until 3) for (y in 0 until altura) {
                    for (x in 0 until nova) fila[x] = NORMAL_REC[pixels[(y * nova + x) * 3 + c].toInt() and 0xFF]
                    dados.position(((n * 3 + c) * altura + y) * largura)
                    dados.put(fila)
                }
            }
            dados.rewind()
            val forma = longArrayOf(lote.size.toLong(), 3, altura.toLong(), largura.toLong())
            OnnxTensor.createTensor(env, dados, forma).use { entrada ->
                rec.run(mapOf(rec.inputNames.first() to entrada)).use { saida ->
                    val tensor = saida[0] as OnnxTensor
                    val (_, passos, classes) = tensor.info.shape.map { it.toInt() }
                    val probs = tensor.floatBuffer
                    lote.forEachIndexed { n, i -> saidas[i] = decodificar(probs, n * passos, passos, classes) }
                }
            }
        }
        return saidas
    }

    private fun floats(n: Int) = ByteBuffer.allocateDirect(n * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()

    /** CTC: o mais provável de cada passo, sem repetidos seguidos nem o branco. */
    private fun decodificar(probs: java.nio.FloatBuffer, inicio: Int, passos: Int, classes: Int): Pair<String, Float> {
        check(classes == alfabeto.size) { "o modelo tem $classes classes e o alfabeto ${alfabeto.size}" }
        val linha = FloatArray(classes)
        val texto = StringBuilder()
        var soma = 0f
        var n = 0
        var anterior = -1
        for (p in 0 until passos) {
            probs.position((inicio + p) * classes)
            probs.get(linha)
            var melhor = 0
            for (k in 1 until classes) if (linha[k] > linha[melhor]) melhor = k
            if (melhor != anterior && melhor != 0) {
                texto.append(alfabeto[melhor])
                soma += linha[melhor]
                n++
            }
            anterior = melhor
        }
        return texto.toString().trim() to if (n == 0) 0f else soma / n
    }

    override fun close() {
        abertas.forEach {
            it.close()
            sessoes.decrementAndGet()
        }
        abertas.clear()                                        // fechar de novo não faz nada
    }
}

/**
 * O ClipperOffset 6.4.2 (pyclipper) para um polígono fechado e convexo, com JT_ROUND e ArcTolerance 0,25.
 * Da união que o Clipper faz no fim, num convexo, só sobra tirar os pontos repetidos e os colineares.
 */
internal fun unclip(caixa: FloatArray, delta: Double): List<Point> {
    // o AddPath trunca para inteiro e tira pontos repetidos
    val p = mutableListOf<Point>()
    for (i in 0 until caixa.size / 2) {
        val ponto = Point(caixa[i * 2].toInt().toDouble(), caixa[i * 2 + 1].toInt().toDouble())
        if (p.lastOrNull() != ponto) p += ponto
    }
    if (p.size > 1 && p.first() == p.last()) p.removeAt(p.lastIndex)
    if (p.size < 3 || delta <= 0) return emptyList()
    var area = 0.0
    for (i in p.indices) {
        val j = p[(i + p.size - 1) % p.size]
        area += (j.x + p[i].x) * (j.y - p[i].y)
    }
    if (-area * 0.5 < 0) p.reverse()

    val tolerancia = minOf(0.25, delta * 0.25)
    val voltas = minOf(PI / acos(1 - tolerancia / delta), delta * PI)
    val seno = sin(2 * PI / voltas)
    val cosseno = cos(2 * PI / voltas)
    val normais = p.indices.map { i ->
        val prox = p[(i + 1) % p.size]
        val f = 1.0 / hypot(prox.x - p[i].x, prox.y - p[i].y)
        Point((prox.y - p[i].y) * f, -(prox.x - p[i].x) * f)
    }
    val saida = mutableListOf<Point>()
    // o Round do Clipper: meio para longe do zero
    fun arredondar(v: Double) = (if (v < 0) v - 0.5 else v + 0.5).toLong().toDouble()
    fun por(j: Int, x: Double, y: Double) {
        saida += Point(arredondar(p[j].x + x * delta), arredondar(p[j].y + y * delta))
    }

    var k = p.lastIndex
    for (j in p.indices) {
        val antes = normais[k]
        val depois = normais[j]
        var sinA = antes.x * depois.y - depois.x * antes.y
        val cosA = antes.x * depois.x + antes.y * depois.y
        if (abs(sinA * delta) < 1.0) {
            if (cosA > 0) {
                por(j, antes.x, antes.y)
                continue
            }
        } else sinA = sinA.coerceIn(-1.0, 1.0)
        if (sinA * delta < 0) {
            por(j, antes.x, antes.y)
            saida += p[j]
            por(j, depois.x, depois.y)
        } else {
            val passos = maxOf(arredondar(voltas / (2 * PI) * abs(atan2(sinA, cosA))).toInt(), 1)
            var x = antes.x
            var y = antes.y
            repeat(passos) {
                por(j, x, y)
                val x2 = x
                x = x * cosseno - seno * y
                y = x2 * seno + y * cosseno
            }
            por(j, depois.x, depois.y)
        }
        k = j
    }
    var i = 0
    while (saida.size > 2 && i < saida.size) {
        val a = saida[(i + saida.size - 1) % saida.size]
        val b = saida[i]
        val c = saida[(i + 1) % saida.size]
        if ((b.x - a.x) * (c.y - b.y) == (b.y - a.y) * (c.x - b.x)) {
            saida.removeAt(i)
            i = maxOf(i - 1, 0)
        } else i++
    }
    return saida
}
