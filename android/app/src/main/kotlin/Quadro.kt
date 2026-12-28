package io.github.nuccig.hilohelper

import android.graphics.Rect
import android.media.Image
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc
import java.nio.ByteBuffer

/** O quadro da captura no formato do leitor. Nada aqui passa por arquivo. */
object Quadro {
    fun deImagem(imagem: Image): Mat {
        val plano = imagem.planes[0]
        return converter(plano.buffer, imagem.width, imagem.height, plano.rowStride, plano.pixelStride)
    }

    /** RGBA com sobra no fim de cada linha (a última pode vir sem ela) para BGR de 3 canais, numa cópia. */
    fun converter(buffer: ByteBuffer, largura: Int, altura: Int, rowStride: Int, pixelStride: Int): Mat {
        require(pixelStride == 4 && rowStride >= largura * 4 && buffer.capacity() >= rowStride * (altura - 1L) + largura * 4) {
            "quadro ${largura}x$altura com passo $rowStride/$pixelStride e ${buffer.capacity()} bytes"
        }
        val rgba = Mat(altura, largura, CvType.CV_8UC4, buffer, rowStride.toLong())     // não copia: olha o buffer
        val bgr = Mat()
        Imgproc.cvtColor(rgba, bgr, Imgproc.COLOR_RGBA2BGR)
        rgba.release()
        return bgr
    }

    /** `captura._apagar`: preto nas janelas dadas em pixels da tela, cortadas na borda da imagem. */
    fun apagar(img: Mat, retangulos: List<Rect>): Mat {
        for (r in retangulos) {
            val x0 = r.left.coerceIn(0, img.cols())
            val x1 = r.right.coerceIn(0, img.cols())
            val y0 = r.top.coerceIn(0, img.rows())
            val y1 = r.bottom.coerceIn(0, img.rows())
            if (x1 <= x0 || y1 <= y0) continue
            val corte = img.submat(y0, y1, x0, x1)
            corte.setTo(Scalar(0.0, 0.0, 0.0))
            corte.release()
        }
        return img
    }
}
