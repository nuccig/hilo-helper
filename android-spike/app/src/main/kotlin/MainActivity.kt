package io.github.nuccig.hilo.spike

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.FrameLayout

private const val NOTIFICACAO = 1
private const val SOBREPOSICAO = 2
private const val CAPTURA = 3

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val botao = Button(this).apply {
            text = "Start capture"
            setOnClickListener { pedirNotificacao() }
        }
        setContentView(FrameLayout(this).apply {
            addView(botao, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER))
        })
    }

    private fun pedirNotificacao() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), NOTIFICACAO)
        } else {
            pedirSobreposicao()
        }
    }

    // Uma recusa da notificação não impede a captura: segue para o próximo passo.
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        if (requestCode == NOTIFICACAO) pedirSobreposicao()
    }

    private fun pedirSobreposicao() {
        if (Settings.canDrawOverlays(this)) return pedirCaptura()
        val tela = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
        startActivityForResult(tela, SOBREPOSICAO)
    }

    private fun pedirCaptura() {
        val manager = getSystemService(MediaProjectionManager::class.java)
        val intent = if (Build.VERSION.SDK_INT >= 34) {
            manager.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
        } else {
            manager.createScreenCaptureIntent()
        }
        startActivityForResult(intent, CAPTURA)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        when (requestCode) {
            SOBREPOSICAO ->
                if (Settings.canDrawOverlays(this)) pedirCaptura()
                else Log.e(TAG, "erro sobreposicao negada")

            CAPTURA ->
                if (resultCode == RESULT_OK && data != null) {
                    startForegroundService(
                        Intent(this, CapturaService::class.java)
                            .putExtra("resultCode", resultCode)
                            .putExtra("data", data)
                    )
                    moveTaskToBack(true)
                } else {
                    Log.e(TAG, "erro captura negada")
                }
        }
    }
}
