package io.github.nuccig.hilohelper

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import org.opencv.android.OpenCVLoader
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.ceil

/** Porte do RapidOCR 3.10.1: mesmos modelos, mesma conta antes e depois da rede. */
class Ocr(contexto: Context, threads: Int = 6) : AutoCloseable {
    private val env = OrtEnvironment.getEnvironment()
    private val rec: OrtSession
    val alfabeto: List<String>

    init {
        check(OpenCVLoader.initLocal()) { "OpenCV não carregou" }
        rec = sessao(contexto, "modelos/PP-OCRv6_rec_small.onnx", threads)
        // as mesmas quebras do splitlines() do Python
        val linhas = rec.metadata.customMetadata.getValue("character")
            .split(Regex("\r\n|[\n\r\u000B\u000C\u001C\u001D\u001E\u0085\u2028\u2029]"))
        alfabeto = listOf("blank") + (if (linhas.last().isEmpty()) linhas.dropLast(1) else linhas) + " "
    }

    private fun sessao(contexto: Context, modelo: String, threads: Int): OrtSession {
        val bytes = contexto.assets.open(modelo).use { it.readBytes() }
        return OrtSession.SessionOptions().use {
            it.setIntraOpNumThreads(threads.coerceIn(1, Runtime.getRuntime().availableProcessors()))
            env.createSession(bytes, it)
        }
    }

    /** Só o reconhecimento de uma imagem BGR, sem detecção: (texto, confiança). */
    fun reconhecer(img: Mat): Pair<String, Float> {
        if (img.empty()) return "" to 0f
        val pronta = preprocessar(img)
        try {
            return linha(pronta)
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

    private fun linha(img: Mat): Pair<String, Float> {
        val altura = 48
        val razao = img.cols() / img.rows().toDouble()
        val largura = (altura * maxOf(320.0 / altura, razao)).toInt()
        val nova = minOf(ceil(altura * razao).toInt(), largura)

        val menor = Mat()
        Imgproc.resize(img, menor, Size(nova.toDouble(), altura.toDouble()))
        val pixels = ByteArray(nova * altura * 3)
        menor.get(0, 0, pixels)
        menor.release()

        val dados = ByteBuffer.allocateDirect(3 * altura * largura * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        for (y in 0 until altura) for (x in 0 until nova) for (c in 0 until 3) {
            val v = pixels[(y * nova + x) * 3 + c].toInt() and 0xFF
            dados.put((c * altura + y) * largura + x, (v / 255f - 0.5f) / 0.5f)
        }

        OnnxTensor.createTensor(env, dados, longArrayOf(1, 3, altura.toLong(), largura.toLong())).use { entrada ->
            rec.run(mapOf(rec.inputNames.first() to entrada)).use { saida ->
                val tensor = saida[0] as OnnxTensor
                val (_, passos, classes) = tensor.info.shape.map { it.toInt() }
                return decodificar(tensor.floatBuffer, passos, classes)
            }
        }
    }

    /** CTC: o mais provável de cada passo, sem repetidos seguidos nem o branco. */
    private fun decodificar(probs: java.nio.FloatBuffer, passos: Int, classes: Int): Pair<String, Float> {
        check(classes == alfabeto.size) { "o modelo tem $classes classes e o alfabeto ${alfabeto.size}" }
        val linha = FloatArray(classes)
        val texto = StringBuilder()
        var soma = 0f
        var n = 0
        var anterior = -1
        for (p in 0 until passos) {
            probs.position(p * classes)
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

    override fun close() = rec.close()
}
