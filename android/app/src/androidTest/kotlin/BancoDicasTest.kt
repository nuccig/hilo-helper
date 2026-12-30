package io.github.nuccig.hilohelper

import android.os.Debug
import android.os.SystemClock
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
import java.io.File
import kotlin.math.abs
import kotlin.random.Random

@RunWith(AndroidJUnit4::class)
class BancoDicasTest {
    companion object {
        private const val TOLERANCIA = 0.01
        private val tempos = mutableListOf<Long>()
        private val triagens = mutableListOf<Long>()
        private val finas = mutableListOf<Long>()
        private var maiorDiferenca = 0.0

        private val carga by lazy {
            val pasta = File(Ouro.cartas, "assets")
            val inicio = SystemClock.elapsedRealtime()
            val banco = BancoDicas(pasta, Ouro.app.assets)
            val ms = SystemClock.elapsedRealtime() - inicio
            System.gc()
            val java = Runtime.getRuntime().run { totalMemory() - freeMemory() }
            Log.i("BancoDicasTest", "carga $ms ms, ${banco.size} itens, memória Java ${java shr 20} MB, " +
                "nativa ${Debug.getNativeHeapAllocatedSize() shr 20} MB")
            banco
        }

        @AfterClass
        @JvmStatic
        fun tempoPorDica() {
            if (tempos.isEmpty()) return
            Log.i("BancoDicasTest", "maior |nota - PC| posição a posição: $maiorDiferenca")
            val t = tempos.sorted()
            Log.i("BancoDicasTest", "por dica: ${t.size} leituras, mediana ${t[t.size / 2]} ms, máximo ${t.last()} ms")
            for ((etapa, ms) in listOf("triagem" to triagens.sorted(), "nota fina" to finas.sorted())) {
                Log.i("BancoDicasTest", "$etapa: mediana ${ms[ms.size / 2]} ms, máximo ${ms.last()} ms")
            }
        }
    }

    private val banco get() = carga

    private fun candidatos(json: JSONArray) = List(json.length()) { i ->
        json.getJSONArray(i).let { Candidato(it.getString(0), it.get(1), it.getDouble(2)) }
    }

    private fun ler(caso: JSONObject, semNota: Set<Int> = emptySet()): List<Candidato> {
        val rec = Ouro.imagem(caso.getString("imagem"))       // o círculo do golden é o recorte inteiro
        val carregado = banco                                 // a carga não entra no tempo da dica
        val inicio = SystemClock.elapsedRealtime()
        val notas = carregado.identificar(rec, semNota)
        tempos += SystemClock.elapsedRealtime() - inicio
        triagens += carregado.msTriagem
        finas += carregado.msFina
        rec.release()
        return notas
    }

    /** O 1º é o mesmo; do 2º ao 5º, quem trocou de lugar tinha no PC uma nota a menos da tolerância. */
    private fun comparar(nome: String, pc: List<Candidato>, lidas: List<Candidato>, falhas: MutableList<String>) {
        val n = minOf(5, pc.size)
        for ((a, b) in pc.take(n).zip(lidas)) maiorDiferenca = maxOf(maiorDiferenca, abs(a.nota - b.nota))
        val igual = lidas.size >= n && (n == 0 && lidas.isEmpty() || n > 0 &&
            lidas[0].campo == pc[0].campo && lidas[0].valor == pc[0].valor &&
            (0 until n).all { i ->
                val (campo, valor, nota) = lidas[i]
                val dele = pc.firstOrNull { it.campo == campo && it.valor == valor }
                abs(nota - pc[i].nota) <= TOLERANCIA && (dele == null || abs(dele.nota - pc[i].nota) <= TOLERANCIA)
            })
        if (!igual) falhas += "$nome: leu ${lidas.take(5)}, no PC ${pc.take(5)}"
    }

    private fun semFalhas(falhas: List<String>) =
        assertTrue("${falhas.size} errados:\n" + falhas.joinToString("\n"), falhas.isEmpty())

    @Test
    fun cargaNaOrdemDoPc() {
        val pc = Ouro.grupo("banco").map { it.getString("campo") to it.get("valor") }
        assertEquals(pc, banco.itens)
    }

    @Test
    fun recortesComoNoPc() {
        val falhas = mutableListOf<String>()
        for (caso in Ouro.grupo("recortes")) {
            comparar(caso.getString("nome"), candidatos(caso.getJSONArray("notas")), ler(caso), falhas)
        }
        semFalhas(falhas)
    }

    @Test
    fun desenhadasComoNoPc() {
        val falhas = mutableListOf<String>()
        var emDuvida = 0
        for (caso in Ouro.grupo("desenhadas")) {
            val nome = caso.getString("nome")
            val lidas = ler(caso)
            comparar(nome, candidatos(caso.getJSONArray("notas")), lidas, falhas)
            // os empatados com o primeiro, como o Leitor vai tirar daqui
            val alternativas = lidas.drop(1).take(3)
                .filter { it.campo == lidas[0].campo && lidas[0].nota - it.nota < MARGEM_DUVIDA }.map { it.valor }
            val pc = caso.getJSONObject("dica").getJSONArray("alternativas").let { a -> List(a.length()) { a.get(it) } }
            if (alternativas != pc) falhas += "$nome: alternativas $alternativas, no PC $pc"
            if (pc.isNotEmpty()) emDuvida++
        }
        assertTrue("nenhum caso em dúvida", emDuvida > 0)
        semFalhas(falhas)
    }

    @Test
    fun semOClubeComoNoPc() {
        val falhas = mutableListOf<String>()
        val casos = Ouro.grupo("recortes").filter { it.has("sem_clube") }
        assertTrue("nenhum recorte de clube", casos.isNotEmpty())
        for (caso in casos) {
            val sem = caso.getJSONObject("sem_clube")
            val fora = sem.getJSONArray("itens").let { a -> List(a.length()) { a.getInt(it) }.toSet() }
            val pc = candidatos(sem.getJSONArray("notas"))
            val lidas = ler(caso, fora)
            if (pc.isNotEmpty() && lidas.isNotEmpty()) maiorDiferenca = maxOf(maiorDiferenca, abs(lidas[0].nota - pc[0].nota))
            if (lidas.isEmpty() != pc.isEmpty() || pc.isNotEmpty() && abs(lidas[0].nota - pc[0].nota) > TOLERANCIA) {
                falhas += "${caso.getString("nome")}: leu ${lidas.take(2)}, no PC ${pc.take(2)}"
            }
        }
        semFalhas(falhas)
    }

    /** Como em hol.testes: a triagem em bloco tem que dar a mesma nota que `nota`, modelo a modelo. */
    @Test
    fun triagemIgualANota() {
        val sorte = Random(0)
        val alvo = FloatArray(LADO_MINI * LADO_MINI * 3) { sorte.nextFloat() * 255 }
        val frente = BooleanArray(LADO_MINI * LADO_MINI) { sorte.nextFloat() > 0.4f }
        val fundo = floatArrayOf(38f, 24f, 30f)
        val triagem = banco.triagem(alvo, fundo, frente)
        val amostra = banco.itens.indices step 19
        val maior = amostra.maxOf { i ->
            abs(triagem[i] - banco.nota(alvo, LADO_MINI, banco.minis[i], fundo, frente))
        }
        Log.i("BancoDicasTest", "triagem x nota: maior diferença $maior em ${amostra.count()} itens")
        assertTrue("diferença $maior", maior < 1e-3)
    }

    @Test
    fun cargaQueFalhaNaoDeixaBancoAberto() {
        val antes = BancoDicas.abertos.get()
        assertThrows(Exception::class.java) { BancoDicas(pastaComPngIlegivel("banco"), Ouro.app.assets) }
        assertEquals(antes, BancoDicas.abertos.get())
    }

    @Test
    fun fecharDuasVezesNaoLanca() {
        val antes = BancoDicas.abertos.get()
        val outro = BancoDicas(pastaComUmaImagem("banco"), Ouro.app.assets)
        outro.close()
        outro.close()
        assertEquals(antes, BancoDicas.abertos.get())
    }
}

/** Pasta nova, só deste teste, no formato dos assets do pacote de cartas. */
internal fun pastaNova(nome: String) = File(Ouro.app.cacheDir, "t001/$nome-${System.nanoTime()}").apply { mkdirs() }

internal fun pastaComUmaImagem(nome: String) = pastaNova(nome).also { porUmaImagem(it) }

internal fun porUmaImagem(assets: File) {
    val png = File(Ouro.cartas, "assets/clubes").listFiles()!!.first { it.name.endsWith(".png") }
    png.copyTo(File(assets, "clubes/${png.name}"))
}

/** Um "png" que é uma pasta: a carga do banco lança no meio. */
internal fun pastaComPngIlegivel(nome: String) = pastaNova(nome).also { File(it, "tipos/x.png").mkdirs() }
