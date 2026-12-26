package io.github.nuccig.hilohelper

import io.github.nuccig.hilohelper.Textos.t
import io.github.nuccig.hilohelper.Textos.tn

/** O `STATS` de hol/painel.py: como o jogo escreve. O `STATS` de Motor.kt são as chaves. */
private val SIGLAS = mapOf("ovr" to "Rating", "pac" to "PAC", "sho" to "SHO", "pas" to "PAS", "dri" to "DRI", "def" to "DEF", "phy" to "PHY")

/** Porte de `explicar` (hol/painel.py): a frase que sustenta o veredito. */
fun explicar(c: Conselho): String {
    val p = c.previsao!!
    val lado = c.lado
    if (c.veredito != "PULAR") {
        p.unica?.let { (nome, valor) -> return t("frase.unica", "nome" to nome, "valor" to valor, "stat" to SIGLAS.getValue(p.stat)) }
        return if (c.certeza) t("frase.certeza.$lado", "n" to p.n) else tn("frase.todas.$lado", p.n)
    }
    val aFavor = if (lado == "ACIMA") p.nAcima else p.nAbaixo
    val motivo = when {
        p.usadas.isEmpty() -> t("frase.sem_dicas")
        aFavor == p.n -> tn("frase.todas.$lado", p.n)            // todas de um lado, mas só depois de descartar uma dica
        aFavor * 2 > p.n -> t("frase.parte.$lado", "a" to aFavor, "n" to p.n)
        else -> tn("frase.possiveis", p.n)                       // a conta pesa as cartas: a maioria pode estar do outro lado
    }
    val pulos = c.leitura!!.pulos
    val conselho = when {
        pulos != null && pulos > 0 -> tn("frase.usar_pulo", pulos)
        else -> t(if (pulos == null) "frase.pular" else "frase.arriscar", "lado" to t("palavra.$lado"))
    }
    return "$motivo\n$conselho"
}
