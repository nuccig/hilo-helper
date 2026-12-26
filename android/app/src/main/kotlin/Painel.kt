package io.github.nuccig.hilohelper

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Rect
import android.view.Gravity
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import io.github.nuccig.hilohelper.Textos.t

/** O que uma janela precisa para hospedar Compose fora de uma Activity. */
internal class DonoDaJanela : SavedStateRegistryOwner {
    private val ciclo = LifecycleRegistry(this)
    private val salvo = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = ciclo
    override val savedStateRegistry: SavedStateRegistry get() = salvo.savedStateRegistry

    init {
        salvo.performRestore(null)                       // antes de o ciclo andar
        ciclo.currentState = Lifecycle.State.RESUMED
    }

    fun destruir() {
        ciclo.currentState = Lifecycle.State.DESTROYED
    }
}

/**
 * Provisório: o estado em texto. A task 005 desenha o painel aprovado com este mesmo contrato.
 * Tudo na thread principal, menos a leitura de `arrastando`.
 */
class Painel(contexto: Context) {
    /** O painel mudou de lugar ou de tamanho: `retangulos` já dá o novo. */
    var aoMudar: () -> Unit = {}
    var aoFechar: () -> Unit = {}
    var aoRecomecar: () -> Unit = {}

    /** Enquanto a pessoa arrasta, o serviço não lê. */
    @Volatile
    var arrastando = false
        private set

    private var codigo by mutableStateOf("carregando")
    private var conselho by mutableStateOf<Conselho?>(null)

    private val janelas = contexto.getSystemService(WindowManager::class.java)
    internal val dono = DonoDaJanela()
    internal val view = ComposeView(contexto)
    private var area = emptyList<Rect>()
    private var fechado = false

    private val conferirArea = ViewTreeObserver.OnPreDrawListener {
        val nova = retangulos()
        if (nova != area) {
            area = nova
            aoMudar()
        }
        true
    }

    init {
        view.setViewTreeLifecycleOwner(dono)
        view.setViewTreeSavedStateRegistryOwner(dono)
        view.setContent { Conteudo() }
        view.viewTreeObserver.addOnPreDrawListener(conferirArea)
        // x e y em pixels da tela inteira, os mesmos do quadro capturado
        val folga = (72 * contexto.resources.displayMetrics.density).toInt()
        janelas.addView(view, WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = folga
            fitInsetsTypes = 0
        })
    }

    fun mostrar(conselho: Conselho) {
        this.conselho = conselho
    }

    fun estado(codigo: String) {
        this.codigo = codigo
        conselho = null
    }

    fun parou() = estado(PAROU)

    fun retangulos(): List<Rect> {
        if (fechado || !view.isAttachedToWindow || view.width == 0) return emptyList()
        val (x, y) = IntArray(2).also { view.getLocationOnScreen(it) }
        return listOf(Rect(x, y, x + view.width, y + view.height))
    }

    /** Força um quadro novo da captura numa tela parada. */
    fun redesenhar() = view.invalidate()

    fun fechar() {
        if (fechado) return
        fechado = true
        view.viewTreeObserver.removeOnPreDrawListener(conferirArea)
        janelas.removeViewImmediate(view)
        view.disposeComposition()
        dono.destruir()
    }

    @androidx.compose.runtime.Composable
    private fun Conteudo() {
        Column(Modifier.width(280.dp).background(Cores.papel, RoundedCornerShape(16.dp)).padding(12.dp)) {
            val c = conselho
            when {
                c != null -> Texto("${c.veredito} ${(c.confianca * 100).toInt()}%", 20, 26, peso = 800)
                codigo == PAROU -> {
                    Texto(t("android.parou.titulo"), 16, 21, peso = 800)
                    Texto(t("android.parou.ajuda"), 14, 19)
                    Botao(aoRecomecar) { Texto(t("android.parou.botao"), 16, 20, cor = Cores.papel, peso = 700) }
                }
                else -> {
                    Texto(t("estado.$codigo.titulo"), 16, 21, peso = 800)
                    Texto(t("estado.$codigo.ajuda"), 14, 19)
                }
            }
        }
    }

    private companion object {
        const val PAROU = "parou"
    }
}
