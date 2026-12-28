package io.github.nuccig.hilohelper

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.nuccig.hilohelper.Textos.t

/** O que mudou nesta versão. */
class Novidades : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        bordaABorda()
        Textos.iniciar(this)
        setContent {
            TelaNovidades(BuildConfig.VERSAO, ::finish) { navegar("${BuildConfig.SITE_URL}?lang=${Textos.idioma}#novidades") }
        }
    }
}

internal fun Activity.navegar(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (e: ActivityNotFoundException) {
        Log.w("HiLo", "sem navegador", e)
    }
}

@Composable
fun TelaNovidades(versao: String, aoFechar: () -> Unit, aoVerTodas: () -> Unit) = Tela(
    cabeca = {
        Titulo(t("novidades.titulo", "versao" to versao), 28, 33, Modifier.padding(bottom = 6.dp), cor = Color.White, largura = 112)
    },
    pe = {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp, Alignment.End), Alignment.CenterVertically) {
            Botao(aoVerTodas, fundo = Cores.papel, borda = BorderStroke(2.dp, Cores.lilas)) {
                Texto(t("novidades.todas"), 16, 20, cor = Cores.roxo, peso = 700, alinhamento = TextAlign.Center)
            }
            Botao(aoFechar) { Texto(t("estat.fechar"), 16, 20, cor = Color.White, peso = 700) }
        }
    },
    aoVoltar = aoFechar,
) {
    Textos.novidades(versao).forEach { frase ->
        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), Arrangement.spacedBy(14.dp)) {
            Box(Modifier.padding(start = 4.dp, top = 7.dp).size(10.dp).background(Cores.roxo, CircleShape))
            Texto(frase, 17, 24, Modifier.weight(1f))
        }
        Divisor()
    }
}
