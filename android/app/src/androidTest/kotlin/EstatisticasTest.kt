package io.github.nuccig.hilohelper

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nuccig.hilohelper.Textos.t
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDateTime

@RunWith(AndroidJUnit4::class)
class EstatisticasTest {
    @get:Rule
    val regra = createComposeRule()

    private val pasta = File(Ouro.app.cacheDir, "estatisticas-teste")
    private val arq = File(pasta, "runs.csv")
    private val anterior = Ouro.app.also { Textos.iniciar(it) }.let { Textos.idioma }

    @Before
    fun preparar() {
        pasta.deleteRecursively()
        pasta.mkdirs()
        Textos.usar(Ouro.app, "en")
    }

    @After
    fun limpar() {
        pasta.deleteRecursively()
        Textos.usar(Ouro.app, anterior)
    }

    private fun linhas(): List<List<String>> = regra.onAllNodesWithTag("run").fetchSemanticsNodes()
        .sortedBy { it.positionInRoot.y }
        .map { no -> no.config[SemanticsProperties.Text].map { it.text } }

    private fun esperar(quantas: String) = regra.waitUntil(5_000) {
        regra.onAllNodesWithTag("runs", useUnmergedTree = true).fetchSemanticsNodes()
            .any { no -> no.config[SemanticsProperties.Text].single().text == quantas }
    }

    private fun conferirNumeros(runs: Runs) {
        val s = resumir(runs.historico())
        mapOf(
            "runs" to s.runs.toString(), "pontos" to milhar(s.pontos), "tempo" to duracao(s.tempo),
            "media" to decimal(s.media), "melhor" to s.melhor.toString(), "por_run" to milhar(s.porRun),
            "certezas" to milhar(s.certezas), "riscos" to s.riscos.toString(), "pulos" to s.pulos.toString(),
        ).forEach { (chave, valor) -> regra.onNodeWithTag(chave, useUnmergedTree = true).assertTextEquals(valor) }
    }

    @Test
    fun os_nove_numeros_e_as_8_mais_novas_que_mudam_quando_uma_run_termina() {
        // a primeira de todas é antiga: sem pulos nem tempo
        arq.writeText(
            Runs.COLUNAS.joinToString(";") + "\n" + (1..10).joinToString("") {
                if (it == 10) "2026-12-10T12:00:00;60;1000;;;;;\n"
                else "2026-12-%02dT12:00:00;%d;%d;5;2;1;0.6;120\n".format(it, it, it * 100)
            },
        )
        val runs = Runs(arq)
        regra.setContent { HistoricoNaTela(runs) {} }
        esperar("10")
        conferirNumeros(runs)
        assertEquals((10 downTo 3).map { "12/%02d 12:00".format(it) }, linhas().map { it[0] })
        assertEquals(listOf("12/10 12:00", "60", "1,000", "-"), linhas().first())

        runs.gravar(Fim(70, 2000, certezas = 7, riscos = 3, pulos = 2, segundos = 600.0))
        esperar("11")
        conferirNumeros(runs)
        assertEquals(8, linhas().size)
        assertEquals(listOf("70", "2,000", "10 min"), linhas().first().drop(1))
    }

    @Test
    fun sem_runs_so_a_frase() {
        var lido by mutableStateOf<List<Run>?>(null)
        regra.setContent { TelaEstatisticas(lido) {} }
        regra.onNodeWithText(t("estat.vazia")).assertDoesNotExist()     // ainda lendo: nada
        lido = emptyList()
        regra.onNodeWithText(t("estat.vazia")).assertExists()
        regra.onAllNodesWithTag("runs", useUnmergedTree = true).fetchSemanticsNodes().let { assertEquals(0, it.size) }
        assertEquals(emptyList<List<String>>(), linhas())
    }
}
