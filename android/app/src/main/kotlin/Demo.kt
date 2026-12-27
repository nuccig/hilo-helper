package io.github.nuccig.hilohelper

import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.nuccig.hilohelper.Textos.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min

/** Uma rodada inventada. `stats` sai de `rodadas`. */
internal data class Rodada(
    val veredito: String,                       // o esperado
    val stat: String, val dicas: Map<String, Any>, val nome: String, val ovr: Int, val pos: String,
    val stats: Map<String, Int> = emptyMap(),
)

private val PEDIDOS = listOf(
    Rodada("ACIMA", "phy", mapOf("liga" to 13, "nacao" to 14, "posicao" to "CB"), "Vega", 74, "LW"),
    Rodada("ABAIXO", "pac", mapOf("liga" to 53, "nacao" to 45, "posicao" to "CM"), "Rocco", 88, "RW"),
    Rodada("PULAR", "pas", mapOf("liga" to 31, "nacao" to 27, "posicao" to "CM"), "Nilo", 82, "CM"),
)

/** Porte de `rodadas` (hol/demo.py): um valor abaixo de todas as cartas, um acima de todas e um em que elas
 *  mais se dividem. O menor e o maior valor possíveis são o primeiro e o último que dão empate. */
internal fun rodadas(motor: Motor): List<Rodada> = PEDIDOS.map { r ->
    fun prever(valor: Int) = motor.prever(r.stat, valor, r.dicas)
    val valor = when (r.veredito) {
        "ACIMA" -> max(10, (0..99).first { prever(it).empates > 0 } - 20)
        "ABAIXO" -> min(99, (99 downTo 0).first { prever(it).empates > 0 } + 9)
        else -> {
            val contas = (45..94).map(::prever)
            contas.filter { (it.nAcima > it.nAbaixo) == (it.lado == "ACIMA") }.ifEmpty { contas }.minBy { it.confianca }.atual
        }
    }
    r.copy(stats = linkedMapOf("pac" to 71, "sho" to 63, "pas" to 68, "dri" to 72, "def" to 58, "phy" to 66) + (r.stat to valor))
}

/** A leitura da base espera a troca da pasta: entre os dois renames o arquivo não existe. */
internal fun lerRodadas(dados: File) = rodadas(synchronized(Cartas.troca) { Motor(File(dados, "cartas.json")) })

/**
 * Rodadas inventadas na tela, que a captura de verdade lê como se fossem o jogo. Escudos e bandeiras vêm da base
 * instalada. Fechar encerra só a captura que ela mesma ligou.
 */
class Demo : ComponentActivity() {
    private var i by mutableIntStateOf(0)
    private var ligou = false
    private val dados by lazy { File(filesDir, "dados") }

    private val pedido = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        // o serviço é iniciado antes de PedirCaptura fechar: aqui ele já começou, ou a pessoa recusou
        if (CapturaService.lendo) ligou = true else finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val barras = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(barras, barras)
        Textos.iniciar(this)
        title = t("demo.janela")
        i = savedInstanceState?.getInt(RODADA) ?: 0
        ligou = savedInstanceState?.getBoolean(LIGOU) ?: false
        if (savedInstanceState == null && !CapturaService.lendo) pedido.launch(Intent(this, PedirCaptura::class.java))
        setContent { Tela() }
    }

    override fun onStart() {
        super.onStart()
        aVista++
    }

    override fun onStop() {
        aVista--
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(RODADA, i)
        outState.putBoolean(LIGOU, ligou)
    }

    override fun onDestroy() {
        if (isFinishing && ligou) stopService(Intent(this, CapturaService::class.java))
        super.onDestroy()
    }

    @Composable
    private fun Tela() {
        var todas by remember { mutableStateOf<List<Rodada>?>(null) }
        LaunchedEffect(Unit) { todas = withContext(Dispatchers.IO) { lerRodadas(dados) } }
        LaunchedEffect(i, todas) {
            if (todas == null) return@LaunchedEffect
            repeat(2) { withFrameNanos {} }              // a rodada nova já está desenhada
            CapturaService.ativo?.recomecar()
        }
        BoxWithConstraints(Modifier.fillMaxSize().background(CAMPO)) {
            // a mesa é um desenho de 1080 x 2400, as medidas do protótipo: dentro dela 1.dp é um ponto dele
            val escala = min(constraints.maxWidth / 1080f, constraints.maxHeight / 2400f)
            val teto = with(LocalDensity.current) { (CARTA_Y * escala).toDp() }
            CompositionLocalProvider(LocalDensity provides Density(escala, 1f)) {
                Box(Modifier.align(Alignment.TopCenter).size(1080.dp, 2400.dp)) { todas?.let { Mesa(it[i]) } }
            }
            Box(Modifier.heightIn(max = teto).statusBarsPadding().padding(horizontal = 10.dp)) { Explicacao() }
        }
    }

    /** A carta segue `desenhar` (hol/demo.py); o resto, a composição do protótipo. */
    @Composable
    private fun BoxScope.Mesa(r: Rodada) {
        Box(
            Modifier.em(240, CARTA_Y, 600, 640)
                .background(PAPEL, RoundedCornerShape(48.dp, 48.dp, 190.dp, 190.dp)),
        )
        Centro(350, 865, 180, 140) { Titulo("${r.ovr}", 112, 134, linhas = 1) }
        Centro(350, 960, 180, 70) { Titulo(r.pos, 52, 62, linhas = 1) }
        Box(Modifier.em(525, 850, 140, 140).background(VULTO, CircleShape))
        Box(Modifier.em(465, 1005, 260, 100).background(VULTO, RoundedCornerShape(topStart = 110.dp, topEnd = 110.dp)))
        Centro(540, 1158, 520, 80) { Titulo(r.nome.uppercase(), 64, 76, linhas = 1) }
        r.stats.entries.forEachIndexed { n, (stat, valor) ->
            val x = 315 + n * 90
            Centro(x, 1232, 90, 48) { Texto(stat.uppercase(), 34, 42, peso = 700, linhas = 1) }
            Centro(x, 1298, 90, 70) { Titulo("$valor", 52, 62, linhas = 1) }
        }
        r.dicas.entries.forEachIndexed { n, (campo, valor) -> Disco(886 + n * 173, campo, valor) }
        // o texto do jogo, em inglês em todos os idiomas: é o que o leitor procura
        Centro(540, 1618, 1040, 60) {
            Texto("WILL THE NEXT ${r.stat.uppercase()} BE HIGHER OR LOWER?", 40, 50, cor = Color.White, peso = 700, linhas = 1, menor = 30)
        }
        for ((x, rotulo) in listOf(33 to "LOWER", 557 to "HIGHER")) {
            Box(
                Modifier.em(x, 1712, 490, 230).border(3.dp, BORDA, RoundedCornerShape(60.dp)),
                contentAlignment = Alignment.Center,
            ) { Titulo(rotulo, 56, 68, cor = Color.White, linhas = 1) }
        }
    }

    @Composable
    private fun Disco(y: Int, campo: String, valor: Any) {
        Box(
            Modifier.em(886, y - 70, 140, 140).background(Cores.tinta, CircleShape).border(4.dp, BORDA, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (campo == "posicao") {
                Titulo("$valor", 52, 62, cor = Color.White, linhas = 1)
            } else {
                val logo = remember(campo, valor) {
                    val pasta = if (campo == "liga") "ligas" else "nacoes"
                    BitmapFactory.decodeFile(File(dados, "assets/$pasta/$valor.png").path)?.asImageBitmap()
                }
                if (logo != null) Image(logo, null, Modifier.size(92.dp))
            }
        }
    }

    @Composable
    private fun Explicacao() {
        val chave = "demo.${PEDIDOS[i].veredito}"
        Column(Modifier.fillMaxWidth().background(Cores.papel, RoundedCornerShape(24.dp)).padding(horizontal = 16.dp, vertical = 10.dp)) {
            // texto longo (russo, tela baixa): rola, os botões ficam, e a carta nunca é coberta
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                Titulo(t("$chave.titulo"), 20, 26, Modifier.padding(bottom = 6.dp))
                Texto(t("$chave.texto"), 14, 19)
                Texto(t("demo.aviso"), 12, 17, Modifier.padding(top = 6.dp), cor = Cores.fraco)
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Botao(::finish, fundo = Color.Transparent, lado = 0.dp) { Rotulo(t("demo.fechar"), Cores.roxo) }
                Spacer(Modifier.weight(1f))
                Botao({ if (i > 0) i-- }, fundo = Color.Transparent, lado = 12.dp) {
                    Rotulo(t("tutorial.voltar"), if (i > 0) Cores.roxo else Cores.fraco)
                }
                val ultima = i == PEDIDOS.lastIndex
                Botao({ if (ultima) finish() else i++ }) {
                    Rotulo(t(if (ultima) "demo.concluir" else "tutorial.avancar"), Color.White)
                }
            }
        }
    }

    @Composable
    private fun Rotulo(texto: String, cor: Color) = Texto(texto, 15, 20, cor = cor, peso = 700, alinhamento = TextAlign.Center)

    private fun Modifier.em(x: Int, y: Int, largura: Int, altura: Int) = absoluteOffset(x.dp, y.dp).size(largura.dp, altura.dp)

    /** `conteudo` centrado no ponto (x, y) da mesa. */
    @Composable
    private fun Centro(x: Int, y: Int, largura: Int, altura: Int, conteudo: @Composable () -> Unit) =
        Box(Modifier.em(x - largura / 2, y - altura / 2, largura, altura), Alignment.Center) { conteudo() }

    companion object {
        /** Contagem, e não um sim/não: a tela nova pode aparecer antes de a velha sair. */
        @Volatile
        private var aVista = 0

        /** Na tela, mesmo por baixo do pedido de captura: nada dela entra na run. */
        internal val visivel get() = aVista > 0

        private const val RODADA = "rodada"
        private const val LIGOU = "ligou"
        private const val CARTA_Y = 760
        private val CAMPO = Color(0xFF10231F)
        private val PAPEL = Color(0xFFE9E4D4)
        private val VULTO = Color(0xFFB9B19A)
        private val BORDA = Color(0xFF6A9088)
    }
}
