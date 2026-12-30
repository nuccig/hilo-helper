package io.github.nuccig.hilohelper

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Rect
import org.opencv.core.Scalar
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class OcrTest {
    private val toleranciaCaixa = 2.0
    private val toleranciaConfianca = 0.02

    /** A tela do jogo de uma rodada, cortada como o PC cortou. */
    private fun tela(rodada: JSONObject): Mat {
        val (x0, y0, x1, y1) = rodada.getJSONObject("leitura").getJSONArray("recorte").let { r -> List(4) { r.getInt(it) } }
        val quadro = Ouro.imagem(rodada.getString("imagem"))
        val tela = quadro.submat(Rect(x0, y0, x1 - x0, y1 - y0)).clone()
        quadro.release()
        return tela
    }

    private fun caixas(json: JSONArray) = List(json.length()) { i ->
        json.getJSONObject(i).run {
            Caixa(getDouble("x0"), getDouble("y0"), getDouble("x1"), getDouble("y1"), getString("texto"), getDouble("conf"))
        }
    }

    private fun comparar(nome: String, pc: List<Caixa>, lidas: List<Caixa>, falhas: MutableList<String>) {
        if (pc.map { it.texto } != lidas.map { it.texto }) {
            falhas += "$nome: textos ${lidas.map { it.texto }}, no PC ${pc.map { it.texto }}"
            return
        }
        for ((a, b) in pc.zip(lidas)) {
            val caixa = maxOf(abs(a.x0 - b.x0), abs(a.y0 - b.y0), abs(a.x1 - b.x1), abs(a.y1 - b.y1))
            if (caixa > toleranciaCaixa || abs(a.conf - b.conf) > toleranciaConfianca) falhas += "$nome: leu $b, no PC $a"
        }
    }

    @Test
    fun rodadasLidasComoNoPc() {
        val largura = Ouro.manifesto.getJSONObject("config").getJSONObject("leitura").getInt("largura_ocr")
        val falhas = mutableListOf<String>()
        Ocr(Ouro.app).use { ocr ->
            for (rodada in Ouro.grupo("rodadas")) {
                val nome = rodada.getString("nome")
                val pc = caixas(rodada.getJSONObject("leitura").getJSONArray("caixas"))
                assertTrue("$nome sem caixas", pc.isNotEmpty())
                val img = tela(rodada)
                ocr.esquecer()                                  // as rodadas repetem linhas, e o PC leu cada uma sozinha
                val inicio = System.nanoTime()
                val lidas = ocr.texto(img, largura)
                Log.i("OcrTest", "$nome: ${lidas.size} caixas em ${(System.nanoTime() - inicio) / 1_000_000} ms")
                img.release()
                comparar(nome, pc, lidas, falhas)
            }
        }
        assertTrue(falhas.joinToString("\n"), falhas.isEmpty())
    }

    /** Quadro igual não vai à rede; quadro com um pedaço novo só leva à rede o que mudou, e lê o mesmo que um OCR novo. */
    @Test
    fun soOQueMudouVaiARede() {
        val (a, b) = Ouro.grupo("rodadas").take(2).map(::tela)
        val mista = a.clone()                                   // a rodada 0 com a pergunta e os botões da rodada 1
        val corte = Rect(0, a.rows() * 3 / 5, a.cols(), a.rows() - a.rows() * 3 / 5)
        val (de, para) = b.submat(corte) to mista.submat(corte)
        de.copyTo(para)
        val sozinho = Ocr(Ouro.app).use { it.texto(mista) }
        Ocr(Ouro.app).use { ocr ->
            val primeira = ocr.texto(a)
            val todas = ocr.naRede
            assertTrue("nenhuma linha", todas > 5)
            assertEquals(primeira, ocr.texto(a))
            assertEquals("o quadro igual foi à rede", todas, ocr.naRede)
            val lida = ocr.texto(mista)
            val novas = ocr.naRede - todas
            assertTrue("$novas linhas novas de ${lida.size}", novas in 1 until lida.size)
            assertEquals(sozinho.map { it.copy(conf = 0.0) }, lida.map { it.copy(conf = 0.0) })
            ocr.esquecer()
            assertEquals(primeira, ocr.texto(a))
            assertEquals("esquecer não limpou", todas * 2 + novas, ocr.naRede)
        }
        listOf(a, b, mista, de, para).forEach { it.release() }
    }

    /** Os caminhos que as rodadas não passam: faixas pretas, outra redução, texto em pé e lado acima de 2000. */
    @Test
    fun casosDoOcrLidosComoNoPc() {
        val falhas = mutableListOf<String>()
        Ocr(Ouro.app).use { ocr ->
            for (caso in Ouro.grupo("ocr")) {
                val pc = caixas(caso.getJSONArray("caixas"))
                assertTrue("${caso.getString("nome")} sem caixas", pc.isNotEmpty())
                val img = Ouro.imagem(caso.getString("imagem"))
                comparar(caso.getString("nome"), pc, ocr.texto(img, caso.getInt("largura")), falhas)
                img.release()
            }
        }
        assertTrue(falhas.joinToString("\n"), falhas.isEmpty())
    }

    /** Referência medida no PC com pyclipper 1.4.0. */
    @Test
    fun unclipIgualAoPyclipper() {
        val caixa = floatArrayOf(10.7f, 10.2f, 60.9f, 12.4f, 60.1f, 25.6f, 9.9f, 23.4f)
        val pc = "60,6 64,7 66,9 66,25 65,28 63,31 60,31 9,29 5,28 3,26 3,23 4,10 5,6 8,4 10,4".split(" ").toSet()
        assertEquals(pc, unclip(caixa, 6.37).map { "${it.x.toInt()},${it.y.toInt()}" }.toSet())
    }

    @Test
    fun imagemLisaNaoTemCaixas() {
        Ocr(Ouro.app).use { ocr ->
            val lisa = Mat(1280, 592, CvType.CV_8UC3, Scalar(30.0, 8.0, 18.0))
            assertEquals(emptyList<Caixa>(), ocr.texto(lisa))
            lisa.release()
        }
    }

    @Test
    fun sessaoQueFalhaFechaAOutra() {
        val antes = Ocr.sessoes.get()
        assertThrows(Exception::class.java) { Ocr(Ouro.app, modeloDet = "modelos/nao-existe.onnx") }
        assertEquals(antes, Ocr.sessoes.get())
    }

    @Test
    fun fecharDuasVezesNaoLanca() {
        val antes = Ocr.sessoes.get()
        val ocr = Ocr(Ouro.app)
        ocr.close()
        ocr.close()
        assertEquals(antes, Ocr.sessoes.get())
    }
}
