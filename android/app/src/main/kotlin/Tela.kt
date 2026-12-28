package io.github.nuccig.hilohelper

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.nuccig.hilohelper.Textos.t

/* A moldura comum das telas do app. */

const val CERTO = "M12 34 26 48 52 18"
const val IR = "M24 14 42 32 24 50"
private const val VOLTA = "M54 32H12M30 12 10 32 30 52"

/** Barras do sistema transparentes: ícones claros sobre a tinta em cima, escuros sobre a folha embaixo. */
fun ComponentActivity.bordaABorda() = enableEdgeToEdge(
    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
    SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
)

/** A anatomia do painel em tela cheia: tinta em cima, folha branca embaixo. Tudo rola; o pé fica.
 *  Com `aoVoltar`, a barra de voltar com o `titulo` toma o lugar do selo. */
@Composable
fun Tela(
    cabeca: @Composable ColumnScope.() -> Unit, pe: (@Composable () -> Unit)?,
    titulo: String = "", aoVoltar: (() -> Unit)? = null, folha: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Cores.papel)) {
        Spacer(Modifier.fillMaxWidth().background(Cores.tinta).windowInsetsTopHeight(WindowInsets.statusBars))
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            Column(
                Modifier.fillMaxWidth().background(Cores.tinta)
                    .padding(start = 20.dp, top = if (aoVoltar == null) 6.dp else 0.dp, end = 20.dp, bottom = 18.dp),
            ) {
                if (aoVoltar == null) Selo() else Barra(titulo, aoVoltar)
                cabeca()
            }
            Box(Modifier.fillMaxWidth().background(Cores.tinta)) {
                Column(
                    Modifier.fillMaxWidth().background(Cores.papel, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                        .padding(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 8.dp),
                    content = folha,
                )
            }
        }
        if (pe != null) Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) { pe() }
        Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
    }
}

/** `.a-barra`: o botão avança 12 dp para a margem. */
@Composable
private fun Barra(titulo: String, aoVoltar: () -> Unit) {
    val nome = t("tutorial.voltar")
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).offset(x = (-12).dp),
        Arrangement.spacedBy(4.dp), Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(48.dp).clickable(role = Role.Button, onClick = aoVoltar).semantics { contentDescription = nome },
            contentAlignment = Alignment.Center,
        ) { Icone(VOLTA, Color.White, 24.dp) }
        // uma linha que encolhe: "Einrichtungsanleitung" quebraria no meio a 360 dp
        Titulo(titulo, 20, 26, Modifier.weight(1f), cor = Color.White, largura = 115, linhas = 1, menor = 14)
    }
}

@Composable
private fun Selo() {
    Box(
        Modifier.padding(bottom = 10.dp).background(Cores.sobreTinta, RoundedCornerShape(9.dp)).padding(1.dp)
            .background(Cores.tinta, RoundedCornerShape(8.dp)).padding(horizontal = 7.dp),
    ) { Texto(t("selo.experimental"), 11, 16, cor = Cores.sobreTinta) }
}

@Composable
fun Divisor() = Spacer(Modifier.fillMaxWidth().height(1.dp).background(Cores.lilas))

@Composable
fun Linha(texto: String, aoTocar: () -> Unit, cor: Color = Cores.tinta, valor: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 50.dp).clickable(role = Role.Button, onClick = aoTocar),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Texto(texto, 16, 20, Modifier.weight(1f), cor = cor, peso = 700)
        valor()
    }
    Divisor()
}
