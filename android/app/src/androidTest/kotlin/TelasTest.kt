package io.github.nuccig.hilohelper

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nuccig.hilohelper.Textos.t
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

/** Texto cortado: passa da caixa, é escondido pelo pai na largura, ou uma palavra quebra no meio. */
internal fun ComposeTestRule.cortados(): List<String> {
    waitForIdle()
    val nos = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true)
        .fetchSemanticsNodes()
    assertTrue("nenhum texto na tela", nos.isNotEmpty())
    return runOnIdle {
        nos.mapNotNull { no ->
            val medidas = mutableListOf<TextLayoutResult>()
            no.config[SemanticsActions.GetTextLayoutResult].action!!(medidas)
            val medida = medidas.single()
            val texto = medida.layoutInput.text.text
            val partida = (0 until medida.lineCount - 1).any { linha ->
                val fim = medida.getLineEnd(linha)
                fim in 1 until texto.length && !texto[fim - 1].isWhitespace() && !texto[fim].isWhitespace() &&
                    texto[fim - 1] !in "-/"
            }
            val escondido = no.boundsInRoot.height > 0 && no.boundsInRoot.width < no.size.width - 1
            /* hasVisualOverflow de um BasicText(String) vem das semânticas medido sem a caixa real e acusa tudo:
               comparam-se as linhas com o tamanho do nó. */
            val largo = (0 until medida.lineCount).any { medida.getLineRight(it) - medida.getLineLeft(it) > no.size.width + 1 }
            val alto = medida.multiParagraph.height > no.size.height + 1
            texto.takeIf { largo || alto || medida.multiParagraph.didExceedMaxLines || partida || escondido }
        }
    }
}

@RunWith(AndroidJUnit4::class)
class TelasTest {
    @get:Rule
    val regra = createComposeRule()

    private val anterior = Ouro.app.also { Textos.iniciar(it) }.let { Textos.idioma }

    @After
    fun voltar() = Textos.usar(Ouro.app, anterior)

    @Test
    fun nenhum_texto_cortado_nos_5_idiomas() {
        var largura by mutableStateOf(412)
        var situacao by mutableStateOf<Situacao?>(null)          // nula: o menu
        var historico by mutableStateOf<List<Run>?>(null)        // não nulo: as estatísticas
        var passo by mutableStateOf(0)                           // 1 a 3: o guia
        var cartas by mutableStateOf<Pair<String, Int>?>(null)   // a linha "Update cards"
        var programa by mutableStateOf<Programa.Estado?>(null)  // a linha "Check for app updates"
        regra.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(largura.dp, 800.dp))) {
                val s = situacao
                val h = historico
                when {
                    passo > 0 -> TelaGuia(passo, pronto = true, treino = true, {}, {}, {}, {})
                    h != null -> TelaEstatisticas(h) {}
                    s == null -> TelaMenu({}, {}, {}, {}, {}, {}, {}, {}, {}, cartas, versao = "1.4.0", programa = programa)
                    else -> TelaInicial(s, {}, {}, {}, {})
                }
            }
        }
        val situacoes = listOf(
            Situacao(baixado = 1_500_000L to 3_600_000L),
            Situacao(semInternet = true),
            Situacao(sobrepor = true, notificacoes = true, cartas = true),
        )
        // números grandes: 1.234.567 pontos e 123 h 45
        val grande = Run(LocalDateTime.of(2026, 12, 28, 23, 59), 1234, 1_234_567, 1234, 1234, 1234, 0.54, 445_500.0)
        val defeitos = mutableListOf<String>()
        for (idioma in Textos.IDIOMAS.keys) for (dp in listOf(412, 360)) {
            regra.runOnIdle { Textos.usar(Ouro.app, idioma); largura = dp }
            for (s in situacoes) {
                regra.runOnIdle { situacao = s }
                defeitos += regra.cortados().map { "$idioma $dp primeira: $it" }
            }
            for ((nome, runs) in listOf("estatísticas" to List(8) { grande }, "sem runs" to emptyList())) {
                regra.runOnIdle { historico = runs }
                defeitos += regra.cortados().map { "$idioma $dp $nome: $it" }
                regra.onNodeWithContentDescription(t("tutorial.voltar")).assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            }
            regra.runOnIdle { historico = null }
            for (n in 1..3) {
                regra.runOnIdle { passo = n }
                defeitos += regra.cortados().map { "$idioma $dp guia $n: $it" }
                val botoes = regra.onAllNodes(hasClickAction())
                for (i in botoes.fetchSemanticsNodes().indices) botoes[i].assertHeightIsAtLeast(48.dp)
            }
            regra.runOnIdle { passo = 0; situacao = null }
            // as linhas na ordem do protótipo
            val ordem = listOf("estatisticas", "tutorial", "demo", "novidades", "idioma", "cartas", "procurar").map { t("menu.$it") }
            val alturas = ordem.map { regra.onNodeWithText(it).fetchSemanticsNode().positionInRoot.y }
            assertEquals("ordem do menu", alturas.sorted(), alturas)
            for (estado in listOf(null, "procurando_cartas", "baixando_cartas", "cartas_ok", "cartas_erro")) {
                regra.runOnIdle { cartas = estado?.let { it to 123_456 } }
                defeitos += regra.cortados().map { "$idioma $dp menu $estado: $it" }
                val linha = estado?.let { t("recado.$it", "n" to 123_456) } ?: t("menu.cartas")
                regra.onNodeWithText(linha).assertHeightIsAtLeast(48.dp)
            }
            regra.runOnIdle { cartas = null }
            val nova = "10.10.10"
            val linhas = mapOf(
                null to t("menu.procurar"),
                Programa.Estado(Programa.Fase.PROCURANDO) to t("android.procurando_versao"),
                Programa.Estado(Programa.Fase.EM_DIA) to t("recado.em_dia", "versao" to "1.4.0"),
                Programa.Estado(Programa.Fase.SEM_INTERNET) to t("recado.sem_internet"),
                Programa.Estado(Programa.Fase.NOVA, nova) to t("menu.atualizar", "versao" to nova),
                Programa.Estado(Programa.Fase.BAIXANDO, nova) to t("android.baixando_versao", "versao" to nova),
                Programa.Estado(Programa.Fase.BAIXANDO, nova, 100) to t("android.baixando_versao", "versao" to nova),
                Programa.Estado(Programa.Fase.FALHOU, nova) to t("android.atualizacao_falhou"),
            )
            for ((estado, linha) in linhas) {
                regra.runOnIdle { programa = estado }
                defeitos += regra.cortados().map { "$idioma $dp menu $estado: $it" }
                regra.onNodeWithText(linha).assertHeightIsAtLeast(48.dp)
                if (estado?.porcento == 100) regra.onNodeWithText("100%").assertExists()
            }
            regra.runOnIdle { programa = null }
            // a lista de idiomas aberta, e fechada de novo
            regra.onNodeWithText(t("menu.idioma")).performClick()
            defeitos += regra.cortados().map { "$idioma $dp idiomas: $it" }
            regra.onNodeWithText(t("menu.idioma")).performClick()
            val toques = regra.onAllNodes(hasClickAction())
            for (i in toques.fetchSemanticsNodes().indices) toques[i].assertHeightIsAtLeast(48.dp)
        }
        assertEquals(emptyList<String>(), defeitos)
    }

    @Test
    fun a_busca_acha_uma_palavra_partida() {
        regra.setContent { Texto("Benachrichtigungseinstellungen", 16, 20, Modifier.width(60.dp)) }
        assertEquals(listOf("Benachrichtigungseinstellungen"), regra.cortados())
    }
}
