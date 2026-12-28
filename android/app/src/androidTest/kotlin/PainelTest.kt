package io.github.nuccig.hilohelper

import android.content.Intent
import android.graphics.Rect
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.nuccig.hilohelper.Textos.t
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

private fun dica(campo: String, valor: Any?) = Dica(campo, valor, 0.9, Circulo(0.0, 0.0, 1.0))

private val TRES_DICAS = listOf(dica("clube", 115841), dica("liga", 13), dica("posicao", "ST"))
private val CINCO_DICAS = listOf(
    dica("tipo", "rare_gold"), dica("liga", 2211), dica("nacao", 14), dica("desconhecida", null), dica("posicao", "CDM"),
)

private fun conselho(
    veredito: String, lado: String = veredito, n: Int = 37, acima: Int = 23, pulos: Int? = 2, confianca: Double = 0.62,
    dicas: List<Dica> = TRES_DICAS, unica: Pair<String, Int>? = null, semDicas: Boolean = false,
    ignoradas: List<String> = emptyList(),
) = Conselho(
    pronto = true, veredito = veredito, lado = lado, confianca = confianca, certeza = veredito != "PULAR",
    leitura = Leitura(pulos = pulos, dicas = dicas),
    previsao = Previsao("phy", 74, confianca, n, acima, n - acima, 0, if (semDicas) emptyMap() else mapOf("liga" to 13), ignoradas, unica),
)

/** Os estados da captura do protótipo, na ordem dele. */
private val ESTADOS: List<Pair<String, Conselho?>> = listOf(
    "higher" to conselho("ACIMA", acima = 37),
    "lower" to conselho("ABAIXO", n = 21, acima = 0),
    "skip" to conselho("PULAR", "ACIMA"),
    "risk" to conselho("PULAR", "ACIMA", pulos = 0),
    "waiting" to null,
    "stopped" to null,
)

/** O pior texto que cada ramo pode dar. */
private val PIORES: List<Pair<String, Conselho>> = listOf(
    "unica" to conselho("ACIMA", n = 1, acima = 1, dicas = CINCO_DICAS, unica = "Alexander Trent-Arnoldsson Bartholomew" to 91),
    "pulo_sem_saber" to conselho("PULAR", "ABAIXO", n = 1234, acima = 500, pulos = null, confianca = 0.99, dicas = CINCO_DICAS),
    "sem_dicas_arriscar" to conselho("PULAR", "ABAIXO", n = 19000, acima = 9000, pulos = 0, dicas = CINCO_DICAS, semDicas = true),
    "sem_dicas_pulo" to conselho("PULAR", "ABAIXO", n = 19000, acima = 9000, confianca = 0.99, dicas = CINCO_DICAS,
        semDicas = true, ignoradas = listOf("liga")),
    "todas" to conselho("ABAIXO", n = 12345, acima = 0, dicas = CINCO_DICAS),
)

/** Os cartões de fim: o bom, o comum, o sem recorde lido e os maiores números. */
private val FINS = listOf(
    "fim_bom" to Fim(64, 1_240, recorde = 81),
    "fim_comum" to Fim(12, 180, recorde = 81),
    "fim_sem_recorde" to Fim(7, 90),
    "fim_recorde_novo" to Fim(999, 9_999_999, recorde = 999, novoRecorde = true),
    "fim_maiores" to Fim(999, 9_999_999, recorde = 999),
    "fim_sufoco" to Fim(120, 9_999_999, recorde = 120, sufoco = 0.12),
    "fim_longe" to Fim(1, 10, recorde = 999),
)

private val CODIGOS = listOf(
    "carregando", "baixando_cartas", "sem_cartas", "erro_carregar", "procurando", "revelando", "sem_pergunta",
    "lendo_dicas", "sem_numero", "janela_pequena", "erro_captura", "erro_leitura",
)

private fun prepararCartas() {
    val dados = File(Ouro.app.filesDir, "dados")
    if (!Cartas.prontas(dados)) Ouro.cartas.copyRecursively(dados, overwrite = true)
}

@RunWith(AndroidJUnit4::class)
class PainelTest {
    @get:Rule
    val regra = createComposeRule()

    private val anterior = Ouro.app.also { Textos.iniciar(it); prepararCartas() }.let { Textos.idioma }

    private var quadro by mutableStateOf<Triple<Conselho?, String, Int>>(Triple(null, "procurando", 411))
    private var aberto by mutableStateOf(true)
    private var fim by mutableStateOf<Fim?>(null)
    private var recomecos = 0
    private var estatisticas = 0

    @After
    fun voltar() = Textos.usar(Ouro.app, anterior)

    private fun montar(fonte: Float = 1f) = regra.setContent {
        val (c, codigo, largura) = quadro
        DeviceConfigurationOverride(
            DeviceConfigurationOverride.ForcedSize(DpSize(largura.dp, 800.dp)) then DeviceConfigurationOverride.FontScale(fonte)
        ) {
            ConteudoDoPainel(c, codigo, aberto, largura, { recomecos++ }, { aberto = !aberto }, fim) { estatisticas++ }
        }
    }

    private val menores = mutableMapOf<String, Float>()

    /** Texto cortado: passa da caixa, é escondido pelo pai na largura, ou uma palavra quebra no meio (como em TelasTest). */
    private fun cortados(onde: String = ""): List<String> {
        regra.waitForIdle()
        val nos = regra.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true)
            .fetchSemanticsNodes()
        assertTrue("nenhum texto na tela", nos.isNotEmpty())
        return regra.runOnIdle {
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
                val largo = (0 until medida.lineCount).any { medida.getLineRight(it) - medida.getLineLeft(it) > no.size.width + 1 }
                val alto = medida.multiParagraph.height > no.size.height + 1
                // o tamanho que a redução escolheu, pela altura da primeira linha
                val linha = medida.multiParagraph.getLineHeight(0) / medida.layoutInput.density.density
                if (texto.length > 20) menores.merge(onde, linha, ::minOf)
                texto.takeIf { largo || alto || medida.multiParagraph.didExceedMaxLines || partida || escondido }
            }
        }
    }

    private fun conferirTudo(fonte: Float) {
        montar(fonte)
        val defeitos = mutableListOf<String>()
        for (idioma in Textos.IDIOMAS.keys) for (largura in listOf(411, 360)) {
            val faixa = if (largura < 390) 131.dp else 150.dp
            val casos = ESTADOS.map { (nome, c) -> Triple(nome, c, if (nome == "stopped") "parou" else "procurando") } +
                PIORES.map { (nome, c) -> Triple(nome, c, "procurando") } + CODIGOS.map { Triple(it, null, it) }
            for ((nome, c, codigo) in casos + FINS.map { Triple(it.first, null, "procurando") }) {
                regra.runOnIdle {
                    Textos.usar(Ouro.app, idioma)
                    quadro = Triple(c, codigo, largura)
                    fim = FINS.toMap()[nome]
                }
                val onde = "$idioma $largura $nome"
                defeitos += cortados(onde).map { "$onde cortado: $it" }
                val caixa = regra.onNodeWithTag("cartao", useUnmergedTree = true).getUnclippedBoundsInRoot()
                if (caixa.height > faixa) defeitos += "$onde alto: ${caixa.height} > $faixa"
            }
        }
        menores.entries.sortedBy { it.value }.take(8).forEach { Log.i("HiLoTeste", "menor linha ${it.value} dp: ${it.key}") }
        assertEquals(emptyList<String>(), defeitos)
        // abaixo disto a frase já não se lê no celular
        assertTrue("letra pequena demais: ${menores.minByOrNull { it.value }}", menores.values.min() >= 12f)
    }

    @Test
    fun cada_estado_cabe_na_faixa_sem_texto_cortado_nos_5_idiomas() = conferirTudo(1f)

    @Test
    fun a_fonte_grande_do_sistema_nao_muda_o_painel() = conferirTudo(2f)

    @Test
    fun o_cartao_de_fim_tem_estrela_no_bom_numeros_anuncio_e_atalho() {
        Textos.usar(Ouro.app, "en")
        montar()
        fun mostrar(nome: String) = regra.runOnIdle { fim = FINS.toMap().getValue(nome) }
        mostrar("fim_bom")
        regra.onNodeWithContentDescription("What a run!\n17 short of your record.\nStreak: 64\nPoints: 1,240\nRecord: 81").assertExists()
        regra.onNodeWithTag("estrela", useUnmergedTree = true).assertExists()
        regra.onNodeWithText("1,240").assertExists()
        val atalho = regra.onNodeWithTag("atalho", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("toque de ${atalho.height}", atalho.height >= 48.dp)
        regra.onNodeWithText("Your stats").performClick()
        regra.runOnIdle { assertEquals(1, estatisticas); assertTrue("o atalho encolheu o painel", aberto) }
        mostrar("fim_comum")
        regra.onNodeWithText("Run over").assertExists()
        regra.onNodeWithTag("estrela", useUnmergedTree = true).assertDoesNotExist()
        mostrar("fim_sem_recorde")
        regra.onNodeWithText("-").assertExists()
        regra.onNodeWithContentDescription("Run over\nStreak: 7\nPoints: 90\nRecord: -").assertExists()
        mostrar("fim_recorde_novo")
        regra.onNodeWithText("New record!").assertExists()
        regra.onNodeWithTag("estrela", useUnmergedTree = true).assertExists()
    }

    @Test
    fun nomes_anuncio_e_botao_de_recomecar() {
        Textos.usar(Ouro.app, "en")
        montar()
        regra.onNodeWithContentDescription(t("android.painel.encolher")).assertExists()
        regra.onNodeWithContentDescription("Finding the game. Open Higher or Lower.").assertExists()
        regra.runOnIdle { quadro = Triple(ESTADOS[3].second, "", 411) }
        regra.onNodeWithContentDescription("Higher?. 23 of 37 possible cards are higher.\nNo skips: risk Higher.").assertExists()
        regra.onNodeWithText("Higher?").assertExists()
        regra.onNodeWithText("62%").assertExists()
        // o toque de acessibilidade encolhe e abre
        regra.onNodeWithContentDescription(t("android.painel.encolher")).performSemanticsAction(SemanticsActions.OnClick)
        regra.onNodeWithTag("ponto", useUnmergedTree = true).assertExists()
        regra.onNodeWithContentDescription(t("android.painel.abrir")).performSemanticsAction(SemanticsActions.OnClick)
        // unânime não tem porcentagem
        regra.runOnIdle { quadro = Triple(ESTADOS[0].second, "", 411) }
        regra.onNodeWithText("Higher").assertExists()
        regra.onNodeWithText("62%").assertDoesNotExist()
        regra.runOnIdle { quadro = Triple(null, "parou", 411) }
        regra.onNodeWithText("Start again").performClick()
        regra.runOnIdle { assertEquals(1, recomecos) }
    }
}

/** A janela de verdade, com toques injetados no sistema. Precisa da tela ligada. */
@RunWith(AndroidJUnit4::class)
class PainelJanelaTest {
    private val instrumentacao = InstrumentationRegistry.getInstrumentation()
    private val app = Ouro.app
    private val dp = app.resources.displayMetrics.density
    private lateinit var fundo: ComponentActivity
    private lateinit var painel: Painel
    private var fechamentos = 0
    private var recomecos = 0
    private var estatisticas = 0
    private var mudancas = 0
    private val anterior = app.also { Textos.iniciar(it) }.let { Textos.idioma }

    private fun comando(c: String) =
        ParcelFileDescriptor.AutoCloseInputStream(instrumentacao.uiAutomation.executeShellCommand(c)).use { it.readBytes() }

    private fun <T> naTela(f: () -> T): T {
        var r: T? = null
        instrumentacao.runOnMainSync { r = f() }
        @Suppress("UNCHECKED_CAST")
        return r as T
    }

    private fun assentar() {
        instrumentacao.waitForIdleSync()
        SystemClock.sleep(400)
    }

    @Before
    fun preparar() {
        comando("input keyevent KEYCODE_WAKEUP")
        comando("wm dismiss-keyguard")
        comando("appops set ${app.packageName} SYSTEM_ALERT_WINDOW allow")
        prepararCartas()
        naTela { Textos.usar(app, "en") }
        fundo = instrumentacao.startActivitySync(
            Intent(app, ComponentActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ) as ComponentActivity
        naTela { fundo.setContentView(FrameLayout(fundo).apply { setBackgroundColor(0xFF10231F.toInt()) }) }
        painel = naTela {
            val contexto = app.getSystemService(android.hardware.display.DisplayManager::class.java).getDisplay(0).let {
                app.createDisplayContext(it).createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
            }
            Painel(contexto).also { p ->
                p.aoFechar = { fechamentos++ }
                p.aoRecomecar = { recomecos++ }
                p.aoVerEstatisticas = { estatisticas++ }
                p.aoMudar = { mudancas++ }
                p.mostrar(ESTADOS[0].second!!)
            }
        }
        assentar()
    }

    @After
    fun desfazer() {
        naTela {
            painel.fechar()
            fundo.finish()
            Textos.usar(app, anterior)
        }
    }

    private val tela get() = fundo.windowManager.maximumWindowMetrics.bounds

    /** O retângulo que o serviço apaga, conferido contra onde a janela está de verdade. */
    private fun cartao(): Rect = naTela {
        val r = painel.retangulos().first()
        val (x, y) = IntArray(2).also { painel.view.getLocationOnScreen(it) }
        assertTrue("retângulo $r, janela em ($x, $y) ${painel.view.width}x${painel.view.height}",
            abs(r.left - x) <= 1 && abs(r.top - y) <= 1 && r.width() == painel.view.width && r.height() == painel.view.height)
        r
    }

    private fun evento(acao: Int, vararg dedos: Pair<Float, Float>, inicio: Long) {
        val props = Array(dedos.size) { MotionEvent.PointerProperties().apply { id = it; toolType = MotionEvent.TOOL_TYPE_FINGER } }
        val coords = Array(dedos.size) { i ->
            MotionEvent.PointerCoords().apply { x = dedos[i].first; y = dedos[i].second; pressure = 1f; size = 1f }
        }
        val e = MotionEvent.obtain(inicio, SystemClock.uptimeMillis(), acao, dedos.size, props, coords,
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0)
        assertTrue(instrumentacao.uiAutomation.injectInputEvent(e, true))
        e.recycle()
        SystemClock.sleep(20)
    }

    /** Arrasta um dedo de `de` até `ate`, sem soltar. */
    private fun arrastar(de: Pair<Float, Float>, ate: Pair<Float, Float>): Long {
        val t = SystemClock.uptimeMillis()
        evento(MotionEvent.ACTION_DOWN, de, inicio = t)
        for (i in 1..10) {
            evento(MotionEvent.ACTION_MOVE, de.first + (ate.first - de.first) * i / 10 to de.second + (ate.second - de.second) * i / 10, inicio = t)
        }
        assentar()
        return t
    }

    private fun soltar(em: Pair<Float, Float>, t: Long, acao: Int = MotionEvent.ACTION_UP) {
        evento(acao, em, inicio = t)
        assentar()
    }

    private fun tocar(em: Pair<Float, Float>) = soltar(em, arrastar(em, em))

    private fun Rect.meio() = exactCenterX() to exactCenterY()
    private fun Pair<Float, Float>.mais(x: Float, y: Float) = first + x to second + y
    private fun alvoDoX() = tela.width() / 2f to tela.height() * 0.72f
    private val ponto get() = (48 * dp).roundToInt()

    @Test
    fun nasce_inteiro_na_faixa_livre_em_cada_estado_e_idioma() {
        assumeTrue("a faixa medida é a do AVD hilo", tela.width() == 1080 && tela.height() == 2400)
        val folga = (8 * dp).toInt()
        for (idioma in Textos.IDIOMAS.keys) for ((nome, c) in ESTADOS + FINS.map { it.first to null }) {
            naTela {
                Textos.usar(app, idioma)
                val fim = FINS.toMap()[nome]
                if (c != null) painel.mostrar(c) else if (nome == "stopped") painel.parou() else painel.estado("procurando")
                if (fim != null) painel.fim(fim)
            }
            assentar()
            val r = cartao()
            Log.i("HiLoTeste", "$idioma $nome: cartão de ${r.top + folga} a ${r.bottom - folga}")
            assertTrue("$idioma $nome: $r", r.top + folga >= 1943 && r.bottom - folga <= 2337)
            assertTrue("$idioma $nome fora do centro", abs(r.centerX() - 540) <= 1)
            // 411 dp de tela: o cartão tem 411 - 24
            assertEquals("$idioma $nome: largura", 387 * dp, (r.width() - 2 * folga).toFloat(), 3f)
        }
    }

    /* Cada mudança de área custa 500 ms de leitura: entre a espera das dicas e a resposta o cartão não muda. */
    @Test
    fun trocar_de_resposta_nao_muda_a_area() {
        for (idioma in Textos.IDIOMAS.keys) {
            naTela { Textos.usar(app, idioma); painel.estado("lendo_dicas") }
            assentar()
            val antes = mudancas
            val area = cartao()
            for ((nome, c) in ESTADOS.take(4)) {
                naTela { painel.mostrar(c!!) }
                assentar()
                assertEquals("$idioma $nome", area, cartao())
                naTela { painel.estado("lendo_dicas") }
                assentar()
            }
            assertEquals("$idioma: o serviço descartaria quadros", antes, mudancas)
        }
    }

    @Test
    fun com_as_animacoes_desligadas_os_pontos_param() {
        val antes = String(comando("settings get global animator_duration_scale")).trim()
        /* Só o topo do cartão, onde os pontos pulam; a imagem fica na memória e é da nossa tela. */
        fun pontos(): IntArray {
            val r = cartao()
            val img = instrumentacao.uiAutomation.takeScreenshot().copy(android.graphics.Bitmap.Config.ARGB_8888, false)
            val (w, h) = (60 * dp).toInt() to (60 * dp).toInt()
            return IntArray(w * h).also { img.getPixels(it, 0, w, r.left + (16 * dp).toInt(), r.top + (10 * dp).toInt(), w, h) }
        }
        fun parados(escala: Int): Boolean {
            comando("settings put global animator_duration_scale $escala")
            naTela { painel.mostrar(ESTADOS[0].second!!) }
            assentar()
            naTela { painel.estado("procurando") }          // a espera nasce já com o ajuste
            assentar()
            val fotos = List(4) { SystemClock.sleep(170); pontos() }
            return fotos.all { it.contentEquals(fotos[0]) }
        }
        try {
            assertTrue("os pontos se mexem com as animações desligadas", parados(0))
            assertFalse("controle: ligadas, os pontos se mexem", parados(1))
        } finally {
            comando(if (antes == "null") "settings delete global animator_duration_scale"
                else "settings put global animator_duration_scale $antes")
        }
    }

    @Test
    fun o_resumo_fica_nos_estados_entre_as_rodadas_e_sai_com_a_resposta() {
        val fim = FINS[0].second
        for (codigo in listOf("procurando", "sem_pergunta", "lendo_dicas", "revelando", "sem_numero")) {
            naTela { painel.fim(fim); painel.estado(codigo) }
            assertEquals(codigo, fim, naTela { painel.resumo })
        }
        for (codigo in listOf("carregando", "erro_leitura", "erro_carregar", "janela_pequena")) {
            naTela { painel.fim(fim); painel.estado(codigo) }
            assertNull(codigo, naTela { painel.resumo })
        }
        naTela { painel.fim(fim); painel.mostrar(ESTADOS[0].second!!) }
        assertNull(naTela { painel.resumo })
        naTela { painel.fim(fim); painel.parou() }
        assertNull(naTela { painel.resumo })
    }

    /* A cor na tela de verdade: a imagem fica na memória e é do nosso fundo. */
    private fun cor(x: Float, y: Float): Int {
        assertEquals(app.packageName, instrumentacao.uiAutomation.rootInActiveWindow?.packageName?.toString())
        return instrumentacao.uiAutomation.takeScreenshot().copy(android.graphics.Bitmap.Config.ARGB_8888, false)
            .getPixel(x.toInt(), y.toInt())
    }

    private fun conferirCor(nome: String, esperada: Long, x: Float, y: Float) {
        val veio = cor(x, y)
        assertTrue("$nome: veio ${Integer.toHexString(veio)}", listOf(16, 8, 0).all {
            abs((veio shr it and 255) - (esperada.toInt() shr it and 255)) <= 4
        })
    }

    @Test
    fun o_fim_encolhido_continua_encolhido_com_a_cor_do_cartao() {
        for ((fim, esperada) in listOf(FINS[0].second to 0xFF6B2BE0, FINS[1].second to 0xFF3B2A78)) {
            naTela { painel.fim(fim) }
            assentar()
            val aberto = cartao()
            conferirCor("cartão", esperada, aberto.left + 13 * dp, aberto.top + 40 * dp)
            tocar(aberto.meio())
            naTela { painel.estado("procurando"); painel.fim(fim) }
            assentar()
            val pequeno = cartao()
            assertEquals("o fim de run abriu o painel", ponto, pequeno.width())
            conferirCor("ponto", esperada, pequeno.exactCenterX(), pequeno.exactCenterY())
            tocar(pequeno.meio())
        }
    }

    @Test
    fun tocar_em_your_stats_nao_encolhe() {
        naTela { painel.fim(FINS[0].second) }
        assentar()
        val r = cartao()
        tocar(r.right - 60 * dp to r.bottom - 39 * dp)
        assertEquals(1, estatisticas)
        assertEquals(r, cartao())
        // o vão entre os números e o atalho é do painel, como o resto da folha
        tocar(r.left + 220 * dp to r.bottom - 39 * dp)
        assertEquals("o vão abriu as estatísticas", 1, estatisticas)
        assertEquals(ponto, cartao().width())
    }

    @Test
    fun toque_encolhe_ao_ponto_e_abre() {
        val aberto = cartao()
        val antes = mudancas
        tocar(aberto.meio())
        val pequeno = cartao()
        assertEquals(ponto, pequeno.width())
        assertEquals(ponto, pequeno.height())
        assertTrue("o serviço não soube", mudancas > antes)
        tocar(pequeno.meio())
        assertEquals(aberto, cartao())
        assertEquals(0, fechamentos)
    }

    @Test
    fun parado_o_painel_abre_e_o_botao_nao_encolhe() {
        tocar(cartao().meio())
        naTela { painel.parou() }
        assentar()
        val r = cartao()
        assertTrue("continuou encolhido", r.width() > ponto)
        // o botão fica à esquerda da folha branca
        tocar(r.left + 70 * dp to r.bottom - 37 * dp)
        assertEquals(1, recomecos)
        assertEquals(r, cartao())
    }

    @Test
    fun arraste_curto_move_e_menos_que_8_dp_e_toque() {
        val r = cartao()
        val meio = r.meio()
        soltar(meio.mais(0f, -5 * dp), arrastar(meio, meio.mais(0f, -5 * dp)))
        assertEquals("5 dp é toque", ponto, cartao().width())
        tocar(cartao().meio())
        val passo = -60 * dp
        val t = arrastar(meio, meio.mais(0f, passo))
        assertTrue(painel.arrastando)
        val durante = naTela { painel.retangulos() }
        assertEquals("cartão e X", 2, durante.size)
        val x = durante[1].meio()
        assertTrue("X em $x", abs(x.first - alvoDoX().first) <= 1 && abs(x.second - alvoDoX().second) <= 1)
        soltar(meio.mais(0f, passo), t)
        assertFalse(painel.arrastando)
        assertNull(naTela { painel.alvo })
        assertEquals(1, naTela { painel.retangulos() }.size)
        assertTrue("moveu ${cartao().top - r.top}", abs(cartao().top - r.top - passo) <= 2)
        assertEquals(0, fechamentos)
    }

    @Test
    fun arraste_ate_as_bordas_fica_na_tela_e_o_ponto_guarda_o_lugar() {
        tocar(cartao().meio())
        for (borda in listOf(0f to 0f, tela.width() - 1f to 0f, 0f to tela.height() - 1f, tela.width() - 1f to tela.height() - 1f)) {
            val de = cartao().meio()
            soltar(borda, arrastar(de, borda))
            val r = cartao()
            assertTrue("fora da tela em $borda: $r", tela.contains(r))
            // por baixo das barras do sistema o toque não chegaria
            val barras = fundo.windowManager.maximumWindowMetrics.windowInsets
                .getInsetsIgnoringVisibility(android.view.WindowInsets.Type.systemBars())
            assertTrue("sob uma barra em $borda: $r", r.top >= barras.top && r.bottom <= tela.height() - barras.bottom)
            assertTrue("longe da borda $borda: $r", r.left == 0 || r.right == tela.width())
        }
        val escolhido = cartao()
        tocar(escolhido.meio())                       // abre: o cartão se ajusta à tela
        val aberto = cartao()
        assertTrue("$aberto", aberto.width() > ponto && tela.contains(aberto))
        tocar(aberto.meio())
        assertEquals("o ponto saiu do lugar escolhido", escolhido, cartao())
    }

    @Test
    fun soltar_no_x_fecha_e_cancelar_nao() {
        val de = cartao().meio()
        val x = alvoDoX()
        var t = arrastar(de, x)
        soltar(x, t, MotionEvent.ACTION_CANCEL)
        assertEquals(0, fechamentos)
        assertNull(naTela { painel.alvo })
        assertFalse(painel.arrastando)
        val agora = cartao().meio()
        t = arrastar(agora, x.mais(40 * dp, 0f))
        assertNotNull(naTela { painel.alvo })
        soltar(x.mais(40 * dp, 0f), t)
        assertEquals("a 40 dp do centro já solta no X", 1, fechamentos)
        val fora = cartao().meio()
        soltar(x.mais(70 * dp, 0f), arrastar(fora, x.mais(70 * dp, 0f)))
        assertEquals("a 70 dp não", 1, fechamentos)
    }

    @Test
    fun um_segundo_dedo_nao_conta() {
        val r = cartao()
        val um = r.meio()
        val dois = um.mais(80 * dp, 0f)
        val baixou = MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        val subiu = MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        val t = SystemClock.uptimeMillis()
        evento(MotionEvent.ACTION_DOWN, um, inicio = t)
        evento(baixou, um, dois, inicio = t)
        evento(MotionEvent.ACTION_MOVE, um, dois.mais(0f, -200 * dp), inicio = t)
        evento(subiu, um, dois.mais(0f, -200 * dp), inicio = t)
        assentar()
        assertFalse(painel.arrastando)
        assertEquals(r, cartao())
        soltar(um, t)
        assertEquals("só o primeiro dedo toca: uma vez", ponto, cartao().width())
    }

    @Test
    fun fechar_no_meio_do_arraste_tira_o_x() {
        val de = cartao().meio()
        val t = arrastar(de, de.mais(0f, -100 * dp))
        val x = naTela { painel.alvo }!!
        naTela { painel.fechar() }
        assentar()
        assertFalse(naTela { x.isAttachedToWindow })
        assertFalse(painel.arrastando)
        assertEquals(emptyList<Rect>(), naTela { painel.retangulos() })
        soltar(de, t)
        assertEquals(0, fechamentos)
    }

    /**
     * Só com `-e capturas true`: uma imagem da tela (nosso fundo) por estado, em en e ru, em /data/local/tmp/hilo-t005.
     * O `screencap` só roda com a nossa atividade em primeiro plano.
     */
    @Test
    fun capturas_de_cada_estado() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("capturas") == "true")
        comando("mkdir -p /data/local/tmp/hilo-t005")
        fun capturar(nome: String) {
            assentar()
            assertEquals(app.packageName, instrumentacao.uiAutomation.rootInActiveWindow?.packageName?.toString())
            assertTrue(naTela { fundo.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) })
            comando("screencap -p /data/local/tmp/hilo-t005/$nome.png")
        }
        for (idioma in listOf("en", "ru")) {
            for ((nome, c) in ESTADOS) {
                naTela {
                    Textos.usar(app, idioma)
                    if (c != null) painel.mostrar(c) else if (nome == "stopped") painel.parou() else painel.estado("procurando")
                }
                capturar("painel-$nome-$idioma")
            }
            naTela { painel.mostrar(ESTADOS[0].second!!) }
            assentar()
            tocar(cartao().meio())
            capturar("painel-shrunk-$idioma")
            tocar(cartao().meio())
            val de = cartao().meio()
            val ate = de.mais(0f, -280 * dp)
            var t = arrastar(de, ate)
            capturar("painel-dragging-$idioma")
            soltar(ate, t)
            val x = alvoDoX()
            t = arrastar(cartao().meio(), x)
            capturar("painel-sobre-x-$idioma")
            soltar(x, t, MotionEvent.ACTION_CANCEL)
            soltar(de, arrastar(cartao().meio(), de))
        }
        // o fim de run, bom e comum
        for (idioma in listOf("en", "ru")) for ((nome, fim) in FINS.take(2)) {
            naTela { Textos.usar(app, idioma); painel.fim(fim) }
            capturar("painel-$nome-$idioma")
        }
        // os discos: não reconhecida, ignorada, logo escuro, posição
        naTela {
            Textos.usar(app, "en")
            painel.mostrar(conselho("PULAR", "ACIMA", dicas = CINCO_DICAS, ignoradas = listOf("nacao")))
        }
        capturar("painel-discos-en")
    }
}
