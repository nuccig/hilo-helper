package io.github.nuccig.hilohelper

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class ReconhecerTest {
    private val toleranciaConfianca = 0.02f

    @Test
    fun manifestoBateComOsArquivos() = Ouro.conferirManifesto()

    @Test
    fun recortesLidosComoNoPc() {
        val falhas = mutableListOf<String>()
        var lidos = 0
        Ocr(Ouro.app).use { ocr ->
            assertEquals("alfabeto", Ouro.manifesto.getInt("alfabeto"), ocr.alfabeto.size)
            for (recorte in Ouro.grupo("recortes")) {
                val textos = recorte.getJSONArray("textos")
                for (i in 0 until textos.length()) {
                    val pc = textos.getJSONObject(i)
                    val img = Ouro.imagem(pc.getString("imagem"))
                    val (texto, confianca) = ocr.reconhecer(img)
                    img.release()
                    lidos++
                    if (texto != pc.getString("texto") || abs(confianca - pc.getDouble("conf").toFloat()) > toleranciaConfianca) {
                        falhas += "${pc.getString("imagem")}: leu '$texto' $confianca, no PC '${pc.getString("texto")}' ${pc.getDouble("conf")}"
                    }
                }
            }
        }
        assertTrue("nenhum recorte com texto", lidos > 0)
        assertTrue("$lidos lidos, errados:\n" + falhas.joinToString("\n"), falhas.isEmpty())
    }
}
