package io.github.nuccig.hilohelper

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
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

    private var guiaAberto = false

    /** Há uma tela nossa a caminho: o instalador não entra na frente dela. */
    private var saindo = false

    private val guia = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        guiaAberto = false
        preferencias.edit().putBoolean(GUIA_VISTO, true).apply()      // fechado de qualquer jeito, não volta sozinho
        if (r.resultCode == RESULT_OK) comecar()
    }

    private val pedirNotificacao = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        anotarRecusa()
        conferir()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        bordaABorda()
        Textos.iniciar(this)
        conferir()
        primeira = !situacao.pronto
        guiaAberto = savedInstanceState?.getBoolean(GUIA_ABERTO) ?: false
        if (!primeira) chegarAoMenu()
        setContent {
            if (primeira) {
                Baixar()
                TelaInicial(situacao, ::permitirSobrepor, ::permitirNotificacoes, ::abrirGuia) {
                    primeira = false
                    chegarAoMenu()
                    avisarFrente()                              // ao menu sem `onResume` novo
                }
            } else {
                TelaMenu(
                    aoVerEstatisticas = { sair(); startActivity(Intent(this, Estatisticas::class.java)) },
                    aoVerGuia = ::abrirGuia,
                    aoComecar = ::comecar,
                    aoVerDemo = ::verDemo,
                    aoVerNovidades = { sair(); startActivity(Intent(this, Novidades::class.java)) },
                    aoEscolherIdioma = { Textos.usar(this, it) },
                    aoAtualizarCartas = { Cartas.buscar(dados, aPedido = true) },
                    aoPagarCafe = { navegar(BuildConfig.BMC_URL) },
                    aoRelatar = { navegar(Ajuda.urlIssue()) },
                    cartas = Cartas.naLinha,
                    programa = Programa.naLinha,
                    aoTocarPrograma = {
                        val app = applicationContext               // o download pode durar mais que a tela
                        Programa.tocar(Programa.pasta(app), segurar = { BaixarService.segurar(app, it) })
                    },
                )
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(GUIA_ABERTO, guiaAberto)
    }

    /** Voltar não destrói a tela no Android 12+: reabrir o app passa por aqui, e nunca logo depois do `onCreate`. */
    override fun onRestart() {
        super.onRestart()
        if (!primeira) {
            Cartas.buscar(dados, aPedido = false)
            Programa.buscar(aPedido = false)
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
        avisarFrente()
    }

    override fun onPause() {
        saindo = false
        Programa.naFrente(null)
        super.onPause()
    }

    /* Antes de abrir uma tela nossa, que sempre pausa o menu. O resultado do guia chega antes do `onResume`: o que ele
       pede tem de estar marcado quando o menu se anunciar. Navegador e configurações ficam fora: o Android pode
       recusá-los sem pausar, e a marca ficaria. */
    private fun sair() {
        saindo = true
        Programa.naFrente(null)
    }

    /** O menu na frente, e não a primeira tela. Só de uma tela em primeiro plano. */
    private fun avisarFrente() {
        val app = applicationContext
        Programa.naFrente(if (primeira || saindo) null else ({ Programa.instalar(app, it) }))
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
        val chegou = primeira && situacao.pronto
        primeira = !situacao.pronto
        if (chegou) chegarAoMenu()                       // antes: o que abrir sozinho fica por baixo do que foi pedido
        if (situacao.pronto) {
            sair()
            startActivity(Intent(this, tela))
        } else Programa.naFrente(null)                   // voltou à primeira tela sem pausar
    }

    /** O que abre sozinho quando o app chega ao menu, a limpeza das versões baixadas e as buscas caladas. */
    private fun chegarAoMenu() {
        val abre = abreAoIniciar(
            preferencias.getBoolean(GUIA_VISTO, false), preferencias.getString(VERSAO_VISTA, null), BuildConfig.VERSAO,
            temNovidades = Textos.novidades().isNotEmpty(),
        )
        preferencias.edit().putString(VERSAO_VISTA, BuildConfig.VERSAO).apply()
        if (abre == "tutorial") abrirGuia()
        if (abre == "novidades") {
            sair()
            startActivity(Intent(this, Novidades::class.java))
        }
        Cartas.buscar(dados, aPedido = false)
        Programa.limpar(Programa.pasta(this))
        Programa.retomar(Programa.pasta(this))
        Programa.buscar(aPedido = false)
    }

    private fun abrirGuia() {
        if (guiaAberto) return                            // toque duplo, ou a tela recriada por baixo do guia
        guiaAberto = true
        // quem vê o guia antes de chegar ao menu é instalação nova: não há o que mudou para ela
        if (!preferencias.contains(VERSAO_VISTA)) preferencias.edit().putString(VERSAO_VISTA, BuildConfig.VERSAO).apply()
        sair()
        guia.launch(Intent(this, Guia::class.java).putExtra(Guia.PRONTO, situacao.pronto))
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

    /** Enquanto a primeira tela estiver aberta, tenta de novo com o intervalo crescendo; voltar a ela tenta na hora. */
    @Composable
    private fun Baixar() {
        LaunchedEffect(visivel, situacao.cartas) {
            var falhas = 0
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
                    delay(Cartas.espera(++falhas) * 1000)
                }
            }
        }
    }

    private companion object {
        const val MARCA = "HiLo"
        const val RECUSOU = "notificacao_recusada"
        const val GUIA_ABERTO = "guia_aberto"
        const val VERSAO_VISTA = "versao_vista"
    }
}

@Composable
fun TelaInicial(
    situacao: Situacao, aoPermitirSobrepor: () -> Unit, aoPermitirNotificacoes: () -> Unit, aoVerComo: () -> Unit,
    aoContinuar: () -> Unit,
) {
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
        Permissao(t("android.captura.titulo"), t("android.captura.texto"), null, aoVerComo)
        EstadoDasCartas(situacao)
    }
}

/** `permitido` nulo: nada a pedir aqui (a captura o Android pede a cada vez), e o botão só mostra como é. */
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
        } else {
            Botao(aoPermitir, Modifier.widthIn(min = 100.dp), fundo = Cores.papel, borda = BorderStroke(2.dp, Cores.lilas), lado = 12.dp) {
                Texto(t("android.ver_como"), 16, 20, cor = Cores.roxo, peso = 700, alinhamento = TextAlign.Center)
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
    aoVerEstatisticas: () -> Unit, aoVerGuia: () -> Unit, aoComecar: () -> Unit, aoVerDemo: () -> Unit,
    aoVerNovidades: () -> Unit, aoEscolherIdioma: (String) -> Unit, aoAtualizarCartas: () -> Unit,
    aoPagarCafe: () -> Unit, aoRelatar: () -> Unit,
    cartas: Pair<String, Int>? = null, versao: String = BuildConfig.VERSAO,
    programa: Programa.Estado? = null, aoTocarPrograma: () -> Unit = {},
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
        Linha(t("menu.estatisticas"), aoVerEstatisticas) { Icone(IR, Cores.fraco, 16.dp) }
        Linha(t("menu.tutorial"), aoVerGuia) { Icone(IR, Cores.fraco, 16.dp) }
        Linha(t("menu.demo"), aoVerDemo) { Icone(IR, Cores.fraco, 16.dp) }
        if (Textos.novidades(versao).isNotEmpty()) Linha(t("menu.novidades"), aoVerNovidades) { Icone(IR, Cores.fraco, 16.dp) }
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
        // o andamento e o resultado da busca tomam o lugar do nome, na própria linha
        Linha(cartas?.let { (chave, n) -> t("recado.$chave", "n" to n) } ?: t("menu.cartas"), aoAtualizarCartas) {
            Icone(IR, Cores.fraco, 16.dp)
        }
        LinhaDoPrograma(programa, versao, aoTocarPrograma)
        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp), Arrangement.SpaceBetween, Alignment.CenterVertically,
        ) {
            Botao(aoPagarCafe, Modifier.weight(1f, fill = false), fundo = Color.Transparent, lado = 0.dp) {
                Texto(t("cafe"), 16, 20, cor = Cores.roxo, peso = 700)
            }
            Texto(t("menu.versao", "versao" to versao), 13, 21, Modifier.padding(start = 12.dp), cor = Cores.fraco)
        }
    }
}

@Composable
private fun LinhaDoPrograma(estado: Programa.Estado?, instalada: String, aoTocar: () -> Unit) {
    val texto = when (estado?.fase) {
        null -> t("menu.procurar")
        Programa.Fase.PROCURANDO -> t("android.procurando_versao")
        Programa.Fase.EM_DIA -> t("recado.em_dia", "versao" to instalada)
        Programa.Fase.SEM_INTERNET -> t("recado.sem_internet")
        Programa.Fase.NOVA -> t("menu.atualizar", "versao" to estado.versao)
        Programa.Fase.BAIXANDO -> t("android.baixando_versao", "versao" to estado.versao)
        Programa.Fase.FALHOU -> t("android.atualizacao_falhou")
    }
    Linha(texto, aoTocar, if (estado?.fase == Programa.Fase.NOVA) Cores.roxo else Cores.tinta) {
        if (estado?.fase == Programa.Fase.BAIXANDO && estado.porcento >= 0) {
            Texto("${estado.porcento}%", 16, 20, cor = Cores.fraco)
        } else Icone(IR, Cores.fraco, 16.dp)
    }
}
