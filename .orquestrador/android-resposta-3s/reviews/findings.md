# Findings — android-resposta-3s

Review 1: `code-review xhigh origin/main...HEAD`, 2026-12-30. Nove achados, por leitura do código.

| # | Local | Achado | Decisão |
| --- | --- | --- | --- |
| 1 | `Tempos.kt` `ler` | Leitura que falha com a rodada na tela (`sem_numero`, `erro_leitura`) recomeça a conta: a resposta lenta aparece como rápida | fix — quebra AC-003 — resolved, depois `fix: revert 1c22c11` (ver 10); reabre e vai para o PR |
| 2 | `CapturaService.kt` `aoMudar` | Um arraste do painel conta dezenas de mudanças | fix — quebra AC-001 — resolved |
| 3 | `CapturaService.kt` `semTela` | O tempo com a tela apagada entra na resposta em andamento | fix — quebra AC-003 — resolved |
| 4 | `CapturaService.kt` tela "igual" | Releitura por tempo começa do quadro mais novo: até 0,5 s (1 s se falta dica) a menos | fix — quebra AC-003 — resolved |
| 5 | `BancoDicas.kt` `triagem` | Interrupção deixa os blocos da triagem na fila; `close` espera por eles | PR — atraso curto ao parar, sem resultado errado |
| 6 | `CapturaService.kt` `outraRodada` | Cartas novas no meio da rodada: a resposta repetida entra com o tempo da recarga | fix — quebra AC-003 — resolved |
| 7 | `CapturaService.kt` `msDicas` | Dica reconhecida depois do OCR (parece texto e não é posição) fica fora do tempo das imagens; o total está certo | PR |
| 8 | `TemposTest.kt` | O teste da resposta descartada não passa pelo serviço | PR |
| 9 | `BancoDicasTest.kt` | Círculo vazio repete no logcat os tempos da dica anterior | PR — só medida de teste |

Review 2: `code-review high 1c22c11..954b9b2` (só o fix), 2026-12-30.

| # | Local | Achado | Decisão |
| --- | --- | --- | --- |
| 10 | `Tempos.kt` `falhou` | Criado pelo fix do 1: uma pergunta sem resposta que falhou passa o tempo dela para a pergunta seguinte | `fix: revert 1c22c11`, só o trecho do achado 1 — resolved |
| 11 | `CapturaService.kt` | `sem_pergunta` ou `procurando` no meio de uma rodada recomeça a conta, como no 1 | PR — mesmo limite do 1; segurar a conta traz o 10 de volta |
| 12 | `Tempos.kt` | Cartas novas com a pergunta ainda sem resposta: a conta recomeça depois da recarga | PR — raro |
| 13 | `CapturaService.kt` | `geracao` lida duas vezes: troca da demonstração junto com cartas novas pode passar sem limpar a marca | PR — só na demonstração, corrida rara |
| 14 | `TemposTest.kt` | O teste das cartas novas não passa pelo serviço | PR |

Review 3: `code-review high 954b9b2..3d03754` (só o segundo fix), 2026-12-30. Repetiu 1/11, 12 e 13, sem mudança de decisão. Nenhum Critical. Teto de dois fixes atingido.

| # | Local | Achado | Decisão |
| --- | --- | --- | --- |
| 15 | `Tempos.kt` `pronta` | Rodada seguinte com o mesmo atributo e o mesmo número da última respondida: a resposta aparece no painel, mas fica fora da lista de tempos | PR — falta uma linha, nenhum número errado |
| 16 | `TemposTest.kt` | O teste do achado 10 passaria também no código com o defeito | PR |

Review 4: `code-review high 5201d62..3cfdfc7` (OCR), 2026-12-30.

| # | Local | Achado | Decisão |
| --- | --- | --- | --- |
| 17 | `Ocr.kt` `reconhecerNovas` | Linha mal lida ficava guardada enquanto os pixels não mudassem | fix — só guarda confiança de 0,9 ou mais — resolved; erro com confiança alta ainda se repete |
| 18 | `CapturaService.kt` | Com a tela parada e menos de 3 dicas, o laço relê sem pausa até `INSISTIR` (cerca de 1 s) | PR — não muda a resposta |
| 19 | `OcrTest.kt` | O teste novo só comparava os textos | fix — compara as caixas também — resolved |

Reviews 5 a 7: `code-review high` em `60fe9f4..168087d`, `168087d..5468cd8` e `60fe9f4..75a2bfa` (espera a tela parar), 2026-12-30. Nenhum Critical.

| # | Local | Achado | Decisão |
| --- | --- | --- | --- |
| 20 | `CapturaService.kt` `Movimento` | A tela que nunca para pagava 0,6 s em toda leitura | fix — uma vez, até a tela parar — resolved; volta a pagar quando o painel muda de tamanho |
| 21 | `CapturaService.kt` | A pergunta aparece um quadro antes da aba, e a leitura começava ali. Visto na sonda | fix — espera a tela toda — resolved |
| 22 | `CapturaService.kt` `Movimento` | Transição de mais de 0,6 s: a leitura começa no meio dela | PR — acontece ao abrir a partida; pior caso real medido 2,4 s |
| 23 | `CapturaService.kt` | Sem quadro novo por 80 ms no meio do deslize, a tela conta como parada | PR — não visto; custa uma leitura |
| 24 | `CapturaService.kt` | Tela sem rodada com algo piscando: relê sem esperar 0,5 s | PR — gasta mais bateria |
| 25 | `Tempos.kt` | O tempo do relato pode sair até uns 0,6 s maior | PR — erra para mais |
| 26 | `CapturaService.kt` | A resposta anterior fica até 0,6 s a mais na tela | PR — some na revelação, antes da pergunta seguinte |
