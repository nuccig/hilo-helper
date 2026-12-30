package io.github.nuccig.hilohelper

import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.media.projection.MediaProjectionManager
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.Display
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.nuccig.hilohelper.Textos.t
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.json.JSONObject
import org.junit.runner.RunWith
import org.opencv.core.Mat
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.abs

/**
 * A captura de verdade sobre telas nossas; o quadro só existe em memória. A permissão vem por comando
 * (`appops PROJECT_MEDIA`). Com `-e pedidoReal true`, os testes do fim tocam no pedido do Android (só local).
 */
@RunWith(AndroidJUnit4::class)
class CapturaTest {
    private val instrumentacao = InstrumentationRegistry.getInstrumentation()
    private val app = Ouro.app
    private val avisos = app.getSystemService(NotificationManager::class.java)
    private lateinit var menu: Activity
    private val pastaDasRuns = File(app.cacheDir, "runs-captura")

    private fun comando(c: String) =
        ParcelFileDescriptor.AutoCloseInputStream(instrumentacao.uiAutomation.executeShellCommand(c)).use { it.readBytes() }

    private fun <T : Any> naTela(f: () -> T): T {
        lateinit var r: T
        instrumentacao.runOnMainSync { r = f() }
        return r
    }

    private fun esperar(oQue: String, ms: Long = 30_000, ja: () -> Boolean) {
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
        comando("pm grant ${app.packageName} android.permission.POST_NOTIFICATIONS")
        comando("appops set ${app.packageName} SYSTEM_ALERT_WINDOW allow")
        comando("appops set ${app.packageName} PROJECT_MEDIA allow")
        pastaDasRuns.deleteRecursively()
        CapturaService.pastaDasRuns = pastaDasRuns          // o histórico de verdade fica como está
        val dados = File(app.filesDir, "dados")
        if (!Cartas.prontas(dados)) Ouro.cartas.copyRecursively(dados, overwrite = true)
        Ouro.guiaVisto()
        menu = instrumentacao.startActivitySync(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    @After
    fun desfazer() {
        CapturaService.ativo?.let { app.stopService(Intent(app, CapturaService::class.java)) }
        esperar("o serviço sair") { CapturaService.ativo == null }
        CapturaService.pastaDasRuns = null
        pastaDasRuns.deleteRecursively()
        if (::menu.isInitialized) instrumentacao.runOnMainSync { menu.finish() }
        comando("appops set ${app.packageName} PROJECT_MEDIA default")
    }

    private fun pedir() = menu.startActivity(Intent(menu, PedirCaptura::class.java))

    /** O painel e o estado nascem logo depois da sessão, na thread principal. */
    private fun esperarCaptura() {
        esperar("a captura começar") { CapturaService.lendo && CapturaService.ativo?.codigo !in listOf(null, "", "parou") }
        instrumentacao.waitForIdleSync()
    }

    private fun ligar(): CapturaService {
        pedir()
        esperarCaptura()
        val servico = CapturaService.ativo!!
        esperar("o leitor carregar", 90_000) { servico.codigo != "carregando" }
        assertTrue("não carregou", servico.codigo != "erro_carregar")
        return servico
    }

    private fun quadro(servico: CapturaService): Pair<Mat, Long> {
        var q: Pair<Mat, Long>? = null
        esperar("um quadro") { servico.capturar().also { q = it } != null }
        return q!!
    }

    private fun pixel(m: Mat, x: Int, y: Int) = m.get(y, x).map { it.toInt() }.toIntArray()

    private fun tela() = app.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY).let {
        app.createDisplayContext(it).createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
    }

    /** Depois de parar não sobra serviço, janela, composição, notificação nem thread de leitura. */
    private fun conferirQueNadaSobrou(painel: Painel, leitura: Thread?) {
        esperar("o serviço sair") { CapturaService.ativo == null }
        instrumentacao.waitForIdleSync()
        assertFalse("janela", naTela { painel.view.isAttachedToWindow })
        assertFalse("composição", naTela { painel.view.hasComposition })
        assertEquals(Lifecycle.State.DESTROYED, painel.dono.lifecycle.currentState)
        esperar("a notificação sumir") { avisos.activeNotifications.isEmpty() }
        leitura?.join(30_000)
        assertFalse("thread de leitura viva", leitura?.isAlive == true)
    }

    @Test
    fun liga_le_um_quadro_da_nossa_tela_e_para_sem_sobras() {
        val servico = ligar()
        esperar("a notificação") { avisos.activeNotifications.isNotEmpty() }
        val painel = servico.painel!!
        val leitura = servico.linhaDeLeitura!!
        var area = Rect()
        esperar("o painel na tela") { naTela { painel.retangulos() }.firstOrNull()?.also { area = it } != null }
        SystemClock.sleep(600)

        val tela = tela().getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
        val (m, _) = quadro(servico)
        assertEquals(tela.width(), m.cols())
        assertEquals(tela.height(), m.rows())
        // a tinta #231942 do alto do menu: com R e B trocados, falha
        val tinta = pixel(m, 10, tela.height() / 20)
        assertTrue("tinta veio ${tinta.toList()}", intArrayOf(0x42, 0x19, 0x23).indices.all { abs(tinta[it] - intArrayOf(0x42, 0x19, 0x23)[it]) <= 3 })
        for ((x, y) in listOf(area.centerX() to area.centerY(), area.left to area.top, area.right - 1 to area.bottom - 1)) {
            assertArrayEquals("painel em ($x, $y)", intArrayOf(0, 0, 0), pixel(m, x, y))
        }
        assertTrue("fora do painel apagado", pixel(m, area.left - 4, area.centerY()).any { it > 0 })
        m.release()

        // tela parada: o painel muda e só vale um quadro posterior, que o redesenho força
        esperar("a leitura assentar") { servico.codigo == "procurando" }
        SystemClock.sleep(2_000)
        val antes = servico.mudouEm
        instrumentacao.runOnMainSync { painel.parou() }         // só o desenho: o cartão cresce
        esperar("a mudança do painel") { servico.mudouEm > antes }
        val (n, hora) = quadro(servico)
        assertTrue("quadro anterior à mudança", hora >= servico.mudouEm)
        // numa tela parada, só o redesenho dá um quadro logo depois da folga
        val atraso = (hora - servico.mudouEm) / 1_000_000
        assertTrue("o redesenho não veio: quadro só $atraso ms depois da folga", atraso < 2_000)
        n.release()

        // parar pela ação da notificação
        avisos.activeNotifications.single().notification.actions.single().actionIntent.send()
        conferirQueNadaSobrou(painel, leitura)
    }

    @Test
    fun o_x_do_painel_para_tudo() {
        val servico = ligar()
        val painel = servico.painel!!
        val leitura = servico.linhaDeLeitura
        instrumentacao.runOnMainSync { painel.aoFechar() }
        conferirQueNadaSobrou(painel, leitura)
    }

    @Test
    fun parar_no_meio_do_carregamento_nao_derruba() {
        pedir()
        esperarCaptura()
        val servico = CapturaService.ativo!!
        val painel = servico.painel!!
        val leitura = servico.linhaDeLeitura
        app.stopService(Intent(app, CapturaService::class.java))
        conferirQueNadaSobrou(painel, leitura)
    }

    @Test
    fun falha_ao_carregar_solta_a_captura_e_um_novo_pedido_volta_a_ler() {
        // sem cartas o menu voltaria à primeira tela e baixaria outras: ele sai antes
        instrumentacao.runOnMainSync { menu.finish() }
        fun pedirSemMenu() = app.startActivity(Intent(app, PedirCaptura::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val cartas = File(app.filesDir, "dados/cartas.json")
        val guardadas = File(app.filesDir, "cartas.guardadas")
        assertTrue(cartas.renameTo(guardadas))
        try {
            pedirSemMenu()
            esperarCaptura()
            val servico = CapturaService.ativo!!
            // a demonstração troca de rodada durante o carregamento
            val antes = naTela { servico.codigo.also { servico.recomecar() } }
            assertEquals("carregando", antes)
            esperar("o erro de carregar", 90_000) { servico.codigo == "erro_carregar" }
            instrumentacao.waitForIdleSync()
            assertFalse("a sessão ficou ligada", CapturaService.lendo)
            assertTrue(naTela { servico.painel!!.view.isAttachedToWindow })
            esperar("o título do erro") { tituloDoAviso() == t("estado.erro_carregar.titulo") }
        } finally {
            guardadas.renameTo(cartas)
        }
        pedirSemMenu()
        esperarCaptura()
        val servico = CapturaService.ativo!!
        esperar("o leitor carregar", 90_000) { servico.codigo == "procurando" }
        esperar("o título de leitura") { tituloDoAviso() == t("android.servico.titulo") }
    }

    @Test
    fun start_reading_com_a_leitura_ligada_abre_o_painel_encolhido() {
        val painel = ligar().painel!!
        fun largura() = naTela { painel.view.width }
        var area = Rect()
        esperar("o painel na tela") { naTela { painel.retangulos() }.firstOrNull()?.also { area = it } != null }
        val aberto = largura()
        comando("input tap ${area.centerX()} ${area.centerY()}")
        esperar("o painel encolher") { largura() < aberto / 2 }
        pedir()
        esperar("o painel abrir") { largura() == aberto }
    }

    @Test
    fun um_arraste_do_painel_conta_uma_mudanca() {
        val servico = ligar()
        val painel = servico.painel!!
        fun area() = naTela { painel.retangulos() }.firstOrNull()
        esperar("a leitura assentar") { servico.codigo == "procurando" && area() != null }
        SystemClock.sleep(1_000)                            // o cartão acaba de mudar de tamanho
        val antes = area()!!
        Tempos.limpar()
        val inicio = System.nanoTime()
        comando("input swipe ${antes.centerX()} ${antes.centerY()} ${antes.centerX()} ${antes.centerY() / 3} 600")
        esperar("o painel mudar de lugar") { area()?.let { it.centerY() < antes.centerY() / 2 } == true }
        SystemClock.sleep(1_000)
        assertEquals(1, Tempos.guardar(Medida(inicio), System.nanoTime()).painel)
        Tempos.limpar()
    }

    @Test
    fun a_demonstracao_deixa_os_tempos_da_resposta_mesmo_depois_de_parar() {
        Tempos.limpar()
        val demo = instrumentacao.startActivitySync(Intent(app, Demo::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        try {
            esperar("os tempos de uma resposta", 120_000) { Tempos.ultimas.isNotEmpty() }
            val r = Tempos.ultimas.first()
            assertTrue("$r", r.leituras >= 1 && r.msOcr > 0 && r.msDicas > 0 && r.painel >= 0)
            assertTrue("$r", r.msTotal > r.msOcr)
            app.stopService(Intent(app, CapturaService::class.java))
            esperar("o serviço sair") { CapturaService.ativo == null }
            assertEquals(r, Tempos.ultimas.first())
        } finally {
            instrumentacao.runOnMainSync { demo.finish() }
            Tempos.limpar()
        }
    }

    /** Outra projeção toma o lugar da nossa: é o caminho do `onStop` do Android. */
    private fun androidEncerra(servico: CapturaService) {
        val outra = instrumentacao.startActivitySync(
            Intent(app, ComponentActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ) as ComponentActivity
        val gerente = app.getSystemService(MediaProjectionManager::class.java)
        var projecao: android.media.projection.MediaProjection? = null
        instrumentacao.runOnMainSync {
            outra.activityResultRegistry.register("outra", ActivityResultContracts.StartActivityForResult()) { r ->
                projecao = gerente.getMediaProjection(r.resultCode, r.data!!)
            }.launch(gerente.createScreenCaptureIntent())
        }
        esperar("o onStop") { servico.codigo == "parou" }
        instrumentacao.runOnMainSync {
            projecao?.stop()
            outra.finish()
        }
    }

    private fun tituloDoAviso() =
        avisos.activeNotifications.singleOrNull()?.notification?.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()

    /** Depois de tudo parado, uma notificação órfã ainda pode aparecer. */
    private fun conferirQueNenhumaVolta() {
        SystemClock.sleep(2_000)
        assertEquals(emptyList<String>(), avisos.activeNotifications.map {
            it.notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString()
        })
    }

    /* Uma rodada e o fim dela, com a leitura pronta: não há tela RESULTS nossa. */
    private val pergunta = Leitura(ok = true, stat = "phy", nome = "Vega", sequencia = 3, pontos = 120)
    private val resposta = Conselho(pronto = true, veredito = "ACIMA", lado = "ACIMA", leitura = pergunta)
    private val resultado = Leitura(resultado = true, recorde = 9)

    @Test
    fun o_android_encerra_o_painel_fica_e_start_again_volta_a_ler() {
        val servico = ligar()
        val painel = servico.painel!!
        val leitura = servico.linhaDeLeitura!!
        val runs = servico.runs
        esperar("o título de leitura") { tituloDoAviso() == t("android.servico.titulo") }
        servico.ver(pergunta, resposta)
        androidEncerra(servico)
        esperar("o título de parado") { tituloDoAviso() == t("android.parou.titulo") }
        assertFalse(CapturaService.lendo)
        assertTrue(naTela { painel.view.isAttachedToWindow })
        leitura.join(30_000)
        assertFalse("o Ajudante não foi solto", leitura.isAlive)

        instrumentacao.runOnMainSync { painel.aoRecomecar() }
        esperar("a captura voltar") { CapturaService.lendo }
        assertSame(servico, CapturaService.ativo)
        assertSame(painel, servico.painel)
        esperar("o leitor carregar", 90_000) { servico.codigo == "procurando" }
        quadro(servico).first.release()
        esperar("o título de leitura") { tituloDoAviso() == t("android.servico.titulo") }

        // a run continua: a resposta de antes do encerramento entra na conta
        assertSame(runs, servico.runs)
        servico.ver(resultado, null)
        val run = runs.historico().single()
        assertEquals(listOf(3, 120, 1), listOf(run.sequencia, run.pontos, run.certezas))
        esperar("o resumo no painel") { naTela { painel.resumo?.sequencia ?: 0 } == 3 }

        val nova = servico.linhaDeLeitura
        app.stopService(Intent(app, CapturaService::class.java))
        conferirQueNadaSobrou(painel, nova)
        conferirQueNenhumaVolta()
    }

    /** O `onDestroy` já está na fila quando o idioma muda: a mensagem de `aoTrocar` fica atrás dele. */
    @Test
    fun parar_e_trocar_o_idioma_na_mesma_passada_nao_deixa_notificacao() = trocarAoParar(pararAntes = true)

    /** A mensagem de `aoTrocar` roda com o pedido de parar já feito e o `onDestroy` ainda por vir. */
    @Test
    fun trocar_o_idioma_e_parar_na_mesma_passada_nao_deixa_notificacao() = trocarAoParar(pararAntes = false)

    private fun trocarAoParar(pararAntes: Boolean) {
        val servico = ligar()
        val painel = servico.painel!!
        val leitura = servico.linhaDeLeitura
        val antes = Textos.idioma
        fun parar() = app.stopService(Intent(app, CapturaService::class.java))
        fun trocar() = Textos.usar(app, if (antes == "de") "pt" else "de")
        try {
            instrumentacao.runOnMainSync {
                if (pararAntes) {
                    parar()
                    SystemClock.sleep(1_000)            // o tempo de o pedido do Android entrar na fila
                    trocar()
                } else {
                    trocar()
                    parar()
                    SystemClock.sleep(1_000)
                }
            }
            conferirQueNadaSobrou(painel, leitura)
            conferirQueNenhumaVolta()
        } finally {
            instrumentacao.runOnMainSync { Textos.usar(app, antes) }
        }
    }

    /** O pacote dos testes com outro `cartas.json`, instalado como o baixado. */
    private fun instalarBase(cartasJson: (JSONObject) -> Unit) {
        val saida = ByteArrayOutputStream()
        ZipOutputStream(saida).use { zip ->
            Ouro.cartas.walk().filter { it.isFile }.forEach { arquivo ->
                val nome = arquivo.relativeTo(Ouro.cartas).invariantSeparatorsPath
                zip.putNextEntry(ZipEntry(nome))
                if (nome == "cartas.json") zip.write(JSONObject(arquivo.readText()).also(cartasJson).toString().toByteArray())
                else arquivo.inputStream().use { it.copyTo(zip) }
            }
        }
        val pacote = saida.toByteArray()
        val sha = MessageDigest.getInstance("SHA-256").digest(pacote).joinToString("") { "%02x".format(it) }
        Cartas.instalarCartas(pacote, JSONObject().put("versao", "1").put("sha256", sha), File(app.filesDir, "dados"))
    }

    /** A pasta trocada leva um `cards.json`: ficando, o menu dos outros testes iria buscar cartas de verdade. */
    private fun devolvendoAsCartas(teste: () -> Unit) {
        val dados = File(app.filesDir, "dados")
        val guardadas = File(app.filesDir, "dados.do-teste")
        guardadas.deleteRecursively()
        assertTrue(dados.copyRecursively(guardadas))
        try {
            teste()
        } finally {
            dados.deleteRecursively()
            assertTrue(guardadas.renameTo(dados))
        }
    }

    private fun so(n: Int): (JSONObject) -> Unit = { base ->
        val todas = base.getJSONArray("cartas")
        base.put("cartas", org.json.JSONArray(List(n) { todas.get(it) }))
    }

    @Test
    fun trocar_as_cartas_com_a_leitura_ligada_le_com_a_base_nova() = devolvendoAsCartas {
        val servico = ligar()
        val leitura = servico.linhaDeLeitura!!
        esperar("a leitura assentar") { servico.codigo == "procurando" }
        val antes = servico.cartasNaBase
        assertTrue("base de teste pequena: $antes", antes > 100)
        esperar("a primeira leitura") { servico.contadas > 0 }        // senão o estado dela apaga a resposta abaixo
        servico.ver(pergunta, this.resposta)                    // uma run em curso, que a troca não pode zerar
        // uma resposta da base antiga na tela; com a tela parada a leitura sozinha não a tira
        val resposta = resposta.copy(previsao = Previsao("phy", 70, 1.0, 37, 37, 0, 0, emptyMap(), emptyList(), null))
        naTela { servico.responder(resposta) }
        SystemClock.sleep(1_500)
        assertSame(resposta, servico.mostrado)

        instalarBase(so(100))
        esperar("a leitura recomeçar com a base nova") {
            servico.cartasNaBase == 100 && servico.codigo == "procurando" && servico.mostrado == null
        }
        assertTrue(CapturaService.lendo && leitura.isAlive)
        quadro(servico).first.release()

        // uma base que passa na instalação e não carrega: a anterior continua, e a leitura também
        naTela { servico.responder(resposta) }
        instalarBase { it.put("cartas", org.json.JSONArray("[{}]")) }
        esperar("a rodada recomeçar") { servico.codigo == "procurando" && servico.mostrado == null }
        assertEquals(100, servico.cartasNaBase)
        assertTrue(CapturaService.lendo && leitura.isAlive)
        quadro(servico).first.release()

        servico.ver(resultado, null)
        assertEquals(3, servico.runs.historico().single().sequencia)
    }

    @Test
    fun a_resposta_da_base_velha_sai_antes_de_recarregar() = devolvendoAsCartas {
        val servico = ligar()
        esperar("a leitura assentar") { servico.codigo == "procurando" }
        esperar("a primeira leitura") { servico.contadas > 0 }
        val antes = servico.cartasNaBase
        naTela { servico.responder(resposta.copy(previsao = Previsao("phy", 70, 1.0, 37, 37, 0, 0, emptyMap(), emptyList(), null))) }
        // com a trava na mão do teste a recarga não começa: o que o painel mostra é o de antes dela
        synchronized(Cartas.troca) {
            instalarBase(so(100))
            esperar("a resposta velha sair") { servico.mostrado == null && servico.codigo == "procurando" }
            assertEquals(antes, servico.cartasNaBase)
        }
        esperar("a base nova") { servico.cartasNaBase == 100 }
    }

    @Test
    fun cartas_que_chegam_durante_a_carga_nao_se_perdem() = devolvendoAsCartas {
        pedir()
        esperarCaptura()
        val servico = CapturaService.ativo!!
        assertEquals("carregando", servico.codigo)
        instalarBase(so(100))
        esperar("a base nova", 90_000) { servico.cartasNaBase == 100 && servico.codigo == "procurando" }
    }

    private fun naFrente() = String(comando("dumpsys activity activities")).lineSequence()
        .firstOrNull { "topResumedActivity" in it || "mResumedActivity" in it }.orEmpty()

    @Test
    fun your_stats_abre_sobre_o_que_estava_na_frente_e_voltar_o_devolve() {
        val servico = ligar()
        val painel = servico.painel!!
        val leitura = servico.linhaDeLeitura!!
        // outro app na frente, como o jogo. Não os Ajustes: algumas telas deles escondem o painel
        comando("am start -a android.intent.action.SHOW_ALARMS")
        esperar("o outro app") { "deskclock" in naFrente() }
        servico.ver(pergunta, resposta)
        servico.ver(resultado, null)
        esperar("o resumo no painel") { naTela { painel.resumo != null } }
        SystemClock.sleep(600)
        val area = naTela { painel.retangulos() }.first()
        val dp = app.resources.displayMetrics.density
        // "Your stats" fica à direita da folha branca
        comando("input tap ${(area.right - 60 * dp).toInt()} ${(area.bottom - 39 * dp).toInt()}")
        esperar("as estatísticas") { ".Estatisticas" in naFrente() }
        assertTrue("a leitura parou", CapturaService.lendo && leitura.isAlive)
        // "resumed" vem antes do foco: um Voltar nesse intervalo se perde na splash, que tem outro título
        esperar("o foco nas estatísticas") {
            String(comando("dumpsys window")).lineSequence().any { "mCurrentFocus" in it && ".Estatisticas" in it }
        }
        instrumentacao.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
        esperar("voltar ao outro app") { "deskclock" in naFrente() }
        assertTrue(CapturaService.lendo)
        comando("input keyevent KEYCODE_HOME")
    }

    @Test
    fun abrir_e_fechar_o_painel_cinco_vezes_nao_vaza() {
        val contexto = tela()
        repeat(5) {
            val painel = naTela { Painel(contexto) }
            esperar("o painel aparecer") { naTela { painel.view.isAttachedToWindow && painel.view.hasComposition } }
            instrumentacao.runOnMainSync {
                painel.fechar()
                painel.fechar()
            }
            instrumentacao.waitForIdleSync()
            assertFalse(naTela { painel.view.isAttachedToWindow })
            assertFalse(naTela { painel.view.hasComposition })
            assertEquals(Lifecycle.State.DESTROYED, painel.dono.lifecycle.currentState)
        }
    }

    private fun botaoDoPedido(texto: String): AccessibilityNodeInfo? =
        instrumentacao.uiAutomation.rootInActiveWindow?.findAccessibilityNodeInfosByText(texto)
            ?.firstOrNull { it.text?.toString() == texto }

    private fun tocarNoPedido(texto: String) {
        var botao: AccessibilityNodeInfo? = null
        esperar("o botão $texto do pedido") { botaoDoPedido(texto).also { botao = it } != null }
        SystemClock.sleep(500)                 // o diálogo ignora toque enquanto entra
        assertTrue(botao!!.performAction(AccessibilityNodeInfo.ACTION_CLICK))
    }

    private fun soLocal() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("pedidoReal") == "true")
    }

    @Test
    fun pedido_real_recusar_com_toque_duplo_nao_deixa_nada() {
        soLocal()
        comando("appops set ${app.packageName} PROJECT_MEDIA default")
        instrumentacao.runOnMainSync {
            pedir()
            pedir()
        }
        tocarNoPedido("Cancel")
        SystemClock.sleep(2_000)
        assertEquals("um segundo pedido na tela", null, botaoDoPedido("Cancel"))
        assertEquals(null, CapturaService.ativo)
        assertTrue(avisos.activeNotifications.isEmpty())
    }

    @Test
    fun pedido_real_start_again_com_outro_app_na_frente() {
        soLocal()
        val servico = ligar()
        androidEncerra(servico)
        instrumentacao.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        SystemClock.sleep(2_000)
        comando("appops set ${app.packageName} PROJECT_MEDIA default")
        instrumentacao.runOnMainSync { servico.painel!!.aoRecomecar() }
        tocarNoPedido("Start")
        esperar("a captura voltar") { CapturaService.lendo }
        SystemClock.sleep(2_000)
        val naFrente = instrumentacao.uiAutomation.rootInActiveWindow?.packageName?.toString()
        assertTrue("o app veio para a frente: $naFrente", naFrente != app.packageName)
    }
}
