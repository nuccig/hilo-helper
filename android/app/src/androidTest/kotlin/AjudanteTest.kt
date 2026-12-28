package io.github.nuccig.hilohelper

import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONArray
import org.json.JSONObject
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException
import java.util.concurrent.CountDownLatch
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class AjudanteTest {
    companion object {
        private var maiorConf = 0.0      // |conf - PC| das dicas
        private var maiorChance = 0.0

        private val carga = lazy {
            val cfg = Ouro.manifesto.getJSONObject("config")
            val leitura = cfg.getJSONObject("leitura")
            val pesos = cfg.getJSONObject("pesos")
            Ajudante(Ouro.app, Ouro.cartas, pesos.keys().asSequence().associateWith { pesos.getDouble(it) },
                leitura.getInt("largura_ocr"), leitura.getDouble("nota_minima"), leitura.getInt("threads_ocr"))
        }

        @AfterClass
        @JvmStatic
        fun fechar() {
            Log.i("AjudanteTest", "maior diferença: conf das dicas $maiorConf, chance $maiorChance")
            if (carga.isInitialized()) carga.value.close()
        }
    }

    private val ajudante get() = carga.value

    private fun JSONArray.lista(): List<Any> = List(length()) { get(it) }
    private fun JSONObject.textoOuNulo(chave: String) = if (isNull(chave)) null else getString(chave)
    private fun JSONObject.inteiroOuNulo(chave: String) = if (isNull(chave)) null else getInt(chave)

    private fun JSONObject.mapa(): Map<String, Any> =
        keys().asSequence().associateWith { k -> get(k).let { if (it is JSONArray) it.lista() else it } }

    private fun dica(j: JSONObject): Dica {
        val c = j.getJSONArray("circulo")
        val seg = if (j.isNull("segundo")) null else
            j.getJSONArray("segundo").let { Candidato(it.getString(0), it.get(1), it.getDouble(2)) }
        return Dica(j.getString("campo"), if (j.isNull("valor")) null else j.get("valor"), j.getDouble("conf"),
            Circulo(c.getDouble(0), c.getDouble(1), c.getDouble(2)), seg, j.getJSONArray("alternativas").lista())
    }

    private fun leitura(j: JSONObject) = Leitura(
        ok = j.getBoolean("ok"), motivo = j.getString("motivo"), stat = j.textoOuNulo("stat"),
        atual = j.inteiroOuNulo("atual"), nome = j.textoOuNulo("nome"), ovr = j.inteiroOuNulo("ovr"), pos = j.textoOuNulo("pos"),
        stats = j.getJSONObject("stats").let { s -> s.keys().asSequence().associateWith { s.getInt(it) } },
        dicas = j.getJSONArray("dicas").let { a -> List(a.length()) { dica(a.getJSONObject(it)) } },
        sequencia = j.inteiroOuNulo("sequencia"), pontos = j.inteiroOuNulo("pontos"), pulos = j.inteiroOuNulo("pulos"),
        recorde = j.inteiroOuNulo("recorde"), resultado = j.getBoolean("resultado"),
        recorte = j.getJSONArray("recorte").let { r -> List(4) { r.getInt(it) } }, largura = j.getInt("largura"),
    )

    private fun comparaConselho(nome: String, pc: JSONObject, c: Conselho, falhas: MutableList<String>) {
        val avisos = pc.getJSONArray("avisos").let { a ->
            List(a.length()) { a.getJSONArray(it).let { par -> par.getString(0) to par.getJSONObject(1).mapa() } }
        }
        val esperado = listOf(pc.getBoolean("pronto"), pc.getString("lado"), pc.getString("veredito"), pc.getBoolean("certeza"),
            pc.getString("status"), avisos)
        val obtido = listOf(c.pronto, c.lado, c.veredito, c.certeza, c.status, c.avisos)
        maiorChance = maxOf(maiorChance, abs(c.confianca - pc.getDouble("confianca")))
        if (obtido != esperado || abs(c.confianca - pc.getDouble("confianca")) > 1e-6) {
            falhas += "$nome: $obtido ${c.confianca}, no PC $esperado ${pc.getDouble("confianca")}"
        }
        val p = c.previsao
        if (pc.isNull("previsao") || p == null) {
            if (!(pc.isNull("previsao") && p == null)) falhas += "$nome: previsão $p, no PC ${pc.opt("previsao")}"
            return
        }
        val q = pc.getJSONObject("previsao")
        val unica = if (q.isNull("unica")) null else q.getJSONArray("unica").let { it.getString(0) to it.getInt(1) }
        val dele = listOf(q.getString("stat"), q.getInt("atual"), q.getInt("n"), q.getInt("n_acima"), q.getInt("n_abaixo"),
            q.getInt("empates"), q.getJSONObject("usadas").mapa(), q.getJSONArray("ignoradas").lista(), unica)
        val meu = listOf(p.stat, p.atual, p.n, p.nAcima, p.nAbaixo, p.empates, p.usadas, p.ignoradas, p.unica)
        maiorChance = maxOf(maiorChance, abs(p.pAcima - q.getDouble("p_acima")))
        if (meu != dele || abs(p.pAcima - q.getDouble("p_acima")) > 1e-6) {
            falhas += "$nome: previsão $meu ${p.pAcima}, no PC $dele ${q.getDouble("p_acima")}"
        }
    }

    private fun comparaLeitura(nome: String, pc: Leitura, l: Leitura, falhas: MutableList<String>) {
        // caixas são do OcrTest; círculos e notas têm tolerância própria
        fun semMedidas(x: Leitura) = x.copy(dicas = emptyList(), caixas = emptyList())
        if (semMedidas(pc) != semMedidas(l)) falhas += "$nome: leu ${semMedidas(l)}, no PC ${semMedidas(pc)}"
        if (pc.dicas.map { Triple(it.campo, it.valor, it.alternativas) } != l.dicas.map { Triple(it.campo, it.valor, it.alternativas) }) {
            falhas += "$nome: dicas ${l.dicas}, no PC ${pc.dicas}"
            return
        }
        for ((a, b) in pc.dicas.zip(l.dicas)) {
            val dif = abs(a.conf - b.conf)
            maiorConf = maxOf(maiorConf, dif)
            if (dif > 0.01) falhas += "$nome: conf de $b, no PC $a"
        }
    }

    private fun semFalhas(falhas: List<String>) =
        assertTrue("${falhas.size} errados:\n" + falhas.joinToString("\n"), falhas.isEmpty())

    @Test
    fun rodadasComoNoPc() {
        val falhas = mutableListOf<String>()
        ajudante.leitor.aquecer()
        for (rodada in Ouro.grupo("rodadas")) {
            val nome = rodada.getString("nome")
            val quadro = Ouro.imagem(rodada.getString("imagem"))
            ajudante.leitor.esquecer()
            val inicio = SystemClock.elapsedRealtime()
            val c = ajudante.analisar(quadro)
            val total = SystemClock.elapsedRealtime() - inicio
            val t = ajudante.leitor
            Log.i("AjudanteTest", "$nome: analisar $total ms; OCR ${t.msOcr} ms; dicas na thread ${t.msDicas} ms; " +
                "dicas depois do OCR ${t.msDepois} ms")
            quadro.release()
            comparaLeitura(nome, leitura(rodada.getJSONObject("leitura")), c.leitura!!, falhas)
            comparaConselho(nome, rodada.getJSONObject("conselho"), c, falhas)
        }
        semFalhas(falhas)
    }

    @Test
    fun analisarComLeituraProntaComoNoPc() {
        val falhas = mutableListOf<String>()
        val cobertos = mutableSetOf<String>()
        for (caso in Ouro.grupo("analisar")) {
            val l = leitura(caso.getJSONObject("leitura"))
            val c = ajudante.analisar(l)
            comparaConselho(caso.getString("nome"), caso.getJSONObject("conselho"), c, falhas)
            if (c.certeza) cobertos += "certeza"
            if (c.previsao?.ignoradas?.isNotEmpty() == true) cobertos += "dica descartada"
            if (c.pronto && l.dicas.isEmpty()) cobertos += "sem dica"
            if (c.veredito == "PULAR") cobertos += "dividido"
            val campos = l.dicas.map { it.campo }.filter { it != "desconhecida" }
            if (campos.size > campos.distinct().size) cobertos += "campo repetido"
        }
        assertEquals(setOf("certeza", "dica descartada", "sem dica", "dividido", "campo repetido"), cobertos)
        semFalhas(falhas)
    }

    @Test
    fun recarregarMantemAResposta() {
        val rodada = Ouro.grupo("rodadas").first()
        ajudante.recarregar()
        val quadro = Ouro.imagem(rodada.getString("imagem"))      // lido de novo: passa pelo banco recarregado
        val falhas = mutableListOf<String>()
        comparaConselho("recarregado", rodada.getJSONObject("conselho"), ajudante.analisar(quadro), falhas)
        quadro.release()
        semFalhas(falhas)
    }

    /** Um pacote pequeno: a base inteira e uma imagem. */
    private fun pacote(comBase: Boolean = true, comAssets: Boolean = true) = pastaNova("pacote").also {
        if (comBase) File(Ouro.cartas, "cartas.json").copyTo(File(it, "cartas.json"))
        if (comAssets) porUmaImagem(File(it, "assets"))
    }

    private fun falhaSemDeixarNadaAberto(pasta: File) {
        val antes = Ocr.sessoes.get() to BancoDicas.abertos.get()
        assertThrows(Exception::class.java) { Ajudante(Ouro.app, pasta) }
        assertEquals(antes, Ocr.sessoes.get() to BancoDicas.abertos.get())
    }

    @Test
    fun semCartasFechaOQueAbriu() = falhaSemDeixarNadaAberto(pacote(comBase = false))

    @Test
    fun semAssetsFalhaEFechaOQueAbriu() = falhaSemDeixarNadaAberto(pacote(comAssets = false))

    @Test
    fun baseEBancoTrocamJuntosOuNenhum() {
        val pasta = pacote()
        Ajudante(Ouro.app, pasta).use { a ->
            val antes = a.motor
            val assets = File(pasta, "assets")
            assets.deleteRecursively()
            File(assets, "tipos/x.png").mkdirs()                       // o banco lança no meio da carga
            assertThrows(IOException::class.java) { a.recarregar() }
            assertSame(antes, a.motor)
            assets.deleteRecursively()                                  // sem imagens
            assertThrows(IllegalArgumentException::class.java) { a.recarregar() }
            assertSame(antes, a.motor)
            porUmaImagem(assets)
            a.recarregar()
            assertNotSame(antes, a.motor)
        }
    }

    @Test
    fun recarregarEsperaAAnaliseInteira() {
        val rodada = Ouro.grupo("rodadas").first()
        Ajudante(Ouro.app, pacote()).use { a ->
            val quadro = Ouro.imagem(rodada.getString("imagem"))
            val trava = CountDownLatch(1)
            a.leitor.fundo.submit { trava.await() }
            try {
                val analise = Corrida { a.analisar(quadro) }.parada()
                val troca = Corrida { a.recarregar() }
                troca.thread.join(8000)
                // parada na porta do Ajudante: nem leu a base nova, nem chegou ao leitor
                assertTrue("não esperou a análise", troca.thread.isAlive)
                val onde = troca.thread.stackTrace.first()
                assertEquals(Ajudante::class.java.name, onde.className)
                trava.countDown()
                analise.resultado()
                troca.resultado()
            } finally {
                trava.countDown()
                quadro.release()
            }
        }
    }

    @Test
    fun fecharDuasVezesNaoLanca() {
        val a = Ajudante(Ouro.app, pacote())
        a.close()
        a.close()
    }
}
