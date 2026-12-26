package io.github.nuccig.hilohelper

import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.Settings
import android.view.InputDevice
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.nuccig.hilohelper.Textos.t
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs

/** O guia, o painel de exemplo e a primeira vez. Sem a permissão de sobrepor, menos onde a leitura liga. */
@RunWith(AndroidJUnit4::class)
class GuiaTest {
    private val instrumentacao = InstrumentationRegistry.getInstrumentation()
    private val app = Ouro.app
    private val preferencias = app.getSharedPreferences("preferencias", Context.MODE_PRIVATE)
    private var idiomaAntes: String? = null
    private val pastaDasRuns = File(app.cacheDir, "runs-guia")
    private var guia: ActivityScenario<Guia>? = null

    private fun comando(c: String) =
        ParcelFileDescriptor.AutoCloseInputStream(instrumentacao.uiAutomation.executeShellCommand(c)).use { it.readBytes() }

    private fun esperar(oQue: String, ms: Long = 90_000, ja: () -> Boolean) {
        val fim = SystemClock.elapsedRealtime() + ms
        while (!ja()) {
            assertTrue("esperei $oQue", SystemClock.elapsedRealtime() < fim)
            SystemClock.sleep(50)
        }
    }

    @Before
    fun preparar() {
        comando("input keyevent KEYCODE_WAKEUP")
        comando("wm dismiss-keyguard")
        comando("appops set ${app.packageName} SYSTEM_ALERT_WINDOW deny")
        idiomaAntes = preferencias.getString("idioma", null)
        preferencias.edit().putString("idioma", "en").commit()
        instrumentacao.runOnMainSync { Textos.iniciar(app) }
        pastaDasRuns.deleteRecursively()
        CapturaService.pastaDasRuns = pastaDasRuns          // o histórico de verdade fica como está
    }

    @After
    fun desfazer() {
        guia?.close()
        app.stopService(Intent(app, CapturaService::class.java))
        esperar("o serviço sair") { CapturaService.ativo == null }
        CapturaService.pastaDasRuns = null
        pastaDasRuns.deleteRecursively()
        preferencias.edit().apply { idiomaAntes?.let { putString("idioma", it) } ?: remove("idioma") }.commit()
        comando("appops set ${app.packageName} PROJECT_MEDIA default")
        comando("appops set ${app.packageName} SYSTEM_ALERT_WINDOW allow")
    }

    private fun abrirGuia(pronto: Boolean = true) {
        guia = ActivityScenario.launchActivityForResult(Intent(app, Guia::class.java).putExtra(Guia.PRONTO, pronto))
        ver("android.guia.comecar.titulo")
    }

    private fun <T> noGuia(f: (Guia) -> T): T {
        var r: T? = null
        guia!!.onActivity { r = f(it) }
        @Suppress("UNCHECKED_CAST")
        return r as T
    }

    private fun no(achar: (AccessibilityNodeInfo) -> Boolean,
                   de: AccessibilityNodeInfo? = instrumentacao.uiAutomation.rootInActiveWindow): AccessibilityNodeInfo? {
        if (de == null) return null
        if (achar(de)) return de
        return (0 until de.childCount).firstNotNullOfOrNull { i -> de.getChild(i)?.let { no(achar, it) } }
    }

    private fun comTexto(texto: String) = no({ it.text?.toString() == texto })

    private fun ver(chave: String) = esperar("\"${t(chave)}\" na tela") { comTexto(t(chave)) != null }

    private fun botao(achar: () -> AccessibilityNodeInfo?): AccessibilityNodeInfo {
        var alvo: AccessibilityNodeInfo? = null
        esperar("o botão") { achar().also { alvo = it } != null }
        while (alvo?.isClickable == false) alvo = alvo?.parent
        return alvo!!
    }

    /* Logo depois de trocar de passo a árvore ainda pode dar o botão antigo, que já não aceita toque: procura de novo. */
    private fun tocar(chave: String) =
        esperar("tocar em \"${t(chave)}\"") { botao { comTexto(t(chave)) }.performAction(AccessibilityNodeInfo.ACTION_CLICK) }

    private fun passo(n: Int) {
        esperar("o passo $n") { noGuia { it.passo } == n }
        instrumentacao.waitForIdleSync()
    }

    private fun exemplo() = noGuia { it.exemplo }

    /** O retângulo do exemplo, quando a janela já está onde o painel acha que está. */
    private fun cartao(): Rect {
        var area: Rect? = null
        esperar("o painel de exemplo na tela") {
            noGuia { g ->
                val p = g.exemplo ?: return@noGuia false
                val r = p.retangulos().firstOrNull() ?: return@noGuia false
                val (x, y) = IntArray(2).also { p.view.getLocationOnScreen(it) }
                area = r
                abs(r.left - x) <= 1 && abs(r.top - y) <= 1 && r.width() == p.view.width && r.height() == p.view.height
            }
        }
        SystemClock.sleep(400)
        return area!!
    }

    private fun evento(acao: Int, x: Float, y: Float, inicio: Long) {
        val e = MotionEvent.obtain(inicio, SystemClock.uptimeMillis(), acao, x, y, 0)
        e.source = InputDevice.SOURCE_TOUCHSCREEN
        assertTrue(instrumentacao.uiAutomation.injectInputEvent(e, true))
        e.recycle()
        SystemClock.sleep(20)
    }

    private fun arrastar(de: Rect, x: Float, y: Float) {
        val t = SystemClock.uptimeMillis()
        evento(MotionEvent.ACTION_DOWN, de.exactCenterX(), de.exactCenterY(), t)
        for (i in 1..10) evento(MotionEvent.ACTION_MOVE,
            de.exactCenterX() + (x - de.exactCenterX()) * i / 10, de.exactCenterY() + (y - de.exactCenterY()) * i / 10, t)
        evento(MotionEvent.ACTION_UP, x, y, t)
        SystemClock.sleep(400)
    }

    private fun irAoPasso3() {
        tocar("tutorial.avancar")
        passo(2)
        tocar("tutorial.avancar")
        passo(3)
    }

    @Test
    fun abreAoIniciar_nos_casos_do_pc() {
        val casos = listOf(false to null, false to null, true to null, true to "1.1.2", true to BuildConfig.VERSAO)
        assertEquals(listOf("tutorial", "tutorial", "novidades", "novidades", ""),
            casos.map { (visto, versao) -> abreAoIniciar(visto, versao, BuildConfig.VERSAO, temNovidades = true) })
        assertEquals("", abreAoIniciar(true, null, BuildConfig.VERSAO, temNovidades = false))
    }

    @Test
    fun ir_e_voltar_pelos_passos() {
        abrirGuia()
        assertNull("See the demo só no passo 2", comTexto(t("tutorial.ver_demo")))
        tocar("tutorial.avancar")
        passo(2)
        ver("tutorial.jogar.titulo")
        ver("tutorial.ver_demo")
        guia!!.recreate()
        passo(2)
        ver("tutorial.jogar.titulo")
        tocar("tutorial.avancar")
        passo(3)
        ver("android.guia.mover.titulo")
        tocar("tutorial.voltar")
        passo(2)
        ver("tutorial.jogar.titulo")
        assertTrue(instrumentacao.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK))
        passo(1)
        ver("android.guia.comecar.titulo")
        assertTrue(instrumentacao.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK))
        esperar("o guia fechar") { guia!!.state == Lifecycle.State.DESTROYED }
        assertEquals(Activity.RESULT_CANCELED, guia!!.result.resultCode)
    }

    @Test
    fun voltar_no_passo_1_sai_e_sem_estar_pronto_nao_ha_demo() {
        abrirGuia(pronto = false)
        tocar("tutorial.avancar")
        passo(2)
        ver("tutorial.jogar.titulo")
        assertNull(comTexto(t("tutorial.ver_demo")))
        tocar("tutorial.voltar")
        passo(1)
        ver("android.guia.comecar.titulo")
        tocar("tutorial.voltar")                            // o do pé: no passo 1 sai
        esperar("o guia fechar") { guia!!.state == Lifecycle.State.DESTROYED }
        assertEquals(Activity.RESULT_CANCELED, guia!!.result.resultCode)
    }

    @Test
    fun start_playing_devolve_ok_e_tira_o_exemplo() {
        abrirGuia()
        irAoPasso3()
        val painel = exemplo()!!
        tocar("tutorial.concluir")
        esperar("o guia fechar") { guia!!.state == Lifecycle.State.DESTROYED }
        assertEquals(Activity.RESULT_OK, guia!!.result.resultCode)
        assertFalse(painel.view.isAttachedToWindow)
    }

    @Test
    fun o_exemplo_so_no_passo_3_e_some_ao_sair() {
        assertFalse("o teste precisa estar sem a permissão", Settings.canDrawOverlays(app))
        abrirGuia()
        assertNull(exemplo())
        tocar("tutorial.avancar")
        passo(2)
        assertNull(exemplo())
        tocar("tutorial.avancar")
        passo(3)
        ver("android.guia.treinar")
        val area = cartao()
        // o pé fica inteiro acima do painel
        for (chave in listOf("tutorial.voltar", "tutorial.concluir")) {
            val r = Rect().also { botao { comTexto(t(chave)) }.getBoundsInScreen(it) }
            assertTrue("$chave $r embaixo do painel $area", r.bottom <= area.top)
        }

        var antes = exemplo()!!
        tocar("tutorial.voltar")                            // com a tela viva: o Android não recolhe por nós
        passo(2)
        assertNull(exemplo())
        instrumentacao.waitForIdleSync()
        assertFalse("ficou no passo 2", antes.view.isAttachedToWindow)

        tocar("tutorial.avancar")
        passo(3)
        cartao()
        antes = exemplo()!!
        guia!!.moveToState(Lifecycle.State.CREATED)        // a tela sai da frente
        assertNull(exemplo())
        instrumentacao.waitForIdleSync()
        assertFalse("ficou com a tela fora", antes.view.isAttachedToWindow)
        guia!!.moveToState(Lifecycle.State.RESUMED)
        cartao()
    }

    @Test
    fun o_exemplo_encolhe_se_move_e_some_no_X() {
        assertFalse("o teste precisa estar sem a permissão", Settings.canDrawOverlays(app))
        abrirGuia()
        irAoPasso3()
        val aberto = cartao()
        arrastar(Rect(aberto.centerX(), aberto.centerY(), aberto.centerX(), aberto.centerY()),
            aberto.exactCenterX(), aberto.exactCenterY())    // toque: encolhe
        esperar("encolher") { cartao().width() < aberto.width() / 2 }

        val ponto = cartao()
        val tela = noGuia { it.windowManager.maximumWindowMetrics.bounds }
        arrastar(ponto, tela.width() * 0.25f, tela.height() * 0.4f)
        esperar("mover") { abs(cartao().centerX() - tela.width() * 0.25f) < 3 && abs(cartao().centerY() - tela.height() * 0.4f) < 3 }

        val antes = exemplo()!!
        arrastar(cartao(), tela.width() / 2f, tela.height() * 0.72f)        // o X
        esperar("o X fechar o exemplo") { exemplo() == null }
        instrumentacao.waitForIdleSync()
        assertFalse(antes.view.isAttachedToWindow)
        assertFalse(antes.alvo != null)
        esperar("a frase de treinar sair") { comTexto(t("android.guia.treinar")) == null }
        passo(3)

        tocar("tutorial.voltar")
        passo(2)
        tocar("tutorial.avancar")
        passo(3)
        assertNotNull("outra visita ao passo 3 traz o exemplo", cartao())
    }

    @Test
    fun com_a_leitura_ligada_nao_ha_segundo_painel() {
        comando("pm grant ${app.packageName} android.permission.POST_NOTIFICATIONS")
        comando("appops set ${app.packageName} SYSTEM_ALERT_WINDOW allow")
        comando("appops set ${app.packageName} PROJECT_MEDIA allow")
        val dados = File(app.filesDir, "dados")
        if (!Cartas.prontas(dados)) Ouro.cartas.copyRecursively(dados, overwrite = true)
        abrirGuia()
        noGuia { it.startActivity(Intent(it, PedirCaptura::class.java)) }
        esperar("o painel da leitura") { CapturaService.ativo?.painel != null }
        irAoPasso3()
        ver("android.guia.treinar")                          // treina no de verdade
        SystemClock.sleep(1_000)
        assertNull("um segundo painel", exemplo())
    }

    /** `MainActivity`: chega ao menu, abre o guia uma vez, e fechar grava que ele foi visto. */
    @Test
    fun a_primeira_vez_abre_o_guia_uma_vez() {
        comando("pm grant ${app.packageName} android.permission.POST_NOTIFICATIONS")
        comando("appops set ${app.packageName} SYSTEM_ALERT_WINDOW allow")
        val dados = File(app.filesDir, "dados")
        if (!Cartas.prontas(dados)) Ouro.cartas.copyRecursively(dados, overwrite = true)
        val vistoAntes = preferencias.getBoolean(GUIA_VISTO, false)
        preferencias.edit().remove(GUIA_VISTO).commit()
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                ver("android.guia.comecar.titulo")
                assertTrue(instrumentacao.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK))
                ver("menu.tutorial")
                ver("menu.demo")
                assertTrue(preferencias.getBoolean(GUIA_VISTO, false))
            }
            ActivityScenario.launch(MainActivity::class.java).use {
                ver("menu.demo")
                SystemClock.sleep(1_000)
                assertNull("abriu de novo", comTexto(t("android.guia.comecar.titulo")))
                tocar("menu.tutorial")                       // pelo menu continua abrindo
                ver("android.guia.comecar.titulo")
                assertTrue(instrumentacao.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK))
                ver("menu.demo")
            }
        } finally {
            preferencias.edit().putBoolean(GUIA_VISTO, vistoAntes).commit()
        }
    }
}
