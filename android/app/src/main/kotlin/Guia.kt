package io.github.nuccig.hilohelper

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.nuccig.hilohelper.Textos.t
import kotlin.math.min

/** A preferência "o guia já foi visto". */
internal const val GUIA_VISTO = "guia_visto"

/** Porte de `abre_ao_iniciar` (hol/painel.py): o guia para quem nunca o viu; as novidades para quem acabou de atualizar. */
internal fun abreAoIniciar(guiaVisto: Boolean, versaoVista: String?, versao: String, temNovidades: Boolean) = when {
    !guiaVisto -> "tutorial"
    versaoVista != versao && temNovidades -> "novidades"
    else -> ""
}

/**
 * Os três passos. No terceiro, um painel de exemplo numa janela da própria tela, que não pede permissão.
 * `RESULT_OK` é "Start playing": quem abriu é que pede a captura.
 */
class Guia : ComponentActivity() {
    internal var passo by mutableIntStateOf(1)
        private set
    internal var exemplo: Painel? = null
        private set
    private var treino by mutableStateOf(false)          // há painel para treinar
    private var dispensado = false                       // o X fechou o exemplo: só outra visita ao passo 3 o traz
    private var aVista = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        bordaABorda()
        Textos.iniciar(this)
        passo = savedInstanceState?.getInt(PASSO) ?: 1
        val pronto = intent.getBooleanExtra(PRONTO, false)
        setContent {
            BackHandler(passo > 1) { ir(passo - 1) }
            TelaGuia(
                passo, pronto, treino, aoFechar = ::finish,
                aoVoltar = { if (passo > 1) ir(passo - 1) else finish() },
                aoAvancar = { if (passo < PASSOS) ir(passo + 1) else concluir() },
                aoVerDemo = { startActivity(Intent(this, Demo::class.java)) },
            )
        }
    }

    override fun onStart() {
        super.onStart()
        aVista = true
        ajustar()
    }

    override fun onStop() {
        aVista = false
        ajustar()
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(PASSO, passo)
    }

    private fun ir(novo: Int) {
        passo = novo
        if (novo != PASSOS) dispensado = false
        ajustar()
    }

    private fun concluir() {
        aVista = false                                   // o exemplo sai antes de o pedido de captura entrar
        ajustar()
        setResult(RESULT_OK)
        finish()
    }

    /** O exemplo existe com o passo 3 na tela. Com o painel da leitura, treina-se nele: nunca dois. */
    private fun ajustar() {
        val real = CapturaService.ativo?.painel != null
        if (aVista && passo == PASSOS && !dispensado && !real) {
            if (exemplo == null) exemplo = Painel(this, WindowManager.LayoutParams.TYPE_APPLICATION).also { p ->
                p.aoFechar = {
                    // depois: este aviso sai do toque na própria janela que vai sumir
                    window.decorView.post { dispensado = true; ajustar() }
                }
                p.mostrar(EXEMPLO)
            }
        } else {
            exemplo?.fechar()
            exemplo = null
        }
        treino = exemplo != null || real
    }

    companion object {
        /** Extra: o app está pronto, e a demonstração pode abrir. */
        internal const val PRONTO = "pronto"
        private const val PASSO = "passo"
        private const val PASSOS = 3

        /** A resposta verde de exemplo: o clube de hol/referencias e a posição existem sem as cartas baixadas. */
        private val EXEMPLO = Conselho(
            pronto = true, lado = "ACIMA", veredito = "ACIMA", certeza = true, confianca = 1.0,
            leitura = Leitura(ok = true, dicas = listOf(
                Dica("clube", 115841, 1.0, Circulo(0.0, 0.0, 0.0)), Dica("posicao", "ST", 1.0, Circulo(0.0, 0.0, 0.0)),
            )),
            previsao = Previsao("ovr", 70, 1.0, 37, 37, 0, 0, emptyMap(), emptyList(), null),
        )
    }
}

@Composable
internal fun TelaGuia(
    passo: Int, pronto: Boolean, treino: Boolean, aoFechar: () -> Unit,
    aoVoltar: () -> Unit, aoAvancar: () -> Unit, aoVerDemo: () -> Unit,
) = key(passo) {                                         // cada passo começa do alto
    Tela(
        cabeca = {
            val titulo = when (passo) {
                1 -> "android.guia.comecar.titulo"
                2 -> "tutorial.jogar.titulo"
                else -> "android.guia.mover.titulo"
            }
            Titulo(t(titulo), 28, 33, Modifier.padding(bottom = 6.dp), cor = Color.White, largura = 112)
            if (passo == 2) Texto(t("tutorial.jogar.texto"), 15, 21, cor = Cores.sobreTinta)
        },
        pe = { Pe(passo, aoVoltar, aoAvancar) },
        titulo = t("menu.tutorial"), aoVoltar = aoFechar,
    ) {
        when (passo) {
            1 -> Comecar()
            2 -> {
                NasCores()
                if (pronto) Botao(aoVerDemo, fundo = Color.Transparent, lado = 0.dp) {
                    Texto(t("tutorial.ver_demo"), 16, 20, cor = Cores.roxo, peso = 700)
                }
            }
            else -> Mover(treino)
        }
    }
}

/** Voltar, os três pontos e Avançar. No passo 3 sobra embaixo a faixa do painel (`.a-sobre-painel` de base.css). */
@Composable
private fun Pe(passo: Int, aoVoltar: () -> Unit, aoAvancar: () -> Unit) = Column {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Botao(aoVoltar, Modifier.widthIn(min = 88.dp), fundo = Cores.papel, borda = BorderStroke(2.dp, Cores.lilas), lado = 12.dp) {
            Texto(t("tutorial.voltar"), 16, 20, cor = Cores.roxo, peso = 700, alinhamento = TextAlign.Center)
        }
        val onde = t("android.guia.passo", "n" to passo)
        Row(
            Modifier.weight(1f).semantics { contentDescription = onde },
            Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        ) {
            for (i in 1..3) Box(
                Modifier.size(if (i == passo) 24.dp else 8.dp, 8.dp)
                    .background(if (i == passo) Cores.roxo else Cores.lilas, RoundedCornerShape(4.dp)),
            )
        }
        Botao(aoAvancar, Modifier.widthIn(min = 88.dp), lado = 16.dp) {
            Texto(t(if (passo < 3) "tutorial.avancar" else "tutorial.concluir"), 16, 20,
                cor = Color.White, peso = 700, alinhamento = TextAlign.Center)
        }
    }
    // a conta de `Painel.inicial`: meia faixa e meio cartão acima da barra
    if (passo == 3) Spacer(Modifier.height((min(150f, LocalConfiguration.current.screenWidthDp * 0.365f) / 2 + 72).dp))
}

@Composable
private fun Item(numero: Int, conteudo: @Composable () -> Unit) = Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
    Titulo("$numero", 24, 26, Modifier.width(40.dp), cor = Cores.roxo, linhas = 1)
    Box(Modifier.weight(1f)) { conteudo() }
}

@Composable
private fun Comecar() {
    Item(1) {
        Column {
            Texto(t("android.guia.comecar.1"), 16, 21, peso = 800)
            Box(Modifier.padding(top = 8.dp).background(Cores.tinta, RoundedCornerShape(12.dp)).padding(horizontal = 22.dp, vertical = 8.dp)) {
                Titulo(t("android.comecar"), 16, 22, cor = Color.White)
            }
        }
    }
    Item(2) {
        Column {
            Texto(t("android.guia.comecar.2"), 16, 21, peso = 800)
            // o botão do pedido do Android
            Box(
                Modifier.padding(top = 8.dp).fillMaxWidth().background(Cores.lilas, RoundedCornerShape(16.dp)).padding(6.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(Modifier.background(Cores.roxo, RoundedCornerShape(11.dp)).padding(horizontal = 20.dp, vertical = 8.dp)) {
                    Texto(t("android.guia.comecar.2.botao"), 16, 20, cor = Color.White, peso = 700)
                }
            }
        }
    }
    Item(3) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f)) {
                Texto(t("android.guia.comecar.3"), 16, 21, peso = 800)
                Texto(t("android.guia.comecar.3.texto"), 14, 19, cor = Cores.fraco)
            }
            Celular()
        }
    }
}

private val CAMPO = Color(0xFF10231F)

/** O celular em miniatura, nas medidas de 1080 x 2400 do protótipo. Sem texto: nada a traduzir. */
@Composable
private fun Celular() = Canvas(Modifier.padding(end = 3.dp).size(82.dp, 183.dp)) {
    scale(size.width / 1080f, pivot = Offset.Zero) {
        fun caixa(cor: Color, x: Float, y: Float, l: Float, a: Float, canto: Float, traco: Float = 0f) =
            drawRoundRect(cor, Offset(x, y), Size(l, a), CornerRadius(canto), if (traco > 0) Stroke(traco) else Fill)
        caixa(CAMPO, 0f, 0f, 1080f, 2400f, 140f)
        caixa(Cores.tinta, -20f, -20f, 1120f, 2440f, 160f, traco = 40f)
        caixa(Color(0xFFE9E4D4), 325f, 760f, 430f, 635f, 130f)
        drawCircle(Color(0xFFB9B19A), 60f, Offset(540f, 1020f))
        caixa(Color(0xFFB9B19A), 450f, 1090f, 180f, 90f, 60f)
        for (y in listOf(885f, 1055f, 1225f)) drawCircle(Cores.sobreTinta, 55f, Offset(950f, y), style = Stroke(12f))
        for (x in listOf(40f, 555f)) caixa(Color(0xFF6A9088), x, 1710f, 485f, 230f, 40f, traco = 10f)
        caixa(Color.White, 40f, 1970f, 1000f, 330f, 60f)
        caixa(Cores.verde, 40f, 1970f, 1000f, 260f, 60f)
    }
}

@Composable
private fun NasCores() {
    CorDoPainel("ACIMA", Cores.verde, Color.White) { Traco(SETA, Color.White, 44.dp, 7f) }
    CorDoPainel("ABAIXO", Cores.azul, Color.White) { Traco(SETA, Color.White, 44.dp, 7f, Modifier.rotate(180f)) }
    CorDoPainel("PULAR", Cores.amarelo, Cores.sobreAmarelo) { Traco(PULO, Cores.sobreAmarelo, 44.dp, 9f, cheio = false) }
    Texto(t("tutorial.jogar.chance"), 14, 19, Modifier.padding(top = 4.dp, bottom = 4.dp), cor = Cores.fraco)
}

@Composable
private fun CorDoPainel(veredito: String, fundo: Color, sobre: Color, icone: @Composable () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(bottom = 8.dp).background(fundo, RoundedCornerShape(20.dp)).padding(horizontal = 16.dp, vertical = 14.dp),
    Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
) {
    icone()
    Column(Modifier.weight(1f)) {
        Titulo(t("palavra.$veredito"), 32, 36, cor = sobre, largura = 115, linhas = 1, menor = 18)
        Texto(t("tutorial.jogar.$veredito"), 15, 21, cor = sobre)
    }
}

@Composable
private fun Mover(treino: Boolean) {
    Gesto("android.guia.encolher.titulo", "android.guia.encolher.texto") {
        fun barra(cor: Color, altura: Dp) = drawRoundRect(cor, Offset(10.dp.toPx(), 14.dp.toPx()), Size(56.dp.toPx(), altura.toPx()), CornerRadius(7.dp.toPx()))
        barra(Color.White, 24.dp)
        barra(Cores.verde, 16.dp)
        ponto(38.dp, 54.dp)
    }
    Gesto("android.guia.arrastar.titulo", "android.guia.arrastar.texto") {
        drawLine(Color.White, Offset(17.dp.toPx(), 52.dp.toPx()), Offset(49.dp.toPx(), 32.dp.toPx()), 3.dp.toPx(),
            StrokeCap.Butt, PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 3.dp.toPx())))
        ponto(57.dp, 19.dp)
    }
    Gesto("android.guia.parar.titulo", "android.guia.parar.texto") {
        ponto(38.dp, 16.dp)
        val x = 38.dp.toPx()
        val y = 48.dp.toPx()
        drawCircle(Cores.tinta.copy(alpha = 0.5f), 19.dp.toPx(), Offset(x, y))
        drawCircle(Cores.tinta, 14.dp.toPx(), Offset(x, y))
        drawCircle(Color.White, 13.dp.toPx(), Offset(x, y), style = Stroke(2.dp.toPx()))
        val m = 5.dp.toPx()
        drawLine(Color.White, Offset(x - m, y - m), Offset(x + m, y + m), 3.dp.toPx())
        drawLine(Color.White, Offset(x + m, y - m), Offset(x - m, y + m), 3.dp.toPx())
    }
    if (treino) Texto(t("android.guia.treinar"), 14, 19, Modifier.padding(top = 4.dp), cor = Cores.fraco)
}

/** O ponto do painel encolhido, nos desenhos dos gestos. */
private fun DrawScope.ponto(x: Dp, y: Dp) {
    val centro = Offset(x.toPx(), y.toPx())
    drawCircle(Color.White, 9.dp.toPx(), centro)
    drawCircle(Cores.verde, 7.dp.toPx(), centro)
}

@Composable
private fun Gesto(titulo: String, texto: String, desenho: DrawScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(76.dp, 68.dp).background(CAMPO, RoundedCornerShape(14.dp)), desenho)
        Column(Modifier.weight(1f)) {
            Texto(t(titulo), 16, 21, peso = 800)
            Texto(t(texto), 14, 19, cor = Cores.fraco)
        }
    }
    Divisor()
}
