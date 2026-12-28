package io.github.nuccig.hilohelper

import android.content.res.AssetManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** A identidade da janela do PC e do site, como no protótipo aprovado (base.css). */
object Cores {
    val tinta = Color(0xFF231942)
    val fraco = Color(0xFF6A6385)
    val lilas = Color(0xFFE7E2F5)
    val roxo = Color(0xFF5B3FC0)
    val verde = Color(0xFF0A8045)
    val azul = Color(0xFF2459D6)
    val amarelo = Color(0xFFFFC23C)
    val sobreAmarelo = Color(0xFF3A2600)
    val papel = Color.White
    val sobreTinta = Color(0xFFD9D0F5)
}

/* As duas fontes são variáveis e não têm cirílico: o russo cai na fonte do sistema, no peso pedido. */
@OptIn(ExperimentalTextApi::class)
private fun familia(assets: AssetManager, arquivo: String, peso: Int, vararg eixos: FontVariation.Setting) = FontFamily(
    Font("fontes/$arquivo.ttf", assets, FontWeight(peso), FontStyle.Normal,
        FontVariation.Settings(FontVariation.weight(peso), *eixos)),
)

/* Com `menor`, a fonte encolhe de `tamanho` até ele para o texto caber na caixa dada. */
@Composable
private fun Escrito(texto: String, modifier: Modifier, estilo: TextStyle, tamanho: Int, linha: Int, linhas: Int, menor: Int?) =
    BasicText(
        texto, modifier, if (menor == null) estilo else estilo.copy(lineHeight = (linha.toFloat() / tamanho).em),
        maxLines = linhas, softWrap = linhas > 1,
        autoSize = menor?.let { TextAutoSize.StepBased(it.sp, tamanho.sp, 0.5.sp) },
    )

/** Atkinson: o texto corrido. */
@Composable
fun Texto(
    texto: String, tamanho: Int, linha: Int, modifier: Modifier = Modifier,
    cor: Color = Cores.tinta, peso: Int = 400, alinhamento: TextAlign = TextAlign.Start,
    linhas: Int = Int.MAX_VALUE, menor: Int? = null,
) {
    val assets = LocalContext.current.assets
    val fonte = remember(peso) { familia(assets, "atkinson", peso) }
    Escrito(texto, modifier, TextStyle(
        color = cor, fontSize = tamanho.sp, lineHeight = linha.sp, fontFamily = fonte,
        fontWeight = FontWeight(peso), textAlign = alinhamento,
    ), tamanho, linha, linhas, menor)
}

/** Anybody: títulos, a palavra da resposta e os botões grandes. `largura` é o eixo wdth. */
@OptIn(ExperimentalTextApi::class)
@Composable
fun Titulo(
    texto: String, tamanho: Int, linha: Int, modifier: Modifier = Modifier,
    cor: Color = Cores.tinta, peso: Int = 900, largura: Int = 100, alinhamento: TextAlign = TextAlign.Start,
    linhas: Int = Int.MAX_VALUE, menor: Int? = null,
) {
    val assets = LocalContext.current.assets
    val fonte = remember(peso, largura) { familia(assets, "anybody", peso, FontVariation.width(largura.toFloat())) }
    Escrito(texto, modifier, TextStyle(
        color = cor, fontSize = tamanho.sp, lineHeight = linha.sp, fontFamily = fonte,
        fontWeight = FontWeight(peso), textAlign = alinhamento,
    ), tamanho, linha, linhas, menor)
}

/** Área de toque de pelo menos 48 dp; cresce com o texto, nunca o corta. */
@Composable
fun Botao(
    aoTocar: () -> Unit, modifier: Modifier = Modifier, fundo: Color = Cores.roxo, altura: Dp = 48.dp,
    canto: Dp = 14.dp, borda: BorderStroke? = null, lado: Dp = 20.dp, conteudo: @Composable () -> Unit,
) {
    val forma = RoundedCornerShape(canto)
    Box(
        modifier.heightIn(min = altura).clip(forma).background(fundo)
            .then(if (borda != null) Modifier.border(borda, forma) else Modifier)
            .clickable(role = Role.Button, onClick = aoTocar).padding(horizontal = lado, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) { conteudo() }
}

/** Os traços do protótipo, numa caixa de 64 x 64. */
@Composable
fun Icone(traco: String, cor: Color, tamanho: Dp) {
    val caminho = remember(traco) { PathParser().parsePathString(traco).toPath() }
    Canvas(Modifier.size(tamanho)) {
        scale(size.width / 64f, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            drawPath(caminho, cor, style = Stroke(7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
