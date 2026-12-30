package io.github.nuccig.hilohelper

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.android.OpenCVLoader
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar

/** A leitura espera a aba das dicas parar, e nunca para sempre. */
@RunWith(AndroidJUnit4::class)
class MovimentoTest {
    init {
        check(OpenCVLoader.initLocal())
    }

    private val m = Movimento()

    /** Um quadro reduzido com a aba `entrou` colunas para dentro; `carta`: o cinza do resto da tela. */
    private fun ver(entrou: Int, agora: Double, carta: Double = 20.0): Boolean {
        val mini = Mat(192, 96, CvType.CV_8U, Scalar(20.0))
        mini.submat(0, 192, 0, 60).setTo(Scalar(carta))
        if (entrou > 0) mini.submat(60, 120, 96 - entrou, 96).setTo(Scalar(120.0))
        return m.ver(mini, agora).also { mini.release() }
    }

    @Test
    fun espera_a_aba_parar() {
        val vistas = listOf(0, 0, 6, 12, 15, 15, 15).mapIndexed { i, x -> ver(x, i * 0.1) }
        assertEquals(listOf(false, false, true, true, true, false, false), vistas)
    }

    @Test
    fun a_borda_que_nunca_para_atrasa_so_uma_vez() {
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
    fun o_meio_da_tela_nao_segura_a_leitura() {
        ver(15, 0.0)
        assertEquals(false, ver(15, 0.1, carta = 200.0))
    }
}
