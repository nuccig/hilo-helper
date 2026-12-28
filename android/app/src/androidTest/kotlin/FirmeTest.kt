package io.github.nuccig.hilohelper

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.android.OpenCVLoader
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar

/** `testar_firme` (hol/testes.py): as mesmas sequências, as mesmas respostas. */
@RunWith(AndroidJUnit4::class)
class FirmeTest {
    @Before
    fun carregar() = assertTrue(OpenCVLoader.initLocal())

    private val ouro = listOf<Any>("tipo", "rare_gold", "rare_bronze")
    private val psg = listOf<Any>("clube", 73)
    private val cb = listOf<Any>("posicao", "CB")
    private val nada = listOf<Any>("desconhecida")

    private fun dica(d: List<Any>) =
        Dica(d[0] as String, d.getOrNull(1), 0.9, Circulo(0.0, 0.0, 1.0), alternativas = d.drop(2))

    private fun conselho(vararg dicas: List<Any>, atual: Int = 45) = Conselho(
        pronto = true,
        previsao = Previsao("def", atual, 0.5, 0, 0, 0, 0, emptyMap(), emptyList(), null),
        leitura = Leitura(dicas = dicas.map(::dica)),
    )

    private fun ler(f: Firme, agora: Double, vararg dicas: List<Any>, atual: Int = 45): Pair<Conselho, Conselho?> {
        val c = conselho(*dicas, atual = atual)
        return c to f.ler(c, agora)
    }

    @Test
    fun tres_dicas_valem_na_segunda_leitura_igual_e_nao_pioram() {
        val f = Firme()
        assertNull(ler(f, 0.0, ouro, nada, cb).second)
        assertNull(ler(f, 0.5, ouro, psg, cb).second)
        assertTrue(f.reler(0.5) == 0.0)
        val (c, r) = ler(f, 1.0, cb, psg, ouro)
        assertSame(c, r)
        assertTrue(f.reler(1.0) == Double.POSITIVE_INFINITY)
        assertSame("dica saindo da tela não troca a resposta", c, ler(f, 3.0, ouro, nada, cb).second)
        assertTrue(f.reler(3.0) < 5)
        assertSame(c, ler(f, 3.5, nada, nada, nada).second)
        assertSame(c, ler(f, 4.0).second)
        assertSame("dúvida que se resolve não reabre", c, ler(f, 4.5, listOf("tipo", "rare_gold"), psg, cb).second)
        assertNull("dicas novas na mesma pergunta: a antiga some", ler(f, 5.0, ouro, listOf("clube", 21), cb).second)
        assertNull(ler(f, 5.5, ouro, nada, cb).second)
        assertNull("e o prazo recomeça", ler(f, 6.0, ouro, nada, cb).second)
        ler(f, 6.1, ouro, listOf("clube", 21), cb)
        val (d, s) = ler(f, 6.2, ouro, listOf("clube", 21), cb)
        assertSame(d, s)
        assertNull("pergunta nova", ler(f, 7.0, ouro, listOf("clube", 21), cb, atual = 84).second)
    }

    @Test
    fun tres_dicas_paradas_na_tela_nao_precisam_de_outra_leitura() {
        val f = Firme()
        ler(f, 0.0)
        val c = ler(Firme(), 0.0, ouro, nada, cb).first
        assertNull("faltando dica, parada não basta", f.ler(c, 2.0, parada = true))
        val d = ler(Firme(), 0.0, ouro, psg, cb).first
        assertSame(d, f.ler(d, 2.5, parada = true))

        val quadro = Mat.zeros(300, 300, CvType.CV_8UC3)
        val l = Leitura(dicas = listOf(Dica("clube", 73, 0.9, Circulo(100.0, 150.0, 30.0))), recorte = listOf(20, 10, 300, 300))
        val mexeu = quadro.clone()
        mexeu.submat(130, 190, 90, 130).setTo(Scalar(200.0, 200.0, 200.0))
        val ruido = Mat()
        Core.add(quadro, Scalar(4.0, 4.0, 4.0), ruido)
        assertTrue(Firme.paradas(l, quadro, ruido))
        assertFalse(Firme.paradas(l, quadro, mexeu))
        assertFalse(Firme.paradas(l, quadro, null))
    }

    @Test
    fun dica_que_nunca_aparece_responde_depois_de_insistir() {
        val f = Firme()
        assertNull(ler(f, 0.0, ouro, cb).second)
        assertNull(ler(f, 0.5, ouro, cb).second)
        val (c, r) = ler(f, 1.3, ouro, cb)
        assertSame(c, r)
        assertTrue(f.reler(1.3) < 5)
    }

    @Test
    fun alternativas_trocando_de_lugar_sao_a_mesma_leitura() {
        val f = Firme()
        ler(f, 0.0, ouro, listOf("nacao", 18, 215), cb)
        val (c, r) = ler(f, 0.5, ouro, listOf("nacao", 215, 18), cb)
        assertSame(c, r)
    }

    private fun dicaDoPc(j: JSONObject) = Dica(
        j.getString("campo"), if (j.isNull("valor")) null else j.get("valor"), j.getDouble("conf"), Circulo(0.0, 0.0, 1.0),
        alternativas = j.getJSONArray("alternativas").let { a -> List(a.length()) { a.get(it) } })

    /** Grupo `firme` do golden: o que o PC respondeu, passo a passo (testar_firme e as sorteadas). */
    @Test
    fun sequenciasGravadasNoPcComoNoPc() {
        val falhas = mutableListOf<String>()
        for (sequencia in Ouro.grupo("firme")) {
            val f = Firme()
            val passos = sequencia.getJSONArray("passos")
            val lidos = mutableListOf<Conselho>()
            for (n in 0 until passos.length()) {
                val p = passos.getJSONObject(n)
                val pergunta = p.getJSONArray("pergunta")
                val c = Conselho(
                    pronto = true,
                    previsao = Previsao(pergunta.getString(0), pergunta.getInt(1), 0.5, 0, 0, 0, 0, emptyMap(), emptyList(), null),
                    leitura = Leitura(dicas = p.getJSONArray("dicas").let { a -> List(a.length()) { dicaDoPc(a.getJSONObject(it)) } }),
                )
                lidos += c
                val agora = p.getDouble("hora")
                val r = f.ler(c, agora, p.getBoolean("parada"))
                val resposta = if (r == null) null else lidos.indexOfFirst { it === r }
                val doPc = if (p.isNull("resposta")) null else p.getInt("resposta")
                val reler = f.reler(agora)
                val relerDoPc = if (p.get("reler") == "nunca") Double.POSITIVE_INFINITY else p.getDouble("reler")
                if (resposta != doPc || reler != relerDoPc) {
                    falhas += "${sequencia.getString("nome")}, passo $n: resposta $resposta e reler $reler, " +
                        "no PC $doPc e $relerDoPc"
                    break                                  // os passos seguintes herdam o erro
                }
            }
        }
        assertTrue("${falhas.size} sequências erradas:\n" + falhas.joinToString("\n"), falhas.isEmpty())
    }
}
