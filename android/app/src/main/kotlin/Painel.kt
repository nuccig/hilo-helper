package io.github.nuccig.hilohelper

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowInsets
import android.view.WindowManager
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import io.github.nuccig.hilohelper.Textos.t
import java.io.File
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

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

/** O painel flutuante aprovado na #21. Tudo na thread principal, menos a leitura de `arrastando`.
 *  `tipo`: sobre os outros apps; o exemplo do guia usa uma janela da própria tela, com o contexto dela. */
class Painel(private val contexto: Context, private val tipo: Int = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY) {
    /** O painel mudou de lugar ou de tamanho: `retangulos` já dá o novo. */
    var aoMudar: () -> Unit = {}
    var aoFechar: () -> Unit = {}
    var aoRecomecar: () -> Unit = {}
    var aoVerEstatisticas: () -> Unit = {}

    /** Enquanto a pessoa arrasta, o serviço não lê. */
    @Volatile
    var arrastando = false
        private set

    private var codigo by mutableStateOf("carregando")
    private var conselho by mutableStateOf<Conselho?>(null)

    /** A run que acabou de terminar, até a próxima resposta. */
    internal var resumo by mutableStateOf<Fim?>(null)
        private set
    private var aberto by mutableStateOf(true)
    private var larguraDp by mutableIntStateOf(0)

    private val janelas = contexto.getSystemService(WindowManager::class.java)
    private val densidade = contexto.resources.displayMetrics.density
    internal val dono = DonoDaJanela()
    internal val view = ComposeView(contexto)
    internal var alvo: View? = null                      // o X, só durante o arraste
        private set
    private var area = emptyList<Rect>()
    private var fechado = false

    private var tela = Rect()
    private var escolhido: Pair<Int, Int>? = null        // o centro que a pessoa escolheu; nulo: o lugar inicial

    private var dedo = MotionEvent.INVALID_POINTER_ID
    private var toqueX = 0f
    private var toqueY = 0f
    private var partida = 0 to 0

    private val parametros = janela(WindowManager.LayoutParams.WRAP_CONTENT)

    private val conferirArea = ViewTreeObserver.OnPreDrawListener {
        if (janelas.maximumWindowMetrics.bounds != tela) posicionar()          // a tela girou
        conferir()
        true
    }

    init {
        posicionar()
        view.setViewTreeLifecycleOwner(dono)
        view.setViewTreeSavedStateRegistryOwner(dono)
        view.setContent {
            ConteudoDoPainel(conselho, codigo, aberto, larguraDp, { aoRecomecar() }, ::alternar, resumo) { aoVerEstatisticas() }
        }
        view.viewTreeObserver.addOnPreDrawListener(conferirArea)
        // perto da borda, sem isto o gesto de voltar do Android toma o arraste
        view.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            v.systemGestureExclusionRects = listOf(Rect(0, 0, v.width, v.height))
        }
        // só chega aqui o toque que o Compose não usou: o botão do cartão fica com o dele
        view.setOnTouchListener { _, e -> tocar(e) }
        janelas.addView(view, parametros)
    }

    fun mostrar(conselho: Conselho) {
        this.conselho = conselho
        resumo = null
    }

    fun estado(codigo: String) {
        this.codigo = codigo
        conselho = null
        if (codigo !in SEGURA_RESUMO) resumo = null
    }

    fun fim(f: Fim) {
        resumo = f
        conselho = null
    }

    fun abrir() {
        if (!aberto) alternar()
    }

    fun parou() {
        aberto = true                                    // "Start again" tem de estar à vista
        posicionar()
        estado(PAROU)
    }

    /** O cartão com a sombra e, quando visível, o X. Pixels da tela inteira, os mesmos do quadro capturado. */
    fun retangulos(): List<Rect> {
        if (fechado || !view.isAttachedToWindow || view.width == 0) return emptyList()
        // a conta do WindowManager, e não getLocationOnScreen: este só muda depois da próxima passada
        return listOfNotNull(lugar(view.width, view.height, parametros), alvo?.let {
            val p = it.layoutParams as WindowManager.LayoutParams
            lugar(p.width, p.height, p)
        })
    }

    private fun lugar(w: Int, h: Int, p: WindowManager.LayoutParams): Rect {
        val x = ((tela.width() - w) / 2 + p.x).coerceIn(0, max(0, tela.width() - w))
        val y = ((tela.height() - h) / 2 + p.y).coerceIn(0, max(0, tela.height() - h))
        return Rect(x, y, x + w, y + h)
    }

    /** Força um quadro novo da captura numa tela parada. */
    fun redesenhar() = view.invalidate()

    fun fechar() {
        if (fechado) return
        fechado = true
        soltar()
        view.viewTreeObserver.removeOnPreDrawListener(conferirArea)
        janelas.removeViewImmediate(view)
        view.disposeComposition()
        dono.destruir()
    }

    private fun conferir() {
        if (fechado) return
        val nova = retangulos()
        if (nova != area) {
            area = nova
            aoMudar()
        }
    }

    /* Com gravidade no centro, x e y são a distância do centro da tela: o cartão que cresce fica no lugar. */
    private fun janela(lado: Int) = WindowManager.LayoutParams(
        lado, lado, tipo,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.CENTER
        fitInsetsTypes = 0
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
    }

    /** Centro da faixa livre: 150 dp (menos nas telas estreitas) acima da barra do sistema, ou de 24 dp. */
    private fun inicial(): Pair<Int, Int> {
        val barra = janelas.maximumWindowMetrics.windowInsets
            .getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars()).bottom
        val faixa = min(150 * densidade, tela.width() * 0.365f)
        return tela.width() / 2 to (tela.height() - max(barra.toFloat(), 24 * densidade) - faixa / 2).roundToInt()
    }

    private fun posicionar() {
        tela = janelas.maximumWindowMetrics.bounds
        larguraDp = (tela.width() / densidade).toInt()
        val (x, y) = escolhido ?: inicial()
        /* Numa janela WRAP_CONTENT o Android primeiro oferece só 320 dp, e o cartão aceita ficar apertado:
           a largura do cartão aberto vai explícita. */
        parametros.width = if (aberto) ((larguraDoCartao(larguraDp).dp + SOMBRA * 2).value * densidade).roundToInt()
            else WindowManager.LayoutParams.WRAP_CONTENT
        parametros.x = x - tela.width() / 2
        parametros.y = y - tela.height() / 2
        if (view.isAttachedToWindow) janelas.updateViewLayout(view, parametros)
    }

    private fun alternar() {
        aberto = !aberto
        posicionar()
    }

    private fun tocar(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                dedo = e.getPointerId(0)
                toqueX = e.rawX
                toqueY = e.rawY
                val agora = lugar(view.width, view.height, parametros)
                partida = agora.centerX() to agora.centerY()
            }
            MotionEvent.ACTION_MOVE -> {
                val i = e.findPointerIndex(dedo)
                if (i >= 0) mover(e.getRawX(i), e.getRawY(i))
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val i = e.actionIndex
                if (e.getPointerId(i) != dedo) return true             // um segundo dedo não conta
                dedo = MotionEvent.INVALID_POINTER_ID
                if (!arrastando) alternar() else {
                    val fechar = noAlvo(e.getRawX(i), e.getRawY(i))
                    soltar()
                    if (fechar) aoFechar()
                }
            }
            MotionEvent.ACTION_CANCEL -> soltar()
        }
        return true
    }

    private fun mover(x: Float, y: Float) {
        val dx = x - toqueX
        val dy = y - toqueY
        if (!arrastando) {
            if (hypot(dx, dy) < 8 * densidade) return                  // menos que isto é toque
            arrastando = true
            mostrarAlvo()
        }
        // entre as barras: por baixo delas o toque não chega à janela
        val barras = janelas.maximumWindowMetrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars())
        val meiaL = view.width / 2
        val meiaA = view.height / 2
        escolhido = (partida.first + dx.roundToInt()).coerceIn(meiaL, max(meiaL, tela.width() - meiaL)) to
            (partida.second + dy.roundToInt()).coerceIn(barras.top + meiaA, max(barras.top + meiaA, tela.height() - barras.bottom - meiaA))
        posicionar()
        (alvo as Alvo).sobre = noAlvo(x, y)
        conferir()
    }

    private fun alturaDoAlvo() = (tela.height() * 0.72f).roundToInt()

    private fun noAlvo(x: Float, y: Float) = hypot(x - tela.width() / 2f, y - alturaDoAlvo()) < 56 * densidade

    private fun mostrarAlvo() {
        val novo = Alvo(contexto)
        // o anel de 12 dp em volta dos 64 dp, na escala 1,2 de quando o dedo está em cima
        /* Sem FLAG_NOT_TOUCHABLE: o Android 12+ deixaria o X translúcido. O gesto em curso continua com o
           painel, e a janela só existe durante o arraste. */
        val p = janela(ceil(88 * 1.2f * densidade).toInt())
        p.y = alturaDoAlvo() - tela.height() / 2
        p.windowAnimations = 0
        janelas.addView(novo, p)
        alvo = novo
    }

    /** Fim do arraste. A área nova vai ao serviço antes de ele voltar a ler. */
    private fun soltar() {
        dedo = MotionEvent.INVALID_POINTER_ID
        alvo?.let { janelas.removeViewImmediate(it) }
        alvo = null
        conferir()
        arrastando = false
    }

    private companion object {
        const val PAROU = "parou"

        /** O `SEGURA_RESUMO` de hol/painel.py: estados que não apagam o resumo. */
        val SEGURA_RESUMO = setOf("procurando", "sem_pergunta", "lendo_dicas", "revelando", "sem_numero")
    }
}

/** O X: círculo de 64 dp com anel, vermelho e maior quando o dedo está em cima. */
private class Alvo(contexto: Context) : View(contexto) {
    var sobre = false
        set(v) {
            if (v != field) invalidate()
            field = v
        }
    private val tinta = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        val dp = resources.displayMetrics.density
        val x = width / 2f
        val y = height / 2f
        if (sobre) canvas.scale(1.2f, 1.2f, x, y)
        fun circulo(raio: Float, cor: Int, traco: Float = 0f) {
            tinta.style = if (traco > 0) Paint.Style.STROKE else Paint.Style.FILL
            tinta.strokeWidth = traco * dp
            tinta.color = cor
            canvas.drawCircle(x, y, raio * dp, tinta)
        }
        circulo(44f, Cores.tinta.copy(alpha = 0.5f).toArgb())
        circulo(32f, (if (sobre) Color(0xFFC0262D) else Cores.tinta).toArgb())
        circulo(31f, Cores.papel.toArgb(), traco = 2f)
        tinta.strokeWidth = 4 * dp
        tinta.strokeCap = Paint.Cap.ROUND
        val m = 28f * 18 / 64 * dp                       // o traço de 14 a 50 numa caixa de 64, em 28 dp
        canvas.drawLine(x - m, y - m, x + m, y + m, tinta)
        canvas.drawLine(x + m, y - m, x - m, y + m, tinta)
    }
}

/* ------------------------------------------------------------------ desenho */

internal const val SETA = "M32 8 56 34H42v22H22V34H8z"
internal const val PULO = "M8 14 30 32 8 50M32 14 54 32 32 50"
private const val ESTRELA = "M32 4l8 18 20 2-15 14 4 20-17-10-17 10 4-20L4 24l20-2z"
private val PASTA_CAMPO = mapOf("tipo" to "tipos", "clube" to "clubes", "liga" to "ligas", "nacao" to "nacoes")

private data class Pintura(val fundo: Color, val sobre: Color)

private val LILAS = Pintura(Cores.lilas, Cores.tinta)
private val FIM = Pintura(Color(0xFF3B2A78), Cores.papel)
private val FIM_BOM = Pintura(Color(0xFF6B2BE0), Cores.papel)

/** Recorde novo ou 50 acertos: o roxo vivo, com a estrela. */
private fun bom(f: Fim) = f.novoRecorde || f.sequencia >= MARCO

private fun pintura(f: Fim) = if (bom(f)) FIM_BOM else FIM

private fun numeros(f: Fim) = listOf(
    t("fim.sequencia") to f.sequencia.toString(), t("fim.pontos") to milhar(f.pontos),
    t("fim.recorde_atual") to (f.recorde?.toString() ?: "-"),
)

private fun pintura(veredito: String?) = when (veredito) {
    "ACIMA" -> Pintura(Cores.verde, Cores.papel)
    "ABAIXO" -> Pintura(Cores.azul, Cores.papel)
    "PULAR" -> Pintura(Cores.amarelo, Cores.sobreAmarelo)
    else -> LILAS
}

/** Sem pulos, "Pular" não é uma opção: a palavra vira o lado, com interrogação. */
private fun arriscar(c: Conselho) = c.veredito == "PULAR" && c.leitura?.pulos == 0

private fun palavra(c: Conselho) =
    if (arriscar(c)) t("palavra.duvida", "lado" to t("palavra.${c.lado}")) else t("palavra.${c.veredito}")

/** Tudo o que a janela mostra: o cartão com a folga da sombra, ou o ponto. */
@Composable
internal fun ConteudoDoPainel(
    conselho: Conselho?, codigo: String, aberto: Boolean, larguraDp: Int,
    aoRecomecar: () -> Unit, aoAlternar: () -> Unit,
    fim: Fim? = null, aoVerEstatisticas: () -> Unit = {},
) {
    // a faixa livre é fixa: a fonte grande do sistema não entra aqui
    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1f)) {
        val nome = t(if (aberto) "android.painel.encolher" else "android.painel.abrir")
        val anuncio = when {
            conselho != null -> "${palavra(conselho)}. ${explicar(conselho)}"
            fim != null -> (listOf(tituloFim(fim), fraseFim(fim)) + numeros(fim).map { (nome, valor) -> "$nome: $valor" })
                .filter { it.isNotEmpty() }.joinToString("\n")
            codigo == "parou" -> "${t("android.parou.titulo")}. ${t("android.parou.ajuda")}"
            else -> "${t("estado.$codigo.titulo")}. ${t("estado.$codigo.ajuda")}"
        }
        Box(Modifier.semantics {
            role = Role.Button
            contentDescription = nome
            onClick { aoAlternar(); true }
        }) {
            Box(Modifier.semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = anuncio
            }) {
                val estreito = larguraDp < 390
                when {
                    !aberto -> Ponto((if (conselho == null && fim != null) pintura(fim) else pintura(conselho?.veredito)).fundo)
                    conselho != null -> CartaoResposta(conselho, larguraDp, estreito)
                    fim != null -> CartaoFim(fim, larguraDp, estreito, aoVerEstatisticas)
                    codigo == "parou" -> CartaoParado(larguraDp, estreito, aoRecomecar)
                    else -> CartaoEspera(codigo, larguraDp, estreito)
                }
            }
        }
    }
}

@Composable
private fun CartaoResposta(c: Conselho, larguraDp: Int, estreito: Boolean) {
    val cores = pintura(c.veredito)
    val palpite = c.veredito == "PULAR"                  // só o palpite tem chance; os outros dois são unânimes
    Cartao(cores, larguraDp, estreito, folha = if (estreito) 40.dp else 42.dp, topo = {
        when {
            arriscar(c) || !palpite -> Traco(SETA, cores.sobre, 36.dp, 7f, Modifier.rotate(if (c.lado == "ACIMA") 0f else 180f))
            else -> Traco(PULO, cores.sobre, 36.dp, 9f, cheio = false)
        }
        Titulo(palavra(c), 36, 40, Modifier.weight(1f), cores.sobre, largura = if (palpite) 100 else 115, linhas = 1, menor = 16)
        if (palpite) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Traco(SETA, cores.sobre, 20.dp, 7f, Modifier.rotate(if (c.lado == "ACIMA") 0f else 180f))
            Titulo("${(c.confianca * 100).roundToInt()}%", 26, 30, cor = cores.sobre, peso = 800, linhas = 1)
        }
    }, frase = explicar(c)) {
        for (d in c.leitura!!.dicas) Disco(d, ignorada = d.campo in c.previsao!!.ignoradas)
    }
}

@Composable
private fun CartaoEspera(codigo: String, larguraDp: Int, estreito: Boolean) =
    Cartao(LILAS, larguraDp, estreito, folha = if (estreito) 40.dp else 42.dp, topo = {
        Pontos()
        Titulo(t("estado.$codigo.titulo"), 25, 40, Modifier.weight(1f), linhas = 1, menor = 14)
    }, frase = t("estado.$codigo.ajuda")) {
        repeat(3) { Box(Modifier.size(30.dp).background(Color(0xFFEFECF8), CircleShape)) }
    }

@Composable
private fun CartaoParado(larguraDp: Int, estreito: Boolean, aoRecomecar: () -> Unit) =
    Cartao(LILAS, larguraDp, estreito, folha = 58.dp, frasePequena = true, topo = {
        Canvas36 { drawRoundRect(Cores.tinta, Offset(14f, 14f), Size(36f, 36f), CornerRadius(8f)) }
        Titulo(t("android.parou.titulo"), 25, 40, Modifier.weight(1f), linhas = 1, menor = 14)
    }, frase = t("android.parou.ajuda")) {
        Botao(aoRecomecar, lado = 22.dp) {
            Texto(t("android.parou.botao"), 16, 18, cor = Cores.papel, peso = 700, alinhamento = TextAlign.Center, linhas = 1)
        }
    }

/** A anatomia do protótipo: ícone e palavra, a frase, e a folha branca com os discos e o selo. */
@Composable
private fun Cartao(
    cores: Pintura, larguraDp: Int, estreito: Boolean, folha: Dp,
    topo: @Composable RowScope.() -> Unit, frase: String, frasePequena: Boolean = false,
    rodape: @Composable RowScope.() -> Unit,
) {
    Moldura(cores, larguraDp) {
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = if (estreito) 7.dp else 11.dp, bottom = if (estreito) 3.dp else 5.dp)) {
            Row(Modifier.height(40.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically, topo)
            /* Duas linhas, como no protótipo; a frase maior cresce um pouco e depois reduz a letra. O mínimo de 37 dp
               é porque duas linhas medem 1 px a mais que 36: uma e duas linhas têm de dar o mesmo cartão, senão
               cada troca de resposta muda a área apagada. */
            val altura = when {
                frasePequena -> Modifier.height(18.dp)
                estreito -> Modifier.height(36.dp)
                else -> Modifier.heightIn(min = 37.dp, max = 44.dp)
            }
            Box(Modifier.padding(top = 2.dp).fillMaxWidth().then(altura), contentAlignment = Alignment.CenterStart) {
                Texto(frase, 14, 18, cor = cores.sobre, peso = 700, menor = 8)
            }
        }
        Row(
            Modifier.fillMaxWidth().height(folha)
                .background(Cores.papel, RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)).padding(horizontal = 14.dp),
            Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
        ) {
            rodape()
            Spacer(Modifier.weight(1f))
            Selinho(Cores.fraco)
        }
    }
}

@Composable
private fun Moldura(cores: Pintura, larguraDp: Int, conteudo: @Composable ColumnScope.() -> Unit) {
    val forma = RoundedCornerShape(22.dp)
    Column(
        Modifier.padding(SOMBRA).width(larguraDoCartao(larguraDp).dp).testTag("cartao")
            .shadow(SOMBRA, forma).clip(forma).background(cores.fundo),
        content = conteudo,
    )
}

/** O "experimental" do cartão. */
@Composable
private fun Selinho(cor: Color) =
    Box(Modifier.border(1.dp, cor, RoundedCornerShape(9.dp)).padding(horizontal = 8.dp, vertical = 1.dp)) {
        Texto(t("selo.experimental"), 11, 16, cor = cor, linhas = 1)
    }

/** O fim de run (`.fim` de base.css): o título, a frase com o selo e, na folha, os três números e as estatísticas. */
@Composable
private fun CartaoFim(f: Fim, larguraDp: Int, estreito: Boolean, aoVerEstatisticas: () -> Unit) {
    val cores = pintura(f)
    Moldura(cores, larguraDp) {
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 6.dp)) {
            Row(Modifier.height(40.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                if (bom(f)) Traco(ESTRELA, Cores.amarelo, 36.dp, 0f, Modifier.testTag("estrela"))
                Titulo(tituloFim(f), 25, 40, Modifier.weight(1f), cores.sobre, linhas = 1, menor = 14)
            }
            Row(
                Modifier.padding(top = if (estreito) 2.dp else 4.dp).height(18.dp),
                Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    Texto(fraseFim(f), 14, 18, cor = cores.sobre, peso = 700, linhas = 1, menor = 8)
                }
                Selinho(cores.sobre)
            }
        }
        Row(
            Modifier.fillMaxWidth().height(if (estreito) 54.dp else 62.dp)
                .background(Cores.papel, RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)).padding(horizontal = 14.dp),
            Arrangement.SpaceBetween, Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(if (estreito) 8.dp else 14.dp)) {
                for ((nome, valor) in numeros(f)) {
                    Column(Modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
                        Titulo(valor, 21, 26, peso = 800, linhas = 1)
                        Texto(nome, 12, 16, cor = Cores.fraco, linhas = 1)
                    }
                }
            }
            Row(
                // só do tamanho do texto: no resto da folha o toque encolhe e o dedo arrasta
                Modifier.padding(start = 6.dp).weight(1f, fill = false).heightIn(min = 48.dp).testTag("atalho")
                    .clickable(role = Role.Button, onClick = aoVerEstatisticas),
                Arrangement.spacedBy(2.dp, Alignment.End), Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f, fill = false)) {
                    Texto(t("menu.estatisticas"), 14, 17, cor = Cores.roxo, peso = 700, alinhamento = TextAlign.End, linhas = 2, menor = 10)
                }
                Icone(IR, Cores.roxo, 14.dp)
            }
        }
    }
}

private fun larguraDoCartao(larguraDp: Int) = min(larguraDp - 24, 388)

private val SOMBRA = 8.dp                                // o que a janela tem de folga: pouco, porque ali o toque não passa

@Composable
private fun Ponto(cor: Color) = Box(Modifier.size(48.dp).testTag("ponto"), contentAlignment = Alignment.Center) {
    Box(Modifier.size(30.dp).shadow(6.dp, CircleShape).background(Cores.papel, CircleShape).padding(3.dp).background(cor, CircleShape))
}

/** Os três pontos da espera. Parados quando o sistema desliga as animações. */
@Composable
private fun Pontos() {
    val contexto = LocalContext.current
    val anima = remember { Settings.Global.getFloat(contexto.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }
    Row(Modifier.width(36.dp), Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
        repeat(3) { i ->
            val salto = if (!anima) null else rememberInfiniteTransition("pontos").animateFloat(
                0f, 0f, infiniteRepeatable(keyframes {
                    durationMillis = 1200
                    -7f at 360
                    0f at 720
                }, initialStartOffset = StartOffset(150 * i)), "salto",
            )
            Box(Modifier.graphicsLayer { translationY = (salto?.value ?: 0f) * density }
                .size(8.dp).background(Color(0xFF7A5CD6), CircleShape))
        }
    }
}

@Composable
private fun Canvas36(desenho: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) =
    androidx.compose.foundation.Canvas(Modifier.size(36.dp)) { scale(size.width / 64f, pivot = Offset.Zero, block = desenho) }

/** Os ícones do protótipo, numa caixa de 64 x 64: cheios e com traço (`Icone` de Estilo.kt só traça). */
@Composable
internal fun Traco(traco: String, cor: Color, tamanho: Dp, grossura: Float, modifier: Modifier = Modifier, cheio: Boolean = true) {
    val caminho = remember(traco) { PathParser().parsePathString(traco).toPath() }
    androidx.compose.foundation.Canvas(modifier.size(tamanho)) {
        scale(size.width / 64f, pivot = Offset.Zero) {
            if (cheio) drawPath(caminho, cor)
            drawPath(caminho, cor, style = Stroke(grossura, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** `_disco` de hol/painel.py: o logo num círculo escuro; a posição em letras; "?" no que não foi reconhecido. */
@Composable
private fun Disco(d: Dica, ignorada: Boolean) {
    val contexto = LocalContext.current
    val conhecida = d.campo != "desconhecida"
    val logo = remember(d.campo, d.valor) { PASTA_CAMPO[d.campo]?.let { lerLogo(contexto, "$it/${d.valor}.png") } }
    val fundo = when {
        !conhecida -> Color(0xFFEFECF8)
        logo?.second == true -> Color(0xFFCDC2EE)        // logo escuro (ex.: Premier League) some no disco escuro
        else -> Cores.tinta
    }
    Box(Modifier.alpha(if (ignorada) 0.35f else 1f).size(30.dp).background(fundo, CircleShape), contentAlignment = Alignment.Center) {
        if (logo != null) {
            Image(logo.first, null, Modifier.size(30.dp * if (d.campo == "tipo") 0.70f else 0.62f),
                contentScale = ContentScale.Fit, filterQuality = FilterQuality.Medium)
        }
        if (!conhecida) Titulo("?", 12, 14, cor = Cores.fraco, peso = 800, linhas = 1)
        else if (d.campo == "posicao") Titulo("${d.valor}", 12, 14, cor = Cores.papel, peso = 800, linhas = 1)
    }
}

/** A referência do app antes da imagem da base. O segundo valor diz se o logo é escuro. */
private fun lerLogo(contexto: Context, nome: String) = run {
    val bytes = runCatching { contexto.assets.open(nome).use { it.readBytes() } }.getOrNull()
        ?: File(contexto.filesDir, "dados/assets/$nome").takeIf { it.isFile }?.readBytes()
    bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }?.let { img ->
        val pixels = IntArray(img.width * img.height)
        img.getPixels(pixels, 0, img.width, 0, 0, img.width, img.height)
        // a mediana do canal mais forte, só no que é opaco
        val fortes = pixels.filter { it ushr 24 > 128 }.map { maxOf(it shr 16 and 255, it shr 8 and 255, it and 255) }.sorted()
        img.asImageBitmap() to (fortes.isNotEmpty() && fortes[fortes.size / 2] < 90)
    }
}
