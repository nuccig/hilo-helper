package io.github.nuccig.hilohelper

import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.app.Instrumentation
import android.content.Context
import android.content.Intent
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.nuccig.hilohelper.Textos.t
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

private const val COM_FRASES = "1.4.0"
private const val SEM_FRASES = "9.9.9"

/** As frases e a tela. Quem abre sozinha está em `NovidadesAbremTest`. */
@RunWith(AndroidJUnit4::class)
class NovidadesTest {
    @get:Rule
    val regra = createComposeRule()

    private val anterior = Ouro.app.also { Textos.iniciar(it) }.let { Textos.idioma }

    @After
    fun voltar() = Textos.usar(Ouro.app, anterior)

    @Test
    fun a_1_4_0_tem_quatro_frases_em_cada_idioma_na_ordem_do_arquivo() {
        for (idioma in Textos.IDIOMAS.keys) {
            Textos.usar(Ouro.app, idioma)
            val bruto = Ouro.app.assets.open("site/$idioma.json").use { it.readBytes().decodeToString() }
            val chaves = listOf("dicas", "android", "painel", "numeros").map { "novidades.140.$it" }
            val lugares = chaves.map { bruto.indexOf("\"$it\"") }
            assertTrue("$idioma: $lugares", lugares.all { it > 0 } && lugares == lugares.sorted())
            val frases = Textos.novidades(COM_FRASES)
            assertEquals(idioma, chaves.map(JSONObject(bruto)::getString), frases)
            assertTrue("$idioma: a primeira é a do PC", frases.first().startsWith("Windows"))
            assertTrue("$idioma: cada uma das outras começa com o sistema", frases.drop(1).all { it.startsWith("Android") })
            assertEquals(emptyList<String>(), Textos.novidades(SEM_FRASES))
        }
    }

    @Test
    fun a_tela_mostra_as_frases_sem_corte() {
        var largura by mutableStateOf(412)
        regra.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(largura.dp, 800.dp))) {
                TelaNovidades(COM_FRASES, {}, {})
            }
        }
        val defeitos = mutableListOf<String>()
        for (idioma in Textos.IDIOMAS.keys) for (dp in listOf(412, 360)) {
            regra.runOnIdle { Textos.usar(Ouro.app, idioma); largura = dp }
            defeitos += regra.cortados().map { "$idioma $dp: $it" }
            for (texto in Textos.novidades(COM_FRASES) + t("novidades.titulo", "versao" to COM_FRASES)) {
                regra.onNodeWithText(texto).assertExists()
            }
            for (chave in listOf("novidades.todas", "estat.fechar")) {
                regra.onNodeWithText(t(chave)).assertExists()
            }
            val toques = regra.onAllNodes(hasClickAction())
            for (i in toques.fetchSemanticsNodes().indices) toques[i].assertHeightIsAtLeast(48.dp)
        }
        assertEquals(emptyList<String>(), defeitos)
    }

    @Test
    fun versao_sem_frase_tira_o_item_do_menu() {
        var versao by mutableStateOf(COM_FRASES)
        regra.setContent { TelaMenu({}, {}, {}, {}, {}, {}, {}, {}, {}, versao = versao) }
        regra.onNodeWithText(t("menu.novidades")).assertExists()
        regra.runOnIdle { versao = SEM_FRASES }
        regra.onNodeWithText(t("menu.novidades")).assertDoesNotExist()
    }
}

/** `MainActivity` de verdade: o que abre sozinho quando o app chega ao menu. Precisa de frases na versão atual. */
@RunWith(AndroidJUnit4::class)
class NovidadesAbremTest {
    private val instrumentacao = InstrumentationRegistry.getInstrumentation()
    private val app = Ouro.app
    private val preferencias = app.getSharedPreferences("preferencias", Context.MODE_PRIVATE)
    private var idiomaAntes: String? = null
    private val pastaDasRuns = File(app.cacheDir, "runs-novidades")

    private fun comando(c: String) =
        ParcelFileDescriptor.AutoCloseInputStream(instrumentacao.uiAutomation.executeShellCommand(c)).use { it.readBytes() }

    @Before
    fun preparar() {
        comando("input keyevent KEYCODE_WAKEUP")
        comando("wm dismiss-keyguard")
        comando("pm grant ${app.packageName} android.permission.POST_NOTIFICATIONS")
        comando("appops set ${app.packageName} SYSTEM_ALERT_WINDOW allow")
        idiomaAntes = preferencias.getString("idioma", null)
        preferencias.edit().putString("idioma", "en").commit()
        instrumentacao.runOnMainSync { Textos.iniciar(app) }
        assertTrue("a versão ${BuildConfig.VERSAO} não tem frase", Textos.novidades().isNotEmpty())
        val dados = File(app.filesDir, "dados")
        if (!Cartas.prontas(dados)) Ouro.cartas.copyRecursively(dados, overwrite = true)
        CapturaService.pastaDasRuns = pastaDasRuns
    }

    @After
    fun desfazer() {
        app.stopService(Intent(app, CapturaService::class.java))
        esperar("o serviço sair") { CapturaService.ativo == null }
        CapturaService.pastaDasRuns = null
        pastaDasRuns.deleteRecursively()
        preferencias.edit().apply { idiomaAntes?.let { putString("idioma", it) } ?: remove("idioma") }.commit()
        Ouro.guiaVisto()
        comando("appops set ${app.packageName} PROJECT_MEDIA default")
        comando("appops set ${app.packageName} SYSTEM_ALERT_WINDOW allow")
    }

    private fun esperar(oQue: String, ms: Long = 90_000, ja: () -> Boolean) {
        val fim = SystemClock.elapsedRealtime() + ms
        while (!ja()) {
            assertTrue("esperei $oQue", SystemClock.elapsedRealtime() < fim)
            SystemClock.sleep(50)
        }
    }

    private fun no(texto: String, de: AccessibilityNodeInfo? = instrumentacao.uiAutomation.rootInActiveWindow): AccessibilityNodeInfo? {
        if (de == null) return null
        if (de.text?.toString() == texto) return de
        return (0 until de.childCount).firstNotNullOfOrNull { i -> de.getChild(i)?.let { no(texto, it) } }
    }

    private fun ver(chave: String) = esperar("\"${t(chave)}\" na tela") { no(t(chave)) != null }

    private fun tocar(chave: String) = esperar("tocar em \"${t(chave)}\"") {
        var alvo = no(t(chave))
        while (alvo?.isClickable == false) alvo = alvo.parent
        alvo?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
    }

    private fun voltar() = assertTrue(instrumentacao.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK))

    private fun preferir(guiaVisto: Boolean?, versaoVista: String?) = preferencias.edit().apply {
        guiaVisto?.let { putBoolean(GUIA_VISTO, it) } ?: remove(GUIA_VISTO)
        versaoVista?.let { putString("versao_vista", it) } ?: remove("versao_vista")
    }.commit()

    private fun versaoVista() = preferencias.getString("versao_vista", null)

    private fun abrirDeNovoSoNoMenu(chaveQueNaoVolta: String) = ActivityScenario.launch(MainActivity::class.java).use {
        ver("menu.demo")
        SystemClock.sleep(1_500)
        assertNull("abriu de novo", no(t(chaveQueNaoVolta)))
    }

    /** O endereço que o toque mandaria ao navegador, que não chega a abrir. */
    private fun oQueAbre(tocar: () -> Unit): String? {
        var pedido: String? = null
        val monitor = object : Instrumentation.ActivityMonitor() {
            override fun onStartActivity(intent: Intent) =
                if (intent.action != Intent.ACTION_VIEW) null
                else Instrumentation.ActivityResult(Activity.RESULT_OK, null).also { pedido = intent.dataString }
        }
        instrumentacao.addMonitor(monitor)
        try {
            tocar()
            esperar("o pedido ao navegador") { pedido != null }
        } finally {
            instrumentacao.removeMonitor(monitor)
        }
        return pedido
    }

    @Test
    fun depois_de_atualizar_as_novidades_abrem_uma_vez() {
        preferir(guiaVisto = true, versaoVista = "0.0.0")
        ActivityScenario.launch(MainActivity::class.java).use {
            ver("novidades.todas")
            assertEquals(BuildConfig.VERSAO, versaoVista())
            voltar()
            ver("menu.demo")
            tocar("menu.novidades")                             // pelo menu continua abrindo
            ver("novidades.todas")
            assertEquals("${BuildConfig.SITE_URL}?lang=en#novidades", oQueAbre { tocar("novidades.todas") })
            tocar("estat.fechar")
            ver("menu.demo")
        }
        abrirDeNovoSoNoMenu("novidades.todas")
    }

    @Test
    fun instalacao_nova_ve_o_guia_e_nao_as_novidades() {
        preferir(guiaVisto = null, versaoVista = null)
        ActivityScenario.launch(MainActivity::class.java).use {
            ver("android.guia.comecar.titulo")
            voltar()
            ver("menu.demo")
            assertEquals(BuildConfig.VERSAO, versaoVista())
        }
        abrirDeNovoSoNoMenu("novidades.todas")
    }

    /** "See how" na primeira tela e "Start playing": chega ao menu sem passar pelo "Continue". */
    private fun doVerComoAoStartPlaying() {
        tocar("android.ver_como")
        ver("android.guia.comecar.titulo")
        comando("appops set ${app.packageName} SYSTEM_ALERT_WINDOW allow")
        comando("appops set ${app.packageName} PROJECT_MEDIA allow")
        tocar("tutorial.avancar")
        ver("tutorial.jogar.titulo")
        tocar("tutorial.avancar")
        ver("android.guia.mover.titulo")
        tocar("tutorial.concluir")
        esperar("a captura começar") { CapturaService.lendo }
    }

    @Test
    fun start_playing_na_instalacao_nova_nao_mostra_as_novidades() {
        preferir(guiaVisto = null, versaoVista = null)
        comando("appops set ${app.packageName} SYSTEM_ALERT_WINDOW deny")
        ActivityScenario.launch(MainActivity::class.java).use {
            doVerComoAoStartPlaying()
            SystemClock.sleep(1_500)
            assertNull(no(t("novidades.todas")))
            assertEquals(BuildConfig.VERSAO, versaoVista())
        }
    }

    @Test
    fun start_playing_depois_de_atualizar_pede_a_captura_e_mostra_as_novidades() {
        preferir(guiaVisto = null, versaoVista = "0.0.0")
        comando("appops set ${app.packageName} SYSTEM_ALERT_WINDOW deny")
        ActivityScenario.launch(MainActivity::class.java).use {
            doVerComoAoStartPlaying()
            ver("novidades.todas")
            assertEquals(BuildConfig.VERSAO, versaoVista())
            voltar()
            ver("menu.demo")
        }
    }
}
