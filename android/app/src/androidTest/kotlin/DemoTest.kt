package io.github.nuccig.hilohelper

import android.app.Activity
import android.app.UiAutomation
import android.content.Context
import android.content.Intent
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.nuccig.hilohelper.Textos.t
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * O caminho inteiro, sem o jogo: menu, demonstração, captura de verdade, leitura e a resposta do painel.
 * Sem rede: as cartas são as que `android/preparar.py` pôs no APK de teste.
 */
@RunWith(AndroidJUnit4::class)
class DemoTest {
    private val instrumentacao = InstrumentationRegistry.getInstrumentation()
    private val app = Ouro.app
    private val preferencias = app.getSharedPreferences("preferencias", Context.MODE_PRIVATE)
    private var idiomaAntes: String? = null
    private var menu: Activity? = null
    private val pastaDasRuns = File(app.cacheDir, "runs-demo")

    private fun comando(c: String) =
        ParcelFileDescriptor.AutoCloseInputStream(instrumentacao.uiAutomation.executeShellCommand(c)).use { it.readBytes() }
            .decodeToString().trim()

    /* Prazo folgado: o emulador do CI é lento. */
    private fun esperar(oQue: String, ms: Long = 180_000, ja: () -> Boolean) {
        val fim = SystemClock.elapsedRealtime() + ms
        while (!ja()) {
            assertTrue("esperei $oQue", SystemClock.elapsedRealtime() < fim)
            SystemClock.sleep(20)
        }
    }

    @Before
    fun preparar() {
        comando("input keyevent KEYCODE_WAKEUP")
        comando("wm dismiss-keyguard")
        comando("pm grant ${app.packageName} android.permission.POST_NOTIFICATIONS")
        comando("appops set ${app.packageName} SYSTEM_ALERT_WINDOW allow")
        comando("appops set ${app.packageName} PROJECT_MEDIA allow")
        val dados = File(app.filesDir, "dados")
        if (!Cartas.prontas(dados)) Ouro.cartas.copyRecursively(dados, overwrite = true)
        idiomaAntes = preferencias.getString("idioma", null)
        pastaDasRuns.deleteRecursively()
        CapturaService.pastaDasRuns = pastaDasRuns          // o histórico de verdade fica como está
    }

    @After
    fun desfazer() {
        app.stopService(Intent(app, CapturaService::class.java))
        esperar("o serviço sair") { CapturaService.ativo == null }
        CapturaService.pastaDasRuns = null
        pastaDasRuns.deleteRecursively()
        instrumentacao.runOnMainSync { menu?.finish() }
        preferencias.edit().apply { idiomaAntes?.let { putString("idioma", it) } ?: remove("idioma") }.commit()
        comando("appops set ${app.packageName} PROJECT_MEDIA default")
    }

    private fun abrirMenu(idioma: String) {
        preferencias.edit().putString("idioma", idioma).commit()
        Ouro.guiaVisto()
        menu = instrumentacao.startActivitySync(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** O nó da janela em foco com exatamente este texto. A árvore é percorrida: o Compose não responde à busca por texto. */
    private fun no(texto: String, de: AccessibilityNodeInfo? = instrumentacao.uiAutomation.rootInActiveWindow): AccessibilityNodeInfo? {
        if (de == null || de.text?.toString() == texto) return de
        return (0 until de.childCount).firstNotNullOfOrNull { i -> de.getChild(i)?.let { no(texto, it) } }
    }

    private fun tocar(texto: String) {
        var alvo: AccessibilityNodeInfo? = null
        esperar("\"$texto\" na tela") { no(texto).also { alvo = it } != null }
        while (alvo?.isClickable == false) alvo = alvo?.parent
        assertTrue("\"$texto\" não aceita toque", alvo!!.performAction(AccessibilityNodeInfo.ACTION_CLICK))
    }

    private fun resposta() = CapturaService.ativo?.mostrado

    private fun esperarResposta(veredito: String) {
        esperar("a resposta $veredito (estado ${CapturaService.ativo?.codigo})") { resposta() != null }
        assertEquals(veredito, resposta()!!.veredito)
        esperar("o texto da rodada $veredito") { no(t("demo.$veredito.titulo")) != null }
    }

    /** Toca no botão e exige que a resposta antiga saia do painel antes da nova. */
    private fun irPara(botao: String, veredito: String) {
        val antiga = resposta()
        tocar(t(botao))
        var depois: Conselho? = null
        esperar("a resposta antiga sair") { resposta().also { depois = it } !== antiga }
        assertNull("a resposta nova entrou sem a antiga sair", depois)
        esperarResposta(veredito)
    }

    private fun abrirDemo() {
        tocar(t("menu.demo"))
        esperarResposta("ACIMA")
    }

    private fun esperarMenu() {
        esperar("o menu") { no(t("menu.demo")) != null }
    }

    @Test
    fun rodadasComoNoPc() {
        val pc = Ouro.grupo("rodadas").filter { it.getString("nome").matches(Regex("rodada-\\d")) }
        val nossas = rodadas(Motor(File(Ouro.cartas, "cartas.json")))
        assertEquals(pc.size, nossas.size)
        for ((r, caso) in nossas.zip(pc)) {
            val conselho = caso.getJSONObject("conselho")
            assertEquals(conselho.getString("veredito"), r.veredito)
            assertEquals(r.nome, conselho.getJSONObject("previsao").getInt("atual"), r.stats.getValue(r.stat))
        }
    }

    @Test
    fun asTresRodadasDaoHigherLowerESkip() {
        abrirMenu("en")
        abrirDemo()
        // tela parada com a resposta completa: nada de converter o mesmo quadro a cada 80 ms
        SystemClock.sleep(2_000)
        val antes = CapturaService.ativo!!.convertidos
        SystemClock.sleep(2_000)
        val convertidos = CapturaService.ativo!!.convertidos - antes
        assertTrue("$convertidos quadros convertidos em 2 s de tela parada", convertidos < 10)

        irPara("tutorial.avancar", "ABAIXO")
        irPara("tutorial.avancar", "PULAR")
        irPara("tutorial.voltar", "ABAIXO")
        irPara("tutorial.avancar", "PULAR")
        tocar(t("demo.concluir"))
        esperar("a captura que a demonstração ligou encerrar") { CapturaService.ativo == null }
        esperarMenu()
    }

    /** O russo tem os textos mais longos: o cartão de explicação não pode atrapalhar a leitura. */
    @Test
    fun comOTextoEmRussoALeituraContinua() {
        abrirMenu("ru")
        abrirDemo()
        irPara("tutorial.avancar", "ABAIXO")
        tocar(t("demo.fechar"))
        esperar("a captura encerrar") { CapturaService.ativo == null }
    }

    @Test
    fun fecharMantemALeituraQueJaEstavaLigada() {
        abrirMenu("en")
        tocar(t("android.comecar"))
        esperar("a leitura ligar") { CapturaService.lendo }
        val servico = CapturaService.ativo
        abrirDemo()
        tocar(t("demo.fechar"))
        esperarMenu()
        SystemClock.sleep(1_000)
        assertTrue("fechar a demonstração derrubou a leitura", CapturaService.lendo)
        assertTrue(CapturaService.ativo === servico)
    }

    /* A mesa da demonstração não tem STREAK nem RESULTS: só o histórico não provaria nada. Daí a conta das leituras
     * entregues à run e uma rodada inteira, pronta, entregue com a demonstração na tela. */
    @Test
    fun aDemonstracaoNaoEntraNaRun() {
        abrirMenu("en")
        tocar(t("android.comecar"))
        esperar("a leitura ligar") { CapturaService.lendo }
        val servico = CapturaService.ativo!!
        esperar("o menu entrar na conta") { servico.contadas > 0 }
        abrirDemo()
        val antes = servico.contadas
        irPara("tutorial.avancar", "ABAIXO")
        irPara("tutorial.avancar", "PULAR")
        val pergunta = Leitura(ok = true, stat = "phy", nome = "Vega", sequencia = 3, pontos = 120)
        val resposta = Conselho(pronto = true, veredito = "ACIMA", lado = "ACIMA", leitura = pergunta)
        servico.ver(pergunta, resposta)
        servico.ver(Leitura(resultado = true, recorde = 9), null)
        assertEquals("leituras da demonstração na run", antes, servico.contadas)
        assertEquals(emptyList<Conselho>(), servico.runs.respostas)
        assertEquals(emptyList<Run>(), servico.runs.historico())

        tocar(t("demo.fechar"))
        esperarMenu()
        esperar("o menu voltar à conta") { servico.contadas > antes }
        servico.ver(pergunta, resposta)
        servico.ver(Leitura(resultado = true, recorde = 9), null)
        assertEquals("controle: fora da demonstração a run é gravada", 3, servico.runs.historico().single().sequencia)
    }

    /** AC-015. A demonstração é só em pé: quem gira é outra tela nossa, por cima. */
    @Test
    fun girarEVoltarDaUmaRespostaNova() {
        abrirMenu("en")
        abrirDemo()
        val servico = CapturaService.ativo!!
        fun deitado() = servico.capturar()?.first?.let { m -> (m.cols() > m.rows()).also { m.release() } }
        val automatica = comando("settings get system accelerometer_rotation")
        val outra = instrumentacao.startActivitySync(
            Intent(app, ComponentActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        try {
            assertTrue(instrumentacao.uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_90))
            esperar("o quadro deitado") { deitado() == true }
            esperar("a resposta sair") { resposta() == null }
            assertTrue(instrumentacao.uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_0))
            instrumentacao.runOnMainSync { outra.finish() }
            esperar("o quadro em pé") { deitado() == false }
            esperarResposta("ACIMA")
        } finally {
            instrumentacao.uiAutomation.setRotation(UiAutomation.ROTATION_UNFREEZE)
            comando("settings put system accelerometer_rotation $automatica")
            instrumentacao.runOnMainSync { outra.finish() }
        }
    }

    /** No Android 12+ Voltar não destrói o menu: reabrir o app passa só por `onRestart`/`onStart`. */
    @Test
    fun reabrir_o_app_com_o_menu_vivo_busca_cartas_de_novo() {
        Cartas.buscouEm = null
        abrirMenu("en")
        esperar("a busca ao abrir") { Cartas.buscouEm != null }
        val velha = Cartas.buscouEm!! - 3_600_000
        Cartas.buscouEm = velha
        val outra = instrumentacao.startActivitySync(
            Intent(app, ComponentActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        try {
            esperar("o menu parar") {
                var parado = false
                instrumentacao.runOnMainSync {
                    parado = !(menu as ComponentActivity).lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
                }
                parado
            }
        } finally {
            instrumentacao.runOnMainSync { outra.finish() }
        }
        esperar("a busca ao voltar", 30_000) { Cartas.buscouEm!! > velha }
    }

    /** Só local: toca no pedido de verdade do Android (`-e pedidoReal true`). */
    @Test
    fun pedido_real_recusar_volta_ao_menu() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("pedidoReal") == "true")
        comando("appops set ${app.packageName} PROJECT_MEDIA default")
        abrirMenu("en")
        tocar(t("menu.demo"))
        esperar("o pedido do Android") { no("Cancel") != null }
        SystemClock.sleep(500)                     // o diálogo ignora toque enquanto entra
        tocar("Cancel")
        esperarMenu()
        assertNull(CapturaService.ativo)
    }
}
