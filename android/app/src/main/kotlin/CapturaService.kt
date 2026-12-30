package io.github.nuccig.hilohelper

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.view.Display
import android.view.WindowManager
import io.github.nuccig.hilohelper.Textos.t
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import java.io.File
import kotlin.math.abs

/** A captura, a thread de leitura e o painel. Nenhum quadro é gravado, nem vai para o log. */
class CapturaService : Service() {
    private val principal = Handler(Looper.getMainLooper())
    private val linhaDosQuadros = HandlerThread("quadros")
    @Volatile
    private var sessao: Sessao? = null
    @Volatile
    internal var painel: Painel? = null
        private set

    /** Áreas do painel a apagar do quadro, e a hora (relógio do Image.timestamp) antes da qual o quadro não vale. */
    @Volatile
    private var apagados = emptyList<Rect>()

    @Volatile
    internal var mudouEm = 0L
        private set

    /** O que o painel mostra agora: a resposta, ou nulo com o código do estado. */
    @Volatile
    internal var mostrado: Conselho? = null
        private set

    @Volatile
    internal var codigo = ""
        private set

    /** Muda a cada `recomecar`: o que foi lido antes não vale mais. */
    @Volatile
    private var geracao = 0

    /** Quadros convertidos desde o início, para o teste. */
    @Volatile
    internal var convertidos = 0
        private set

    /** Cartas da base que a leitura usa, para o teste. */
    @Volatile
    internal var cartasNaBase = 0
        private set

    /** Do serviço, e não da sessão: "Start again" continua a run. */
    internal val runs by lazy { Runs(File(pastaDasRuns ?: filesDir, "runs.csv")) }

    /** Leituras que entraram na conta da run, para o teste. */
    @Volatile
    internal var contadas = 0
        private set

    private var destruido = false

    private val redesenhar = Runnable { painel?.redesenhar() }
    private val aoTrocarIdioma: () -> Unit = { principal.post { avisar() } }

    private inner class Sessao(val projecao: MediaProjection) {
        private val trava = Any()
        private var leitor: ImageReader? = null
        private var ultima: Image? = null           // sem quadro novo, a tela está igual: este continua valendo
        private var tela: VirtualDisplay? = null
        private var largura = 0
        private var altura = 0

        @Volatile
        var viva = true
            private set
        val linha = Thread({ ler(this) }, "leitura")

        val retorno = object : MediaProjection.Callback() {
            override fun onStop() = androidParou(this@Sessao)

            override fun onCapturedContentResize(width: Int, height: Int) = redimensionar(width, height)
        }

        fun abrir(w: Int, h: Int) {
            largura = w
            altura = h
            val novo = novoLeitor(w, h)
            synchronized(trava) { leitor = novo }
            tela = checkNotNull(projecao.createVirtualDisplay(
                "HiLo", w, h, resources.configuration.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, novo.surface, null, principal,
            )) { "createVirtualDisplay devolveu nulo" }
            linha.start()
        }

        private fun novoLeitor(w: Int, h: Int) = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 3).apply {
            setOnImageAvailableListener({ de ->
                synchronized(trava) {
                    if (de !== leitor) return@synchronized           // trocado ou fechado
                    val nova = de.acquireLatestImage() ?: return@synchronized
                    ultima?.close()
                    ultima = nova
                }
            }, Handler(linhaDosQuadros.looper))
        }

        fun redimensionar(w: Int, h: Int) {
            val vd = tela ?: return
            if (!viva || w <= 0 || h <= 0 || w == largura && h == altura) return
            try {
                val novo = novoLeitor(w, h)
                // O `resize` calcula a escala pela superfície: ela troca antes. E quadro que chega antes de
                // `leitor` trocar se perde.
                val velho = synchronized(trava) {
                    ultima?.close()
                    ultima = null
                    leitor.also { leitor = novo }
                }
                try {
                    vd.surface = novo.surface
                    vd.resize(w, h, resources.configuration.densityDpi)
                } finally {
                    velho?.close()
                }
                largura = w
                altura = h
                Log.i(MARCA, "captura ${w}x$h")
            } catch (e: Exception) {
                Log.e(MARCA, "não redimensionou", e)
                stopSelf()
            }
        }

        /** O último quadro, já em BGR e com o painel em preto, e a hora dele. Nulo: não há quadro que valha,
         *  ou é o da hora `menos`, que não vale a pena converter de novo. */
        fun capturar(menos: Long = -1): Pair<Mat, Long>? = synchronized(trava) {
            val imagem = ultima ?: return null
            val hora = imagem.timestamp
            val areas = apagados                    // antes de `mudouEm`: áreas novas nunca passam com a hora antiga
            if (hora < mudouEm || hora == menos) return null
            convertidos++
            Quadro.apagar(Quadro.deImagem(imagem), areas) to hora
        }

        private fun soltarLeitor() {
            ultima?.close()
            ultima = null
            leitor?.close()
            leitor = null
        }

        /** Não espera a leitura: a thread solta o `Ajudante` e os `Mat` dela quando terminar. */
        fun encerrar() {
            viva = false
            linha.interrupt()
            tela?.release()
            tela = null
            synchronized(trava) { soltarLeitor() }
            projecao.unregisterCallback(retorno)
            projecao.stop()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Textos.iniciar(this)
        Textos.aoTrocar.add(aoTrocarIdioma)
        linhaDosQuadros.start()
        ativo = this
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null || intent.action == PARAR) {
            stopSelf()
        } else if (sessao == null) {                 // um token novo derrubaria a captura em curso
            try {
                comecar(intent)
            } catch (e: Exception) {
                Log.e(MARCA, "a captura não começou", e)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    /** A ordem que o Android 14 exige: primeiro plano, projeção, retorno, um só VirtualDisplay. */
    private fun comecar(intent: Intent) {
        startForeground(AVISO, aviso("android.servico.titulo"), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        @Suppress("DEPRECATION")
        val dados = intent.getParcelableExtra<Intent>(DADOS)!!
        val projecao = getSystemService(MediaProjectionManager::class.java)
            .getMediaProjection(intent.getIntExtra(RESULTADO, 0), dados)!!
        val nova = Sessao(projecao)
        sessao = nova
        projecao.registerCallback(nova.retorno, principal)
        if (painel == null) criarPainel() else painel?.abrir()
        dizer("carregando")
        val area = telaInteira()
        nova.abrir(area.width(), area.height())
    }

    private val contextoDaJanela by lazy {
        createDisplayContext(getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY))
            .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
    }

    /** Os mesmos pixels do painel: a tela com as barras. */
    private fun telaInteira() = contextoDaJanela.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds

    private fun criarPainel() {
        val novo = Painel(contextoDaJanela)
        var x: Any? = null                                  // o X é um por arraste
        var arraste = Any()                                 // e `Tempos`, do processo, não pode segurar a janela
        novo.aoMudar = {
            // ao soltar, o X já saiu (é a última mudança dele) e `arrastando` ainda vale
            val alvo = novo.alvo
            if (alvo != null && alvo !== x) {
                x = alvo
                arraste = Any()
            }
            Tempos.mudou(System.nanoTime(), arraste.takeIf { novo.arrastando })
            mudou()
        }
        novo.aoFechar = ::stopSelf
        novo.aoRecomecar = { startActivity(Intent(this, PedirCaptura::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        // sem afinidade no manifesto: vira tarefa própria, e Voltar mostra o jogo
        novo.aoVerEstatisticas = { startActivity(Intent(this, Estatisticas::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        painel = novo
    }

    private fun mudou() {
        mudouEm = System.nanoTime() + FOLGA_MS * 1_000_000      // antes de `apagados`: ver `capturar`
        apagados = painel?.retangulos().orEmpty()
        principal.removeCallbacks(redesenhar)
        principal.postDelayed(redesenhar, FOLGA_MS)
    }

    /** O `cap is not fonte` de `Laco.run`: a demonstração trocou de rodada. A resposta sai já e a leitura volta do zero. */
    internal fun recomecar() {
        if (sessao == null) return
        geracao++
        mudou()                                          // nenhum quadro anterior vale
        if (codigo != "carregando" && codigo != "erro_carregar") dizer("procurando")
    }

    private fun dizer(status: String) {
        mostrado = null
        codigo = status
        painel?.estado(status)
        Log.i(MARCA, "estado: $status")
    }

    internal fun responder(c: Conselho) {
        mostrado = c
        codigo = ""
        painel?.mostrar(c)
        Log.i(MARCA, "resposta: ${c.veredito}")
    }

    /** Só depois de `responder`: a mudança que a resposta causa no painel fica fora da conta. */
    private fun guardarTempo(medida: Medida) {
        val r = Tempos.guardar(medida, System.nanoTime())
        Log.i(MARCA, "tempo: total=${r.msTotal} leituras=${r.leituras} ocr=${r.msOcr} dicas=${r.msDicas} painel=${r.painel}")
    }

    /** Acaba a sessão e deixa o serviço e o painel. Falso: ela já tinha sido trocada ou encerrada. */
    private fun soltar(qual: Sessao): Boolean {
        if (sessao !== qual) return false
        sessao = null
        qual.encerrar()
        return true
    }

    /** O `onStop` do Android, ou a leitura que morreu: sem captura e sem `Ajudante`, o painel fica para "Start again". */
    private fun androidParou(qual: Sessao) {
        if (!soltar(qual)) return
        mostrado = null
        codigo = "parou"
        painel?.parou()
        avisar()                                        // depois do código: o título sai dele
        Log.i(MARCA, "estado: parou")
    }

    /**
     * A run, como em `Laco.run`: toda leitura que veio, pronta ou não, com a resposta na tela. Grava na thread de quem
     * chama; o resumo vai ao painel pela principal. Não olha a geração: a run já está no histórico. Sem a sessão de
     * quem leu, o painel fica como está ("Start again"); com uma resposta na tela, ela é mais nova que o resumo.
     */
    internal fun ver(leitura: Leitura, mostrada: Conselho?, de: Any? = sessao) {
        if (Demo.visivel) return
        contadas++
        val fim = try {
            runs.ver(leitura, mostrada) ?: return
        } catch (e: Exception) {                        // o resumo nunca derruba a leitura
            Log.e(MARCA, "erro no resumo da run", e)
            return
        }
        Log.i(MARCA, "run terminada: sequência ${fim.sequencia}, ${fim.pontos} pontos, recorde ${fim.recorde}")
        principal.post { if (sessao != null && sessao === de && mostrado == null) painel?.fim(fim) }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (Build.VERSION.SDK_INT < 34) {            // do 14 em diante quem avisa é onCapturedContentResize
            val area = telaInteira()
            sessao?.redimensionar(area.width(), area.height())
        }
    }

    /** `Laco.run` (hol/app.py). Roda na thread "leitura"; a tela só muda pela thread principal. */
    private fun ler(minha: Sessao) {
        var feita = geracao
        fun naTela(fazer: () -> Unit) {
            val de = feita
            principal.post { if (sessao === minha && (de == geracao)) fazer() }
        }
        var ajudante: Ajudante? = null
        var ref: Mat? = null
        var trocas = 0                                  // a base que o `Ajudante` carregou
        try {
            val aj: Ajudante
            try {
                aj = synchronized(Cartas.troca) {
                    trocas = Cartas.trocas
                    Ajudante(this, File(filesDir, "dados")).also { ajudante = it }
                }
                cartasNaBase = aj.motor.size
                aj.leitor.aquecer()                     // já guardado: se falhar, o `finally` o fecha
            } catch (e: Throwable) {
                if (!minha.viva) return
                Log.e(MARCA, "não carregou", e)
                principal.post { if (soltar(minha)) { dizer("erro_carregar"); avisar() } }     // sem olhar `geracao`
                return
            }
            feita = geracao
            naTela { dizer("procurando") }
            val energia = getSystemService(PowerManager::class.java)
            var vista = -1L                             // a hora do último quadro convertido
            var firme = Firme()
            var mostrada: Conselho? = null
            var ultimoStatus: String? = null
            var relerEm = 0.0
            val cronometro = Cronometro()
            val movimento = Movimento()
            var comeco: Long? = null                    // a leitura que espera a tela parar já conta daqui
            fun status(s: String) {
                if (s != ultimoStatus) {
                    ultimoStatus = s
                    naTela { dizer(s) }
                }
            }
            while (minha.viva) {
                // cartas novas: a base é trocada aqui, entre uma leitura e outra, e a rodada recomeça
                val cartasNovas = Cartas.trocas != trocas
                val outraRodada = feita != geracao
                if (cartasNovas || outraRodada) {
                    feita = geracao
                    ref?.release()
                    ref = null
                    firme = Firme()
                    mostrada = null
                    ultimoStatus = null
                    relerEm = 0.0
                    comeco = null
                    movimento.zerar()
                    if (outraRodada) cronometro.outraRodada()      // com cartas novas a pergunta respondida continua
                    if (cartasNovas) status("procurando")        // a resposta da base antiga sai já
                }
                // depois de limpar: recarregar leva segundos
                if (cartasNovas) synchronized(Cartas.troca) {
                    trocas = Cartas.trocas
                    try {
                        aj.recarregar()
                        cartasNaBase = aj.motor.size
                        Log.i(MARCA, "cartas novas na leitura: $cartasNaBase")
                    } catch (e: Throwable) {
                        Log.e(MARCA, "as cartas novas não carregaram; a base antiga continua", e)
                    }
                }
                val naDemo = Demo.visivel                    // antes do quadro: o dela nunca conta
                // tela apagada: não há o que ler, e o tempo com ela assim não é de leitura
                val apagada = !energia.isInteractive
                if (apagada) {
                    cronometro.zerar()
                    relerEm = 0.0
                    comeco = null
                }
                val semTela = painel?.arrastando == true || apagada
                val captura = System.nanoTime()
                val novo = if (semTela) null else minha.capturar(if (comeco == null && agora() < relerEm) vista else -1)
                if (novo == null) {
                    movimento.zerar()
                    // o último quadro é posterior à folga e não veio outro: a tela está igual
                    if (!semTela && vista >= mudouEm) cronometro.igual(System.nanoTime())
                    Thread.sleep(INTERVALO_MS)
                    continue
                }
                val quadro = novo.first
                vista = novo.second
                val mini = miniatura(quadro)
                val igual = ref != null && diferenca(mini, ref) < 1.2
                val mexendo = movimento.ver(mini, agora())
                // sem resposta na tela, a borda que se mexe é a aba entrando: muda pouco o quadro inteiro, mas não espera o prazo
                val aba = comeco != null || mexendo && mostrada == null
                if (igual && !aba && agora() < relerEm) {
                    mini.release()
                    quadro.release()
                    cronometro.igual(System.nanoTime())
                    movimento.zerar()
                    Thread.sleep(INTERVALO_MS)
                    continue
                }
                val inicio = comeco ?: cronometro.ler(captura, vista, mudouEm, porPrazo = igual && !mexendo)
                if (mexendo) {
                    comeco = inicio
                    mini.release()
                    quadro.release()
                    Thread.sleep(INTERVALO_MS)
                    continue
                }
                comeco = null
                ref?.release()
                ref = mini
                val t0 = agora()
                var parada = false
                var c = try {
                    aj.analisar(quadro).also {
                        if (it.pronto) {
                            val depois = minha.capturar()?.first
                            parada = Firme.paradas(it.leitura!!, quadro, depois)
                            depois?.release()
                        }
                    }
                } catch (e: Exception) {
                    if (!minha.viva) break                  // a interrupção no meio da leitura é o fim normal
                    if (ultimoStatus != "erro_leitura") Log.e(MARCA, "erro na leitura", e)
                    Conselho(status = "erro_leitura")
                } finally {
                    quadro.release()
                }
                if (feita != geracao) continue              // trocou a rodada no meio da leitura
                if (c.pronto) {
                    val vale = firme.ler(c, t0, parada)
                    val previsao = c.previsao!!
                    cronometro.pronta(inicio, firme.desde == t0, previsao.stat to previsao.atual,
                        aj.leitor.msOcr, aj.leitor.msDicas)
                    relerEm = firme.reler(agora())
                    if (vale == null) {
                        mostrada = null
                        status("lendo_dicas")                // a resposta velha sai antes da nova
                    } else if (vale !== mostrada) {
                        mostrada = vale
                        ultimoStatus = null
                        val medida = cronometro.responder()
                        naTela {
                            responder(vale)
                            medida?.let(::guardarTempo)
                        }
                    }
                } else {
                    firme = Firme()
                    mostrada = null
                    relerEm = agora() + 0.5                  // ainda sem rodada legível: tenta de novo logo
                    status(c.status)
                }
                if (!naDemo) c.leitura?.let { ver(it, mostrada, minha) }
            }
        } catch (e: InterruptedException) {
            // parou
        } catch (e: Throwable) {
            Log.e(MARCA, "a leitura morreu", e)
            principal.post { androidParou(minha) }
        } finally {
            ref?.release()
            ajudante?.close()
        }
    }

    private fun miniatura(quadro: Mat): Mat {
        val pequena = Mat()
        Imgproc.resize(quadro, pequena, Size(96.0, 192.0), 0.0, 0.0, Imgproc.INTER_AREA)
        val cinza = Mat()
        Imgproc.cvtColor(pequena, cinza, Imgproc.COLOR_BGR2GRAY)
        pequena.release()
        return cinza
    }

    private fun agora() = SystemClock.elapsedRealtime() / 1000.0

    private fun titulo() = when {
        sessao != null -> "android.servico.titulo"
        codigo == "erro_carregar" -> "estado.erro_carregar.titulo"
        else -> "android.parou.titulo"
    }

    private fun aviso(titulo: String = titulo()): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CANAL, t("android.servico.canal"), NotificationManager.IMPORTANCE_LOW)
        )
        val parar = PendingIntent.getService(
            this, 0, Intent(this, CapturaService::class.java).setAction(PARAR), PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CANAL)
            .setSmallIcon(R.drawable.aviso)
            .setContentTitle(t(titulo))
            .setOngoing(true)
            .setForegroundServiceBehavior31()
            .addAction(Notification.Action.Builder(null, t("android.servico.parar"), parar).build())
            .build()
    }

    /** Sem isto o Android 12+ pode segurar a notificação por 10 s. */
    private fun Notification.Builder.setForegroundServiceBehavior31() = apply {
        if (Build.VERSION.SDK_INT >= 31) setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
    }

    private fun avisar() {
        if (destruido) return                           // a mensagem de `aoTrocar` que já estava na fila
        getSystemService(NotificationManager::class.java).notify(AVISO, aviso())
    }

    /** A leitura em curso, para o teste. */
    internal fun capturar() = sessao?.capturar()
    internal val linhaDeLeitura get() = sessao?.linha

    override fun onDestroy() {
        destruido = true
        ativo = null
        Textos.aoTrocar.remove(aoTrocarIdioma)
        principal.removeCallbacks(redesenhar)
        sessao?.let { sessao = null; it.encerrar() }
        painel?.fechar()
        painel = null
        linhaDosQuadros.quitSafely()
        stopForeground(STOP_FOREGROUND_REMOVE)
        // um `notify` entre o pedido de parar e aqui deixa uma notificação comum, que o `stopForeground` não tira
        getSystemService(NotificationManager::class.java).cancel(AVISO)
        Log.i(MARCA, "serviço encerrado")
        super.onDestroy()
    }

    companion object {
        private const val MARCA = "HiLo"
        private const val CANAL = "leitura"
        private const val AVISO = 1
        private const val PARAR = "io.github.nuccig.hilohelper.PARAR"
        private const val RESULTADO = "resultado"
        private const val DADOS = "dados"
        private const val INTERVALO_MS = 80L
        private const val FOLGA_MS = 500L           // a janela que muda de tamanho é animada por uns 350 ms

        @Volatile
        internal var ativo: CapturaService? = null
            private set

        val lendo get() = ativo?.sessao != null

        /** Os testes apontam o histórico para outra pasta antes de o serviço nascer. */
        @Volatile
        internal var pastaDasRuns: File? = null

        /** Só de uma tela visível: é o que deixa o serviço entrar em primeiro plano. */
        fun iniciar(contexto: Context, resultado: Int, dados: Intent) {
            contexto.startService(
                Intent(contexto, CapturaService::class.java).putExtra(RESULTADO, resultado).putExtra(DADOS, dados)
            )
        }
    }
}

private fun diferenca(a: Mat, b: Mat): Double {
    val dif = Mat()
    Core.absdiff(a, b, dif)
    return Core.mean(dif).`val`[0].also { dif.release() }
}

/**
 * Segura a leitura enquanto a borda direita se mexe. A aba das dicas entra deslizando por uns 300 ms, e a leitura que
 * começa antes de ela parar não acha dica nenhuma e se perde. Só no Android: no PC a leitura é rápida.
 */
internal class Movimento {
    private var antes = ByteArray(0)             // a borda na olhada anterior
    private var desde: Double? = null            // o começo desta espera; fica até a borda parar

    /** `mini`: o quadro reduzido e cinza de cada olhada; `agora` em segundos. Verdadeiro: ainda não leia. */
    fun ver(mini: Mat, agora: Double): Boolean {
        val lado = mini.submat(0, mini.rows(), mini.cols() * 74 / 100, mini.cols())
        val borda = ByteArray(lado.rows() * lado.cols())
        lado.get(0, 0, borda)
        lado.release()
        val mudou = antes.size == borda.size &&
            borda.indices.sumOf { abs((borda[it].toInt() and 0xff) - (antes[it].toInt() and 0xff)) } > borda.size * PARADA
        antes = borda
        if (!mudou) {
            zerar()
            return false
        }
        return agora - (desde ?: agora.also { desde = it }) < ESPERA
    }

    /** A próxima espera tem o prazo inteiro. */
    fun zerar() {
        desde = null
    }

    private companion object {
        const val PARADA = 0.5                   // diferença média por pixel; parada, a tela dá 0
        const val ESPERA = 0.6                   // a borda que nunca para atrasa só a primeira leitura
    }
}
