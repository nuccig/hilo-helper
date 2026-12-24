package io.github.nuccig.hilo.spike

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import java.io.File
import java.nio.ByteBuffer

const val TAG = "HiloSpike"
private const val CAPTURAR = "io.github.nuccig.hilo.spike.CAPTURAR"
private const val PAINEL = "io.github.nuccig.hilo.spike.PAINEL"

private class Quadro(val largura: Int, val altura: Int, val rowStride: Int, val pixelStride: Int) {
    val bytes: ByteBuffer = ByteBuffer.allocateDirect(rowStride * altura)
    var carimbo = 0L
}

// Tudo roda na main thread: listener, receiver, callback e toques.
class CapturaService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var quadro: Quadro? = null
    private var janelas: WindowManager? = null
    private var painel: View? = null
    private var largura = 0
    private var altura = 0
    private var receiverRegistrado = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            try {
                when (intent.action) {
                    CAPTURAR -> capturar(intent.getStringExtra("nome"))
                    PAINEL -> moverPainel(intent)
                }
            } catch (e: Exception) {
                Log.e(TAG, "erro ${intent.action}: $e")
            }
        }
    }

    private val callback = object : MediaProjection.Callback() {
        override fun onStop() {
            Log.i(TAG, "projecao encerrada")
            stopSelf()
        }

        // API 34+
        override fun onCapturedContentResize(width: Int, height: Int) {
            try {
                redimensionar(width, height)
            } catch (e: Exception) {
                Log.e(TAG, "erro resize ${width}x$height: $e")
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Um token novo encerraria a projeção atual. O segundo pedido é ignorado.
        if (projection != null) {
            Log.e(TAG, "erro captura ja ativa")
            return START_NOT_STICKY
        }
        try {
            iniciar(intent!!)
        } catch (e: Exception) {
            Log.e(TAG, "erro inicio: $e")
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun iniciar(intent: Intent) {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(TAG, TAG, NotificationManager.IMPORTANCE_LOW)
        )
        val aviso = Notification.Builder(this, TAG)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle("HiLo Spike: capturing")
            .build()
        startForeground(1, aviso, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)

        @Suppress("DEPRECATION")
        val data = intent.getParcelableExtra<Intent>("data")!!
        val mp = getSystemService(MediaProjectionManager::class.java)
            .getMediaProjection(intent.getIntExtra("resultCode", Activity.RESULT_CANCELED), data)!!
        projection = mp
        mp.registerCallback(callback, main)

        val tela = getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        val contexto = createDisplayContext(tela)
            .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
        val wm = contexto.getSystemService(WindowManager::class.java)
        janelas = wm
        val area = wm.maximumWindowMetrics.bounds
        largura = area.width()
        altura = area.height()
        val leitor = novoReader(largura, altura)
        reader = leitor
        display = mp.createVirtualDisplay(
            TAG, largura, altura, resources.configuration.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, leitor.surface, null, main
        )

        registerReceiver(
            receiver,
            IntentFilter().apply { addAction(CAPTURAR); addAction(PAINEL) },
            Manifest.permission.DUMP, main, RECEIVER_EXPORTED
        )
        receiverRegistrado = true
        Log.i(TAG, "captura iniciada largura=$largura altura=$altura")
        criarPainel(contexto, wm)
    }

    private fun novoReader(w: Int, h: Int) =
        ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2).apply {
            setOnImageAvailableListener({ leitor ->
                try {
                    // Copia e fecha logo: a última cópia fica para quando a tela está parada.
                    leitor.acquireLatestImage()?.use { imagem ->
                        val plano = imagem.planes[0]
                        val q = quadro?.takeIf {
                            it.largura == imagem.width && it.altura == imagem.height && it.rowStride == plano.rowStride
                        } ?: Quadro(imagem.width, imagem.height, plano.rowStride, plano.pixelStride)
                        // O buffer da última linha pode vir sem o padding; q.bytes tem o tamanho cheio.
                        q.bytes.clear()
                        q.bytes.put(plano.buffer)
                        q.carimbo = imagem.timestamp
                        quadro = q
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "erro quadro: $e")
                }
            }, main)
        }

    private fun redimensionar(w: Int, h: Int) {
        val vd = display ?: return
        if (w == largura && h == altura) return
        val novo = novoReader(w, h)
        vd.resize(w, h, resources.configuration.densityDpi)
        vd.surface = novo.surface
        reader?.close()
        reader = novo
        largura = w
        altura = h
        Log.i(TAG, "resize largura=$w altura=$h")
    }

    private fun capturar(nome: String?) {
        if (nome == null || !nome.matches(Regex("[A-Za-z0-9_-]+"))) {
            Log.e(TAG, "erro CAPTURAR nome invalido")
            return
        }
        val q = quadro ?: run { Log.e(TAG, "erro CAPTURAR nome=$nome sem quadro"); return }
        val pasta = getExternalFilesDir(null)
            ?: run { Log.e(TAG, "erro CAPTURAR nome=$nome sem armazenamento"); return }
        val comPadding = Bitmap.createBitmap(q.rowStride / q.pixelStride, q.altura, Bitmap.Config.ARGB_8888)
        q.bytes.rewind()
        comPadding.copyPixelsFromBuffer(q.bytes)
        val bitmap = Bitmap.createBitmap(comPadding, 0, 0, q.largura, q.altura)
        val gravou = File(pasta, "$nome.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        if (gravou) Log.i(TAG, "CAPTURAR ok nome=$nome largura=${q.largura} altura=${q.altura} carimbo=${q.carimbo}")
        else Log.e(TAG, "erro CAPTURAR nome=$nome compress falhou")
    }

    private fun criarPainel(contexto: Context, wm: WindowManager) {
        val view = View(contexto).apply {
            setBackgroundColor(Color.MAGENTA) // #FF00FF
            setOnTouchListener { _, e ->
                if (e.actionMasked == MotionEvent.ACTION_DOWN) {
                    Log.i(TAG, "toque no painel x=${e.rawX.toInt()} y=${e.rawY.toInt()} carimbo=${e.eventTime}")
                }
                true
            }
        }
        // x e y em pixels da tela inteira, o mesmo sistema do PNG.
        val params = WindowManager.LayoutParams(
            300, 300,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            fitInsetsTypes = 0
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        wm.addView(view, params)
        painel = view
        Log.i(TAG, "painel criado x=0 y=0 visivel=true")
    }

    private fun moverPainel(intent: Intent) {
        val view = painel ?: run { Log.e(TAG, "erro PAINEL sem painel"); return }
        val params = view.layoutParams as WindowManager.LayoutParams
        params.x = intent.getIntExtra("x", params.x)
        params.y = intent.getIntExtra("y", params.y)
        view.visibility = if (intent.getBooleanExtra("visivel", view.visibility == View.VISIBLE)) View.VISIBLE else View.GONE
        janelas!!.updateViewLayout(view, params)
        Log.i(TAG, "PAINEL ok x=${params.x} y=${params.y} visivel=${view.visibility == View.VISIBLE}")
    }

    override fun onDestroy() {
        if (receiverRegistrado) unregisterReceiver(receiver)
        painel?.let { janelas?.removeView(it) }
        display?.release()
        reader?.close()
        projection?.unregisterCallback(callback)
        projection?.stop()
        Log.i(TAG, "servico encerrado")
    }
}
