package io.github.nuccig.hilohelper

import android.graphics.Rect
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.android.OpenCVLoader
import org.opencv.core.CvType
import org.opencv.core.Mat
import java.nio.ByteBuffer

@RunWith(AndroidJUnit4::class)
class QuadroTest {
    @Before
    fun carregar() = assertEquals(true, OpenCVLoader.initLocal())

    /** 4x3 com 8 bytes de sobra por linha e a última sem ela, como o ImageReader pode entregar. */
    private fun quadro(): Mat {
        val passo = 4 * 4 + 8
        val buffer = ByteBuffer.allocateDirect(passo * 2 + 4 * 4)
        for (y in 0 until 3) for (x in 0 until 4) {
            val i = y * passo + x * 4
            buffer.put(i, (200 + x).toByte())      // R
            buffer.put(i + 1, (100 + y).toByte())  // G
            buffer.put(i + 2, 30)                  // B
            buffer.put(i + 3, -1)                  // A
        }
        return Quadro.converter(buffer, 4, 3, passo, 4)
    }

    private fun pixel(m: Mat, x: Int, y: Int) = m.get(y, x).map { it.toInt() }.toIntArray()

    @Test
    fun sobra_de_linha_fica_fora_e_os_canais_saem_em_bgr() {
        val m = quadro()
        assertEquals(CvType.CV_8UC3, m.type())
        assertEquals(4, m.cols())
        assertEquals(3, m.rows())
        for (y in 0 until 3) for (x in 0 until 4) assertArrayEquals(intArrayOf(30, 100 + y, 200 + x), pixel(m, x, y))
        m.release()
    }

    @Test
    fun buffer_curto_e_recusado() {
        assertThrows(IllegalArgumentException::class.java) { Quadro.converter(ByteBuffer.allocateDirect(40), 4, 3, 24, 4) }
    }

    @Test
    fun retangulo_que_sai_da_borda_e_cortado() {
        val m = Quadro.apagar(quadro(), listOf(Rect(2, -5, 90, 2), Rect(-9, 2, 1, 40)))
        for (y in 0 until 3) for (x in 0 until 4) {
            val preto = x >= 2 && y < 2 || x < 1 && y >= 2
            assertArrayEquals("($x, $y)", if (preto) intArrayOf(0, 0, 0) else intArrayOf(30, 100 + y, 200 + x), pixel(m, x, y))
        }
        m.release()
    }

    @Test
    fun retangulo_vazio_ou_de_fora_nao_muda_nada() {
        val m = Quadro.apagar(quadro(), listOf(Rect(1, 1, 1, 3), Rect(3, 2, 2, 1), Rect(10, 10, 20, 20), Rect(-8, -8, -1, -1)))
        for (y in 0 until 3) for (x in 0 until 4) assertArrayEquals(intArrayOf(30, 100 + y, 200 + x), pixel(m, x, y))
        m.release()
    }
}
