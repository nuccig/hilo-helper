package io.github.nuccig.hilohelper

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.nuccig.hilohelper.Textos.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private const val RECENTES = 8

/** Os números de todas as runs terminadas com o app (`hol/estatisticas.py`). */
class Estatisticas : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        bordaABorda()
        Textos.iniciar(this)
        val runs = Runs(File(filesDir, "runs.csv"))
        setContent { HistoricoNaTela(runs, ::finish) }
    }
}

/** Lê fora da thread da tela, e de novo a cada gravação. */
@Composable
fun HistoricoNaTela(runs: Runs, aoVoltar: () -> Unit) {
    val historico by produceState<List<Run>?>(null, runs, Runs.versao) {
        value = withContext(Dispatchers.IO) { runs.historico() }
    }
    TelaEstatisticas(historico, aoVoltar)
}

/** `runs` da mais antiga para a mais nova, como no arquivo; nulo enquanto é lido. */
@Composable
fun TelaEstatisticas(runs: List<Run>?, aoVoltar: () -> Unit) {
    val resumo = runs?.takeIf { it.isNotEmpty() }?.let(::resumir)
    Tela(
        cabeca = { if (resumo != null) Numeros(resumo) },
        pe = null, titulo = t("estat.titulo"), aoVoltar = aoVoltar,
    ) {
        if (runs == null) return@Tela
        if (resumo == null) {
            Texto(t("estat.vazia"), 15, 21, Modifier.padding(vertical = 16.dp), cor = Cores.fraco)
            return@Tela
        }
        val frases = listOfNotNull(
            t("estat.boas", "n" to resumo.boas, "total" to resumo.runs, "marco" to MARCO),
            resumo.sufoco?.let { t("fim.sufoco", "chance" to maxOf(1L, Math.rint(it * 100).toLong())) },
        )
        Texto(
            frases.joinToString("\n"), 15, 21, Modifier.fillMaxWidth().padding(top = 4.dp),
            peso = 700, alinhamento = TextAlign.Center,
        )
        Texto(t("estat.recentes"), 16, 21, Modifier.padding(top = 10.dp, bottom = 4.dp), peso = 800)
        LinhaDaTabela(listOf("estat.quando", "fim.sequencia", "fim.pontos", "fim.tempo").map { t(it) }, cabecalho = true)
        runs.takeLast(RECENTES).asReversed().forEach { r ->
            LinhaDaTabela(
                listOf(dataHora(r.quando), r.sequencia.toString(), milhar(r.pontos), r.segundos?.let(::duracao) ?: "-"),
                Modifier.testTag("run"),
            )
        }
    }
}

/** Os nove números, em três colunas. */
@Composable
private fun Numeros(s: Resumo) {
    val numeros = listOf(
        "runs" to s.runs.toString(), "pontos" to milhar(s.pontos), "tempo" to duracao(s.tempo),
        "media" to decimal(s.media), "melhor" to s.melhor.toString(), "por_run" to milhar(s.porRun),
        "certezas" to milhar(s.certezas), "riscos" to s.riscos.toString(), "pulos" to s.pulos.toString(),
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        numeros.chunked(3).forEach { tres ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tres.forEach { (chave, valor) ->
                    Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
                        // a fonte que encolhe perde a altura da linha: a caixa a segura
                        Box(Modifier.heightIn(min = 30.dp), contentAlignment = Alignment.Center) {
                            Titulo(valor, 24, 30, Modifier.testTag(chave), cor = Color.White, linhas = 1, menor = 14)
                        }
                        Texto(t("estat.$chave"), 12, 16, cor = Cores.sobreTinta, alinhamento = TextAlign.Center)
                    }
                }
            }
        }
    }
}

/** Quando à esquerda, os números à direita. O leitor de tela lê a linha inteira. */
@Composable
private fun LinhaDaTabela(celulas: List<String>, modifier: Modifier = Modifier, cabecalho: Boolean = false) {
    Row(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = 3.dp),
        Arrangement.spacedBy(6.dp), Alignment.Bottom,
    ) {
        celulas.forEachIndexed { i, texto ->
            Texto(
                texto, if (cabecalho) 12 else 14, 19, Modifier.weight(if (i == 0) 1.4f else 1f),
                cor = if (cabecalho) Cores.fraco else Cores.tinta,
                alinhamento = if (i == 0) TextAlign.Start else TextAlign.End, linhas = 1, menor = 10,
            )
        }
    }
    Divisor()
}
