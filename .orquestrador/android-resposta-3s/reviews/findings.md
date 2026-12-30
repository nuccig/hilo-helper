# Findings — android-resposta-3s

Review 1: `code-review xhigh origin/main...HEAD`, 2026-12-30. Nove achados, por leitura do código.

| # | Local | Achado | Decisão |
| --- | --- | --- | --- |
| 1 | `Tempos.kt` `ler` | Leitura que falha com a rodada na tela (`sem_numero`, `erro_leitura`) recomeça a conta: a resposta lenta aparece como rápida | fix — quebra AC-003 — resolved |
| 2 | `CapturaService.kt` `aoMudar` | Um arraste do painel conta dezenas de mudanças | fix — quebra AC-001 — resolved |
| 3 | `CapturaService.kt` `semTela` | O tempo com a tela apagada entra na resposta em andamento | fix — quebra AC-003 — resolved |
| 4 | `CapturaService.kt` tela "igual" | Releitura por tempo começa do quadro mais novo: até 0,5 s (1 s se falta dica) a menos | fix — quebra AC-003 — resolved |
| 5 | `BancoDicas.kt` `triagem` | Interrupção deixa os blocos da triagem na fila; `close` espera por eles | PR — atraso curto ao parar, sem resultado errado |
| 6 | `CapturaService.kt` `outraRodada` | Cartas novas no meio da rodada: a resposta repetida entra com o tempo da recarga | fix — quebra AC-003 — resolved |
| 7 | `CapturaService.kt` `msDicas` | Dica reconhecida depois do OCR (parece texto e não é posição) fica fora do tempo das imagens; o total está certo | PR |
| 8 | `TemposTest.kt` | O teste da resposta descartada não passa pelo serviço | PR |
| 9 | `BancoDicasTest.kt` | Círculo vazio repete no logcat os tempos da dica anterior | PR — só medida de teste |
