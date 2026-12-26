package io.github.nuccig.hilohelper

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONArray
import org.json.JSONObject
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc
import java.io.File
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class LeitorTest {
    companion object {
        private var maiorNota = 0.0
        private var maiorCirculo = 0.0

        private val carga = lazy { Leitor(Ouro.app, File(Ouro.cartas, "assets")) }

        @AfterClass
        @JvmStatic
        fun fechar() {
            Log.i("LeitorTest", "maior |nota - PC| $maiorNota; maior diferença de círculo $maiorCirculo px")
            if (carga.isInitialized()) carga.value.close()
        }
    }

    private val leitor get() = carga.value

    private fun JSONArray.circulos() = List(length()) { i ->
        getJSONArray(i).let { Circulo(it.getDouble(0), it.getDouble(1), it.getDouble(2)) }
    }

    private fun comparaCirculos(nome: String, pc: List<Circulo>, achados: List<Circulo>, falhas: MutableList<String>) {
        if (pc.size != achados.size) {
            falhas += "$nome: $achados, no PC $pc"
            return
        }
        for ((a, b) in pc.zip(achados)) {
            val d = maxOf(abs(a.cx - b.cx), abs(a.cy - b.cy), abs(a.r - b.r))
            maiorCirculo = maxOf(maiorCirculo, d)
            if (d > 1.5) falhas += "$nome: achou $b, no PC $a"
        }
    }

    private fun caixas(json: JSONArray) = List(json.length()) { i ->
        json.getJSONObject(i).run {
            Caixa(getDouble("x0"), getDouble("y0"), getDouble("x1"), getDouble("y1"), getString("texto"), getDouble("conf"))
        }
    }

    private fun semFalhas(falhas: List<String>) =
        assertTrue("${falhas.size} errados:\n" + falhas.joinToString("\n"), falhas.isEmpty())

    /** Como em preparar.py: o círculo é o recorte inteiro e a memória começa vazia. */
    private fun comparaDica(nome: String, rec: Mat, pc: JSONObject, semNota: Set<Int>, falhas: MutableList<String>) {
        leitor.esquecer()
        val (w, h) = rec.cols() to rec.rows()
        val d = leitor.lerDica(rec, Circulo(w / 2.0, h / 2.0, maxOf(h, w) / 2.0), emptyList(), semNota)
        val alternativas = pc.getJSONArray("alternativas").let { a -> List(a.length()) { a.get(it) } }
        val valor = if (pc.isNull("valor")) null else pc.get("valor")
        val dif = abs(d.conf - pc.getDouble("conf"))
        maiorNota = maxOf(maiorNota, dif)
        if (d.campo != pc.getString("campo") || d.valor != valor || d.alternativas != alternativas || dif > 0.01) {
            falhas += "$nome: leu $d, no PC $pc"
        }
    }

    @Test
    fun recortesComoNoPc() {
        val falhas = mutableListOf<String>()
        val casos = Ouro.grupo("recortes")
        assertEquals(39, casos.size)
        for (caso in casos) {
            val rec = Ouro.imagem(caso.getString("imagem"))
            assertEquals(caso.getString("nome"), caso.getBoolean("parece_texto"), Leitor.pareceTexto(rec))
            comparaDica(caso.getString("nome"), rec, caso.getJSONObject("dica"), emptySet(), falhas)
            rec.release()
        }
        semFalhas(falhas)
    }

    @Test
    fun semOClubeComoNoPc() {
        val falhas = mutableListOf<String>()
        val casos = Ouro.grupo("recortes").filter { it.has("sem_clube") }
        assertEquals(16, casos.size)
        for (caso in casos) {
            val sem = caso.getJSONObject("sem_clube")
            val fora = sem.getJSONArray("itens").let { a -> List(a.length()) { a.getInt(it) }.toSet() }
            val rec = Ouro.imagem(caso.getString("imagem"))
            comparaDica(caso.getString("nome"), rec, sem.getJSONObject("dica"), fora, falhas)
            rec.release()
        }
        semFalhas(falhas)
    }

    @Test
    fun placarRecordeERotulosComoNoPc() {
        for (caso in Ouro.grupo("placar")) {
            val nome = caso.getString("nome")
            val caixas = caixas(caso.getJSONArray("caixas"))
            val pc = caso.getJSONArray("placar")
            fun numero(i: Int) = if (pc.isNull(i)) null else pc.getInt(i)
            assertEquals(nome, Triple(numero(0), numero(1), pc.getBoolean(2)), Leitor.placar(caixas))
            assertEquals(nome, if (caso.isNull("recorde")) null else caso.getInt("recorde"), Leitor.recorde(caixas))
            val linha = if (caso.isNull("linha_rotulos")) null else caso.getJSONObject("linha_rotulos").run {
                val indices = getJSONArray("caixas")
                Linha(getDouble("x0"), getDouble("x1"), getDouble("y0"), getDouble("y1"), getDouble("h"), getInt("n"),
                    List(indices.length()) { caixas[indices.getInt(it)] })
            }
            assertEquals(nome, linha, Leitor.linhaRotulos(caixas))
        }
    }

    @Test
    fun pulosComoNoPc() {
        for (caso in Ouro.grupo("pulos")) {
            val img = Ouro.imagem(caso.getString("imagem"))
            val pc = if (caso.isNull("pulos")) null else caso.getInt("pulos")
            assertEquals(caso.getString("nome"), pc, Leitor.pulos(img, caixas(caso.getJSONArray("caixas"))))
            img.release()
        }
    }

    @Test
    fun circulosComoNoPc() {
        val falhas = mutableListOf<String>()
        for (caso in Ouro.grupo("circulos")) {
            val nome = caso.getString("nome")
            val img = Ouro.imagem(caso.getString("imagem"))
            val candidatos = caso.getJSONArray("candidatos").circulos()
                .map { floatArrayOf(it.cx.toFloat(), it.cy.toFloat(), it.r.toFloat()) }
            comparaCirculos(nome, caso.getJSONArray("circulos").circulos(), Leitor.circulos(img) { candidatos }, falhas)
            comparaCirculos("$nome sem injeção", caso.getJSONArray("circulos_sem_injecao").circulos(), Leitor.circulos(img), falhas)
            img.release()
        }
        semFalhas(falhas)
    }

    @Test
    fun circulosDasRodadasComoNoPc() {
        val falhas = mutableListOf<String>()
        for (rodada in Ouro.grupo("rodadas")) {
            val quadro = Ouro.imagem(rodada.getString("imagem"))
            val (x0, y0, x1, y1) = Leitor.areaUtil(quadro)
            val pc = rodada.getJSONObject("leitura").getJSONArray("recorte")
            assertEquals(rodada.getString("nome"), List(4) { pc.getInt(it) }, listOf(x0, y0, x1, y1))
            val tela = quadro.submat(y0, y1, x0, x1)
            comparaCirculos(rodada.getString("nome"), rodada.getJSONArray("circulos").circulos(), Leitor.circulos(tela), falhas)
            tela.release()
            quadro.release()
        }
        semFalhas(falhas)
    }

    /** Para no meio da leitura com a thread das dicas ocupada: a rodada 0 sem a linha da pergunta. */
    @Test
    fun semPerguntaParaComAsDicasEmAndamento() {
        val rodada = Ouro.grupo("rodadas").first()
        val pc = rodada.getJSONObject("leitura")
        val (x0, y0, x1) = pc.getJSONArray("recorte").let { r -> List(3) { r.getInt(it) } }
        val pergunta = caixas(pc.getJSONArray("caixas")).single { it.texto.startsWith("WILL") }
        val quadro = Ouro.imagem(rodada.getString("imagem"))
        Imgproc.rectangle(quadro, Point(x0.toDouble(), y0 + pergunta.y0 - 4), Point(x1 - 1.0, y0 + pergunta.y1 + 4),
            Scalar(30.0, 8.0, 18.0), -1)
        leitor.esquecer()
        val l = leitor.ler(quadro)
        quadro.release()
        assertEquals(false to "sem_pergunta", l.ok to l.motivo)
        assertEquals("Vega" to emptyList<Dica>(), l.nome to l.dicas)
    }

    @Test
    fun quadroSemTelaNaoLe() {
        for ((h, w, motivo) in listOf(Triple(150, 400, "janela_pequena"), Triple(1280, 592, "procurando"))) {
            val liso = Mat(h, w, CvType.CV_8UC3, Scalar(30.0, 8.0, 18.0))
            val l = leitor.ler(liso)
            assertEquals(false to motivo, l.ok to l.motivo)
            assertEquals(listOf(0, 0, w, h), l.recorte)
            liso.release()
        }
    }

    private fun novoLeitor() = Leitor(Ouro.app, File(Ouro.cartas, "assets"))

    private fun rodada() = Ouro.grupo("rodadas").first()

    private fun Leitor.lerRodada(): Leitura {
        val quadro = Ouro.imagem(rodada().getString("imagem"))
        esquecer()
        return ler(quadro).also { quadro.release() }
    }

    private fun comparaRodada(l: Leitura) {
        val pc = rodada().getJSONObject("leitura").getJSONArray("dicas")
        assertEquals(List(pc.length()) { pc.getJSONObject(it).getString("campo") }, l.dicas.map { it.campo })
        assertEquals(List(pc.length()) { pc.getJSONObject(it).get("valor") }, l.dicas.map { it.valor })
    }

    /** Segura a thread das dicas até o `countDown`: a leitura para na espera por ela. */
    private fun Leitor.segurarDicas() = CountDownLatch(1).also { trava -> fundo.submit { trava.await() } }

    @Test
    fun cargaQueFalhaMantemOBancoAntigo() {
        novoLeitor().use { leitor ->
            assertThrows(IOException::class.java) { leitor.recarregar(pastaComPngIlegivel("leitor")) }
            comparaRodada(leitor.lerRodada())
        }
    }

    @Test
    fun pastaSemImagensNaoTrocaOBanco() {
        novoLeitor().use { leitor ->
            assertThrows(IllegalArgumentException::class.java) { leitor.recarregar(pastaNova("vazia")) }
            comparaRodada(leitor.lerRodada())
        }
    }

    @Test
    fun recarregarECloseEsperamALeitura() {
        val leitor = novoLeitor()
        for (outra in listOf({ leitor.recarregar(pastaComUmaImagem("troca")) }, { leitor.close() })) {
            val trava = leitor.segurarDicas()
            try {
                val leitura = Corrida { leitor.lerRodada() }.parada()
                val depois = Corrida { outra() }
                depois.thread.join(8000)
                assertTrue("não esperou a leitura", depois.thread.isAlive)
                trava.countDown()
                assertTrue(leitura.resultado().ok)
                depois.resultado()
            } finally {
                trava.countDown()
            }
        }
        val erro = assertThrows(IllegalStateException::class.java) { leitor.lerRodada() }
        assertEquals("o leitor já foi fechado", erro.message)
        assertThrows(IllegalStateException::class.java) { leitor.aquecer() }
        assertThrows(IllegalStateException::class.java) { leitor.recarregar(File(Ouro.cartas, "assets")) }
    }

    /** Dois caminhos: a volta antecipada (quadro liso) e a espera das dicas no meio da leitura. */
    @Test
    fun interrompidaSoSoltaOQuadroDepoisDasDicas() {
        novoLeitor().use { leitor ->
            val liso = Mat(1280, 592, CvType.CV_8UC3, Scalar(30.0, 8.0, 18.0))
            for ((nome, quadro) in listOf("liso" to liso, "rodada" to Ouro.imagem(rodada().getString("imagem")))) {
                leitor.esquecer()
                val trava = leitor.segurarDicas()
                try {
                    val corrida = Corrida {
                        Thread.currentThread().interrupt()
                        val saida = runCatching { leitor.ler(quadro) }
                        saida.exceptionOrNull() to Thread.currentThread().isInterrupted
                    }
                    corrida.thread.join(8000)
                    assertTrue("$nome: soltou o quadro antes das dicas", corrida.thread.isAlive)
                    trava.countDown()
                    val (erro, interrompida) = corrida.resultado()
                    assertTrue("$nome: a interrupção se perdeu", interrompida)
                    if (nome == "rodada") assertTrue("$erro", erro is InterruptedException) else assertEquals(null, erro)
                } finally {
                    trava.countDown()
                    quadro.release()
                }
            }
        }
    }

    @Test
    fun quadroSemTresCanaisERecusado() {
        for (tipo in listOf(CvType.CV_8UC4, CvType.CV_8UC1)) {
            val quadro = Mat(1280, 592, tipo, Scalar(30.0, 8.0, 18.0, 255.0))
            val erro = assertThrows(IllegalArgumentException::class.java) { leitor.ler(quadro) }
            assertTrue(erro.message, "CV_8UC3" in erro.message!!)
            quadro.release()
        }
    }

    @Test
    fun cargaQueFalhaFechaOOcr() {
        val antes = Ocr.sessoes.get()
        assertThrows(IOException::class.java) { Leitor(Ouro.app, pastaComPngIlegivel("construtor")) }
        assertEquals(antes, Ocr.sessoes.get())
    }

    @Test
    fun fecharDuasVezesNaoLanca() {
        val leitor = novoLeitor()
        leitor.close()
        leitor.close()
    }
}

/** Uma thread só para a ação; `resultado` espera o fim e repassa o que ela lançou. */
internal class Corrida<T>(acao: () -> T) {
    private val tarefa = FutureTask(acao)
    val thread = Thread(tarefa).apply { start() }

    fun resultado(): T = tarefa.get(60, TimeUnit.SECONDS)

    /** Espera a thread parar num `get` ou `await`. */
    fun parada(): Corrida<T> {
        val limite = System.currentTimeMillis() + 60_000
        while (thread.state != Thread.State.WAITING || thread.stackTrace.none { it.methodName == "ler" }) {
            check(thread.isAlive && System.currentTimeMillis() < limite) { "a thread não parou: ${thread.state}" }
            Thread.sleep(20)
        }
        return this
    }
}
