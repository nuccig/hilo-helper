package io.github.nuccig.hilohelper

import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts

/** Tela transparente: pede a captura ao Android e liga o serviço. Serve ao menu, ao "Start again" e à demonstração. */
class PedirCaptura : ComponentActivity() {
    private var dona = false

    private val pedido = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val dados = r.data
        if (r.resultCode == RESULT_OK && dados != null) CapturaService.iniciar(this, r.resultCode, dados)
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return               // o pedido já está na tela: o resultado chega aqui
        if (pedindo || CapturaService.lendo) {               // toque duplo, ou já está lendo
            if (!pedindo) CapturaService.ativo?.painel?.abrir()
            finish()
            return
        }
        pedindo = true
        dona = true
        val projecao = getSystemService(MediaProjectionManager::class.java)
        // tela inteira: com "um app só" o painel não entraria no quadro
        pedido.launch(
            if (Build.VERSION.SDK_INT >= 34) projecao.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
            else projecao.createScreenCaptureIntent()
        )
    }

    override fun onDestroy() {
        if (dona) pedindo = false
        super.onDestroy()
    }

    private companion object {
        var pedindo = false
    }
}
