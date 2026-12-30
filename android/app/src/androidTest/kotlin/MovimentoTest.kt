package io.github.nuccig.hilohelper

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.android.OpenCVLoader
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar

/** A leitura espera a pergunta e a aba das dicas pararem, e nunca para sempre. */
@RunWith(AndroidJUnit4::class)
class MovimentoTest {
    init {
        check(OpenCVLoader.initLocal())
    }

    private val m = Movimento()

    /** Um quadro reduzido com a aba `entrou` colunas para dentro. */
    private fun ver(entrou: Int, agora: Double): Boolean {
        val mini = Mat(192, 96, CvType.CV_8U, Scalar(20.0))
        if (entrou > 0) mini.submat(60, 120, 96 - entrou, 96).setTo(Scalar(120.0))
        return m.ver(mini, agora).also { mini.release() }
    }

    @Test
    fun espera_a_aba_parar() {
        val vistas = listOf(0, 0, 6, 12, 15, 15, 15).mapIndexed { i, x -> ver(x, i * 0.1) }
        assertEquals(listOf(false, false, true, true, true, false, false), vistas)
    }

    @Test
    fun a_tela_que_nunca_para_atrasa_so_uma_vez() {
        val vistas = (0..7).map { ver(if (it % 2 == 0) 0 else 15, it * 0.2) }
        assertEquals(listOf(false, true, true, true, false, false, false, false), vistas)
        ver(15, 1.6)                                            // parou: a espera seguinte é nova
        assertEquals(true, ver(0, 1.8))
    }

    @Test
    fun depois_de_zerar_o_prazo_e_inteiro() {
        ver(0, 0.0)
        ver(5, 0.1)
        m.zerar()                                               // sem quadro por um tempo
        assertEquals(true, ver(10, 0.9))
    }

    @Test
    fun a_pergunta_que_aparece_antes_da_aba_tambem_segura() {
        ver(0, 0.0)
        val mini = Mat(192, 96, CvType.CV_8U, Scalar(20.0))
        mini.submat(128, 131, 12, 84).setTo(Scalar(80.0))      // a linha da pergunta, e a aba ainda fora
        assertEquals(true, m.ver(mini, 0.1))
        assertEquals(false, m.ver(mini, 0.2))
        mini.release()
    }
}
