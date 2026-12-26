package io.github.nuccig.hilohelper

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class MotorTest {
    private val motor by lazy { Motor(File(Ouro.cartas, "cartas.json")) }

    private fun JSONObject.textoOuNulo(chave: String) = if (isNull(chave)) null else getString(chave)

    private fun JSONArray.lista() = List(length()) { get(it) }

    /** Na ordem das chaves do JSON, que é a do dict do PC: a ordem de descarte depende dela. */
    private fun JSONObject.mapa(): Map<String, Any> =
        keys().asSequence().associateWith { k -> get(k).let { if (it is JSONArray) it.lista() else it } }

    @Test
    fun pesosPadraoSaoOsDoPc() {
        val pc = Ouro.manifesto.getJSONObject("config").getJSONObject("pesos")
        assertEquals(pc.keys().asSequence().associateWith { pc.getDouble(it) }, PESOS_PADRAO)
    }

    @Test
    fun campoRepetidoNaOrdemEntraUmaVez() {
        val p = motor.prever("phy", 78, mapOf("clube" to -1, "liga" to -1, "nacao" to -1), listOf("clube", "liga", "clube", "nacao"))
        assertEquals(listOf("clube", "liga", "nacao"), p.ignoradas)
        assertTrue(p.usadas.isEmpty())
    }

    @Test
    fun preverComoNoPc() {
        val falhas = mutableListOf<String>()
        val cobertos = mutableSetOf<String>()
        val grade = Ouro.grupo("prever")
        for ((n, caso) in grade.withIndex()) {
            val dicas = caso.getJSONObject("dicas").mapa()
            val ordem = if (caso.isNull("ordem_descarte")) null else caso.getJSONArray("ordem_descarte").lista().map { it as String }
            val p = motor.prever(caso.getString("stat"), caso.getInt("atual"), dicas, ordem, caso.textoOuNulo("excluir_id"))
            val pc = caso.getJSONObject("previsao")
            val unica = if (pc.isNull("unica")) null else pc.getJSONArray("unica").let { it.getString(0) to it.getInt(1) }
            val esperado = listOf(pc.getString("stat"), pc.getInt("atual"), pc.getInt("n"), pc.getInt("n_acima"),
                pc.getInt("n_abaixo"), pc.getInt("empates"), pc.getJSONObject("usadas").mapa(),
                pc.getJSONArray("ignoradas").lista(), unica)
            val obtido = listOf(p.stat, p.atual, p.n, p.nAcima, p.nAbaixo, p.empates, p.usadas, p.ignoradas, p.unica)
            if (obtido != esperado || abs(p.pAcima - pc.getDouble("p_acima")) > 1e-6) {
                falhas += "caso $n: $obtido ${p.pAcima}, no PC $esperado ${pc.getDouble("p_acima")}"
            }
            val usadas = pc.getJSONObject("usadas").mapa().values
            if (usadas.any { it !is List<*> }) cobertos += "valor único"
            if (usadas.any { it is List<*> }) cobertos += "lista"
            if (pc.getJSONArray("ignoradas").length() > 0) cobertos += "dica descartada"
            if (dicas.isEmpty()) cobertos += "sem dica"
            if (pc.getInt("empates") > 0) cobertos += "empate"
            if (unica != null) cobertos += "uma carta só"
        }
        assertEquals(setOf("valor único", "lista", "dica descartada", "sem dica", "empate", "uma carta só"), cobertos)
        assertTrue("${falhas.size} de ${grade.size} errados:\n" + falhas.take(20).joinToString("\n"), falhas.isEmpty())
    }

    @Test
    fun identificarComoNoPc() {
        val falhas = mutableListOf<String>()
        val grade = Ouro.grupo("identificar")
        for ((n, caso) in grade.withIndex()) {
            val stats = if (caso.isNull("stats")) null else
                caso.getJSONObject("stats").let { s -> s.keys().asSequence().associateWith { s.getInt(it) } }
            val i = motor.identificar(caso.textoOuNulo("nome"), if (caso.isNull("ovr")) null else caso.getInt("ovr"),
                caso.textoOuNulo("pos"), stats)
            val id = i?.let { motor.id[it] }
            if (id != caso.textoOuNulo("id")) falhas += "caso $n: $id, no PC $caso"
        }
        assertTrue("${falhas.size} de ${grade.size} errados:\n" + falhas.take(20).joinToString("\n"), falhas.isEmpty())
    }
}
