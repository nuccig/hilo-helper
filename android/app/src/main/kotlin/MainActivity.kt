package io.github.nuccig.hilohelper

import android.Manifest
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.nuccig.hilohelper.Textos.t
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/** O que a primeira tela mostra. `baixado` é (bytes lidos, total) enquanto o download corre. */
data class Situacao(
    val sobrepor: Boolean = false,
    val notificacoes: Boolean = false,
    val cartas: Boolean = false,
    val baixado: Pair<Long, Long>? = null,
    val semInternet: Boolean = false,
) {
    val pronto get() = sobrepor && notificacoes && cartas
}

class MainActivity : ComponentActivity() {
    private var situacao by mutableStateOf(Situacao())
    private var primeira by mutableStateOf(true)
    private var visivel by mutableStateOf(false)
    private val dados by lazy { File(filesDir, "dados") }
    private val preferencias by lazy { getSharedPreferences("preferencias", Context.MODE_PRIVATE) }

    private val pedirNotificacao = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        anotarRecusa()
        conferir()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        Textos.iniciar(this)
        conferir()
        primeira = !situacao.pronto
        setContent {
            if (primeira) {
                Baixar()
                TelaInicial(situacao, ::permitirSobrepor, ::permitirNotificacoes) { primeira = false }
            } else {
                TelaMenu(
                    aoComecar = ::comecar,
                    aoVerDemo = ::verDemo,
                    aoEscolherIdioma = { Textos.usar(this, it) },
                    aoPagarCafe = { navegar(BuildConfig.BMC_URL) },
                    aoRelatar = { navegar(Ajuda.urlIssue()) },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        visivel = true
    }

    override fun onStop() {
        visivel = false
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        conferir()
        if (!situacao.pronto) primeira = true
    }

    private fun conferir() {
        val notificacoes = getSystemService(NotificationManager::class.java).areNotificationsEnabled()
        if (notificacoes) preferencias.edit().remove(RECUSOU).apply()
        situacao = situacao.copy(
            sobrepor = Settings.canDrawOverlays(this), notificacoes = notificacoes, cartas = Cartas.prontas(dados),
        )
    }

    private fun comecar() = abrirSePronto(PedirCaptura::class.java)

    private fun verDemo() = abrirSePronto(Demo::class.java)

    /** Uma permissão pode ter saído desde a última vez: aí volta à primeira tela. */
    private fun abrirSePronto(tela: Class<*>) {
        conferir()
        if (situacao.pronto) startActivity(Intent(this, tela)) else primeira = true
    }

    private fun permitirSobrepor() =
        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))

    /* Depois de duas recusas o Android não mostra mais o pedido, e não avisa. O sinal: ele já pediu explicação
       alguma vez (houve recusa) e agora não pede mais. */
    private fun anotarRecusa() {
        if (Build.VERSION.SDK_INT >= 33 && shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
            preferencias.edit().putBoolean(RECUSOU, true).apply()
        }
    }

    private fun permitirNotificacoes() {
        anotarRecusa()
        val calado = Build.VERSION.SDK_INT < 33 ||
            (preferencias.getBoolean(RECUSOU, false) && !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))
        if (!calado) pedirNotificacao.launch(Manifest.permission.POST_NOTIFICATIONS)
        else startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
    }

    private fun navegar(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: ActivityNotFoundException) {
            Log.w(MARCA, "sem navegador", e)
        }
    }

    /** Tenta de novo a cada 5 s enquanto a primeira tela estiver aberta. */
    @Composable
    private fun Baixar() {
        LaunchedEffect(visivel, situacao.cartas) {
            while (visivel && !situacao.cartas) {
                try {
                    withContext(Dispatchers.IO) {
                        Cartas.baixarCartas(dados) { lido, total ->
                            // na thread da tela: uma cópia feita aqui poderia apagar o que `conferir` acabou de ler
                            runOnUiThread { situacao = situacao.copy(baixado = lido to total, semInternet = false) }
                        }
                    }
                    situacao = situacao.copy(cartas = Cartas.prontas(dados), baixado = null, semInternet = false)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(MARCA, "cartas não baixaram", e)
                    situacao = situacao.copy(baixado = null, semInternet = true)
                    delay(5_000)
                }
            }
        }
    }

    private companion object {
        const val MARCA = "HiLo"
        const val RECUSOU = "notificacao_recusada"
    }
}

private const val CERTO = "M12 34 26 48 52 18"
private const val IR = "M24 14 42 32 24 50"

/** A anatomia do painel em tela cheia: tinta em cima, folha branca embaixo. Tudo rola; o pé fica. */
@Composable
private fun Tela(cabeca: @Composable ColumnScope.() -> Unit, pe: (@Composable () -> Unit)?, folha: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Cores.papel)) {
        Spacer(Modifier.fillMaxWidth().background(Cores.tinta).windowInsetsTopHeight(WindowInsets.statusBars))
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            Column(Modifier.fillMaxWidth().background(Cores.tinta).padding(start = 20.dp, top = 6.dp, end = 20.dp, bottom = 18.dp)) {
                Selo()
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

@Composable
private fun Selo() {
    Box(
        Modifier.padding(bottom = 10.dp).background(Cores.sobreTinta, RoundedCornerShape(9.dp)).padding(1.dp)
            .background(Cores.tinta, RoundedCornerShape(8.dp)).padding(horizontal = 7.dp),
    ) { Texto(t("selo.experimental"), 11, 16, cor = Cores.sobreTinta) }
}

@Composable
private fun Divisor() = Spacer(Modifier.fillMaxWidth().height(1.dp).background(Cores.lilas))

@Composable
fun TelaInicial(situacao: Situacao, aoPermitirSobrepor: () -> Unit, aoPermitirNotificacoes: () -> Unit, aoContinuar: () -> Unit) {
    val continuar: (@Composable () -> Unit)? = if (!situacao.pronto) null else ({
        Botao(aoContinuar, Modifier.fillMaxWidth(), altura = 56.dp) {
            Texto(t("android.continuar"), 16, 20, cor = Color.White, peso = 700, alinhamento = TextAlign.Center)
        }
    })
    Tela(
        cabeca = {
            Titulo(t("android.intro"), 28, 33, Modifier.padding(bottom = 6.dp), cor = Color.White, largura = 112)
            Texto(t("android.promessa"), 15, 21, cor = Cores.sobreTinta)
        },
        pe = continuar,
    ) {
        Permissao(t("android.sobrepor.titulo"), t("android.sobrepor.texto"), situacao.sobrepor, aoPermitirSobrepor)
        Permissao(t("android.notificacao.titulo"), t("android.notificacao.texto"), situacao.notificacoes, aoPermitirNotificacoes)
        Permissao(t("android.captura.titulo"), t("android.captura.texto"), null) {}
        EstadoDasCartas(situacao)
    }
}

/** `permitido` nulo: nada a pedir aqui (a captura o Android pede a cada vez). */
@Composable
private fun Permissao(titulo: String, texto: String, permitido: Boolean?, aoPermitir: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Texto(titulo, 16, 21, peso = 800)
            Texto(texto, 14, 19, cor = Cores.fraco)
        }
        if (permitido == true) {
            Row(Modifier.widthIn(min = 100.dp), Arrangement.Center, Alignment.CenterVertically) {
                Icone(CERTO, Cores.verde, 20.dp)
                Texto(t("android.permitido"), 15, 21, Modifier.padding(start = 4.dp), cor = Cores.verde, peso = 700)
            }
        } else if (permitido == false) {
            Botao(aoPermitir, Modifier.widthIn(min = 100.dp), lado = 12.dp) {
                Texto(t("android.permitir"), 16, 20, cor = Color.White, peso = 700, alinhamento = TextAlign.Center)
            }
        }
    }
    Divisor()
}

@Composable
private fun EstadoDasCartas(situacao: Situacao) {
    Column(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 12.dp)) {
        if (situacao.cartas) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icone(CERTO, Cores.verde, 20.dp)
                Texto(t("android.cartas_prontas"), 14, 21, Modifier.padding(start = 6.dp), cor = Cores.verde, peso = 700)
            }
        } else if (situacao.semInternet) {
            Texto(t("estado.sem_cartas.titulo"), 16, 21, peso = 800)
            Texto(t("estado.sem_cartas.ajuda"), 14, 19, cor = Cores.fraco)
        } else {
            val (lido, total) = situacao.baixado ?: (0L to -1L)
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), Arrangement.spacedBy(8.dp)) {
                Texto(t("android.baixando"), 14, 21, Modifier.weight(1f), peso = 700)
                if (total > 0) Texto(t("android.baixado", "a" to megas(lido), "n" to megas(total)), 14, 21)
            }
            Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(Cores.lilas)) {
                if (total > 0) Box(Modifier.fillMaxWidth((lido.toFloat() / total).coerceIn(0f, 1f)).height(10.dp).background(Cores.roxo))
            }
        }
    }
}

private fun megas(bytes: Long) = String.format(Locale.forLanguageTag(Textos.idioma), "%.1f", bytes / 1e6)

@Composable
fun TelaMenu(
    aoComecar: () -> Unit, aoVerDemo: () -> Unit, aoEscolherIdioma: (String) -> Unit,
    aoPagarCafe: () -> Unit, aoRelatar: () -> Unit,
) {
    var escolhendo by remember { mutableStateOf(false) }
    Tela(
        cabeca = {
            Titulo("HiLo Helper", 38, 46, Modifier.padding(bottom = 2.dp), cor = Color.White, largura = 122)
            Texto(t("android.promessa"), 15, 21, cor = Cores.sobreTinta)
            Botao(aoComecar, Modifier.fillMaxWidth().padding(top = 16.dp), fundo = Cores.papel, altura = 64.dp, canto = 20.dp) {
                Titulo(t("android.comecar"), 24, 30, largura = 115, alinhamento = TextAlign.Center)
            }
        },
        pe = {
            Botao(aoRelatar, Modifier.fillMaxWidth(), fundo = Cores.amarelo, altura = 56.dp) {
                Titulo(t("menu.bug"), 18, 22, cor = Cores.sobreAmarelo, alinhamento = TextAlign.Center)
            }
        },
    ) {
        Linha(t("menu.demo"), aoVerDemo) { Icone(IR, Cores.fraco, 16.dp) }
        Linha(t("menu.idioma"), { escolhendo = !escolhendo }) {
            Texto(Textos.IDIOMAS.getValue(Textos.idioma), 16, 20, cor = Cores.fraco)
        }
        if (escolhendo) Column(
            Modifier.fillMaxWidth().padding(top = 8.dp).background(Cores.lilas, RoundedCornerShape(16.dp)).padding(6.dp),
        ) {
            Textos.IDIOMAS.forEach { (codigo, nome) ->
                val atual = codigo == Textos.idioma
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(11.dp))
                        .background(if (atual) Cores.roxo else Color.Transparent)
                        .clickable(role = Role.RadioButton) { escolhendo = false; aoEscolherIdioma(codigo) }
                        .semantics { selected = atual }.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) { Texto(nome, 16, 20, cor = if (atual) Color.White else Cores.tinta, peso = if (atual) 700 else 400) }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp), Arrangement.SpaceBetween, Alignment.CenterVertically,
        ) {
            Botao(aoPagarCafe, Modifier.weight(1f, fill = false), fundo = Color.Transparent, lado = 0.dp) {
                Texto(t("cafe"), 16, 20, cor = Cores.roxo, peso = 700)
            }
            Texto(t("menu.versao", "versao" to BuildConfig.VERSAO), 13, 21, Modifier.padding(start = 12.dp), cor = Cores.fraco)
        }
    }
}

@Composable
private fun Linha(texto: String, aoTocar: () -> Unit, valor: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 50.dp).clickable(role = Role.Button, onClick = aoTocar),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Texto(texto, 16, 20, Modifier.weight(1f), peso = 700)
        valor()
    }
    Divisor()
}
