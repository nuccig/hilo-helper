package io.github.nuccig.hilohelper

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.Normalizer
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Porte de hol/motor.py: a chance de a próxima carta ser ACIMA ou ABAIXO. */
val STATS = listOf("ovr", "pac", "sho", "pas", "dri", "def", "phy")
val CAMPOS_DICA = listOf("tipo", "clube", "liga", "nacao", "posicao")

/** Os motivos de cada número estão em hol/motor.py. */
val PESOS_PADRAO = mapOf(
    "bronze" to 0.19,
    "prata" to 0.08,
    "ouro" to 1.0,
    "especial" to 0.9,
    "por_ponto_ovr" to 1.145,
    "suavizacao" to 0.25,
)

private val ACENTOS = Regex("\\p{Mn}")

fun semAcento(texto: String?): String =
    Normalizer.normalize(texto ?: "", Normalizer.Form.NFD).replace(ACENTOS, "").lowercase().trim()

fun classeRaridade(tipo: String): String = when (tipo) {
    "rare_bronze" -> "bronze"
    "rare_silver" -> "prata"
    "rare_gold" -> "ouro"
    else -> "especial"
}

data class Previsao(
    val stat: String,
    val atual: Int,
    val pAcima: Double,             // chance (0..1) de a próxima ser maior
    val n: Int,                     // cartas possíveis (sem empates)
    val nAcima: Int,
    val nAbaixo: Int,
    val empates: Int,
    val usadas: Map<String, Any>,   // dicas realmente aplicadas
    val ignoradas: List<String>,    // dicas descartadas (sem carta que bata)
    val unica: Pair<String, Int>?,  // (nome, valor do status) quando só uma carta bate
) {
    /** Todas as cartas que batem com as dicas ficam do mesmo lado, sem descartar dica nenhuma. */
    val unanime get() = n > 0 && usadas.isNotEmpty() && ignoradas.isEmpty() && (nAcima == 0 || nAbaixo == 0)
    val lado get() = if (pAcima >= 0.5) "ACIMA" else "ABAIXO"
    val confianca get() = max(pAcima, 1.0 - pAcima)
}

class Motor(cartas: File, pesos: Map<String, Double> = emptyMap()) {
    val pesos = PESOS_PADRAO + pesos
    val id: List<String>
    val nome: List<String>
    private val nomeNorm: List<String>
    private val pos: List<String>
    private val tipo: List<String>
    private val clube: IntArray
    private val liga: IntArray
    private val nacao: IntArray
    val valores: Map<String, IntArray>      // o `val` do Python
    private val elegivel: BooleanArray
    private val peso: DoubleArray
    val size: Int

    init {
        val bruto = JSONObject(cartas.readText())
        val colunas = bruto.getJSONArray("colunas")
        val col = (0 until colunas.length()).associateBy { colunas.getString(it) }
        val linhas = bruto.getJSONArray("cartas").let { a -> List(a.length()) { a.getJSONArray(it) } }
        size = linhas.size

        fun <T> pega(nome: String, le: JSONArray.(Int) -> T): List<T> = col.getValue(nome).let { c -> linhas.map { it.le(c) } }
        fun inteiros(nome: String) = pega(nome, JSONArray::getInt).toIntArray()

        id = pega("id", JSONArray::getString)
        nome = pega("nome", JSONArray::getString)
        nomeNorm = nome.map(::semAcento)
        pos = pega("pos", JSONArray::getString)
        tipo = pega("tipo", JSONArray::getString)
        clube = inteiros("clube")
        liga = inteiros("liga")
        nacao = inteiros("nacao")
        valores = STATS.associateWith(::inteiros)

        // Regras do modo: a próxima carta nunca é goleiro nem de liga feminina.
        val homem = inteiros("homem")
        elegivel = BooleanArray(size) { homem[it] != 0 && pos[it] != "GK" }

        val ovr = valores.getValue("ovr")
        val porPonto = this.pesos.getValue("por_ponto_ovr")
        peso = DoubleArray(size) { this.pesos.getValue(classeRaridade(tipo[it])) * porPonto.pow(ovr[it] - 80.0) }
    }

    // ------------------------------------------------------------------ dicas
    private fun mascara(dicas: Map<String, Any>): BooleanArray {
        // Cada dica pode ser um valor ou uma lista de valores (quando a leitura ficou em dúvida).
        fun lista(v: Any?): Collection<Any?> = when (v) {
            null, "", 0 -> emptyList()
            is Collection<*> -> v
            else -> listOf(v)
        }
        val m = elegivel.copyOf()
        fun filtrar(serve: (Int) -> Boolean) {
            for (i in m.indices) if (m[i]) m[i] = serve(i)
        }
        val tipos = lista(dicas["tipo"]).mapTo(HashSet()) { it.toString() }
        if (tipos.isNotEmpty()) filtrar { tipo[it] in tipos }
        for ((campo, coluna) in listOf("clube" to clube, "liga" to liga, "nacao" to nacao)) {
            val v = dicas[campo] ?: continue
            val ids = (if (v is Collection<*>) v else listOf(v)).mapTo(HashSet()) { it.toString().toInt() }
            filtrar { coluna[it] in ids }
        }
        val posicoes = lista(dicas["posicao"]).mapTo(HashSet()) { it.toString().uppercase() }
        if (posicoes.isNotEmpty()) filtrar { pos[it] in posicoes }
        return m
    }

    /** dicas: {"tipo": "rare_gold", "clube": 1884, "liga": 63, "nacao": 4, "posicao": "CM"}
     *  ordemDescarte: campos na ordem em que podem ser ignorados se nenhuma carta bater
     *  (o primeiro é o menos confiável). */
    fun prever(stat: String, atual: Int, dicas: Map<String, Any?> = emptyMap(),
               ordemDescarte: List<String>? = null, excluirId: String? = null): Previsao {
        val valor = requireNotNull(valores[stat]) { "status desconhecido: $stat" }
        val usadas = LinkedHashMap<String, Any>()
        for ((k, v) in dicas) if (k in CAMPOS_DICA && v != null && v != "") usadas[k] = v
        val fora = BooleanArray(size) { excluirId.isNullOrEmpty() || id[it] != excluirId }

        val ignoradas = mutableListOf<String>()
        val ordem = ordemDescarte.orEmpty()
        val fila = ArrayDeque(ordem.filter { it in usadas }.distinct() + usadas.keys.filter { it !in ordem })
        var possiveis: BooleanArray           // todas as que batem com as dicas, empates inclusive
        var m: BooleanArray
        while (true) {
            possiveis = mascara(usadas)
            m = BooleanArray(size) { possiveis[it] && fora[it] && valor[it] != atual }
            if (m.any { it } || usadas.isEmpty()) break
            val descartar = fila.removeFirst()
            ignoradas += descartar
            usadas.remove(descartar)
        }

        val empates = (0 until size).count { possiveis[it] && fora[it] && valor[it] == atual }
        var n = 0
        var nAcima = 0
        var soma = 0.0
        var somaAcima = 0.0
        var primeiro = -1
        // Taxa-base: mesma pergunta sem nenhuma dica.
        var todas = 0.0
        var todasAcima = 0.0
        for (i in 0 until size) {
            val acima = valor[i] > atual
            if (elegivel[i] && valor[i] != atual) {
                todas += peso[i]
                if (acima) todasAcima += peso[i]
            }
            if (!m[i]) continue
            if (primeiro < 0) primeiro = i
            n++
            soma += peso[i]
            if (acima) {
                nAcima++
                somaAcima += peso[i]
            }
        }
        val base = if (todas > 0) todasAcima / todas else 0.5

        val p = if (soma <= 0) base else {
            val k = pesos.getValue("suavizacao") * (soma / max(n, 1))
            (somaAcima + k * base) / (soma + k)
        }
        return Previsao(stat, atual, p, n, nAcima, n - nAcima, empates, usadas, ignoradas,
            unica = if (n == 1) nome[primeiro] to valor[primeiro] else null)
    }

    // ------------------------------------------------------- carta da tela
    /** Acha na base a carta que está na tela (índice) para conferir/completar os números lidos. */
    fun identificar(nome: String?, ovr: Int?, pos: String? = null, stats: Map<String, Int>? = null): Int? {
        if (nome.isNullOrEmpty() && stats.isNullOrEmpty()) return null
        val alvo = semAcento(nome)
        var melhor: Int? = null
        var melhorPts = 0.0
        val posicao = pos?.uppercase()
        for (i in 0 until size) {
            if (ovr != null && valores.getValue("ovr")[i] != ovr) continue
            if (!posicao.isNullOrEmpty() && this.pos[i] != posicao) continue
            var pts = 0.0
            val n = nomeNorm[i]
            if (alvo.isNotEmpty()) {
                pts += when {
                    n == alvo -> 3
                    (alvo in n || n in alvo) && min(n.length, alvo.length) >= 4 -> 2
                    else -> continue
                }
            }
            if (!stats.isNullOrEmpty()) {
                val iguais = stats.count { (s, v) -> valores[s]?.get(i) == v }
                pts += iguais * 0.5
                if (alvo.isEmpty() && iguais < 6) continue
            }
            if (pts > melhorPts) {
                melhor = i
                melhorPts = pts
            }
        }
        return melhor
    }

    fun carta(i: Int): Map<String, Any> = STATS.associateWith<String, Any> { valores.getValue(it)[i] } + mapOf(
        "id" to id[i], "nome" to nome[i], "pos" to pos[i], "tipo" to tipo[i],
        "clube" to clube[i], "liga" to liga[i], "nacao" to nacao[i])
}
