# Findings — android-captura-painel

## Rodada 1 — `code-review xhigh origin/fase/27-android...HEAD` (4d60175)

| # | Severidade | Local | Achado | Decisão |
| --- | --- | --- | --- | --- |
| 1 | important | `CapturaService.kt:287`, `:372` | Quando a leitura não carrega ou morre, a sessão e a captura ficam ligadas. "Start reading" não faz nada. | fix: quebra AC-028; a captura fica ligada sem uso. Conferido: `lendo` só olha `sessao`, e nenhum dos dois `catch` a solta |
| 2 | important | `CapturaService.kt:275` | O erro de carregar se perde se a demonstração chamou `recomecar()` antes. O painel fica em "Getting ready". | fix: mesma causa do 1, mesmo trecho. Conferido: `feita` só é relida depois do carregamento |
| 3 | important | `CapturaService.kt:145`, `:224` | Um quadro antigo pode receber os retângulos novos. O painel aberto vai para o leitor. | fix: quebra AC-014. Conferido: `apagados` é gravado antes de `mudouEm`, sem trava, e lido depois da conversão |
| 4 | important | `CapturaService.kt:266` | Antes do Android 14, a captura pode ficar com o tamanho da rotação anterior. | Não procede: a rotação passou no Android 11 de verdade (`girarEVoltarDaUmaRespostaNova`, API 30) e com o caminho antigo forçado na API 35 |
| 5 | important | `Cartas.kt:37` | Um pacote com sha256 certo e sem imagens é instalado e nunca trocado. | PR: o pacote é o nosso, com sha256, e a conferência é a mesma do PC (`hol/rede.py`) |
| 6 | nit | `CapturaService.kt:259` | Depois do fim da captura, a notificação ainda diz que o app lê a tela. | PR: `fix: revert 4b84190` (o trecho volta ao estado desse commit; saiu o que fb60994 trouxe). O fix 1 publicava uma notificação órfã ao parar no Android 11 (AC-016), achado na suíte em API 30. O achado reabre: nit, nenhum AC |
| 7 | nit | `Demo.kt:106` | Se o Android mata o processo, a demonstração volta sem captura. | PR: fechar e abrir resolve; nenhum AC |
| 8 | nit | `MainActivity.kt:190` | Pacote que baixa e não instala é baixado de novo a cada 5 s. | PR: AC-010 pede a nova tentativa; o intervalo crescente fica para a #23, que mexe na busca de cartas |
| 9 | nit | `android.yml` | `projeto.json` e `.github/ISSUE_TEMPLATE` não disparam o job Android. | PR: não muda o app; fica para a #24 |
| 10 | nit | `PedirCaptura.kt:23` | "Start reading" com a leitura ligada não reage. | fix: quebra AC-028 ("nenhum item fica sem reação"). Conferido: `finish()` sem mais nada |
| 11 | nit | `Demo.kt:117` | Ao fechar a demonstração com a leitura já ligada, a resposta inventada fica no painel por 1,5 a 2 s. | PR: a leitura seguinte a tira; nenhum AC |

## Rodada 2 — `code-review high 4b84190..HEAD` (3e1ce45), depois do fix 1

| # | Severidade | Local | Achado | Decisão |
| --- | --- | --- | --- | --- |
| 12 | important | `CapturaService.kt:295`, `Demo.kt:95` | Se o leitor falha antes de o pedido da captura voltar à demonstração, ela se fecha e deixa o painel com o erro. | PR: exige falha em milissegundos, com base ou biblioteca quebrada; o X e a notificação param tudo. Reverter reabre o 1, que quebra AC-028 |
| 13 | pre_existing | `CapturaService.kt:295` | Falha ao carregar com o painel encolhido não aparece no ponto. | PR: abrir o painel mostra o erro |
| 14 | nit | `CapturaService.kt:380` | Quando a leitura morre por erro nosso, o painel diz que o Android encerrou a captura. | PR: pede frase nova nos 5 idiomas |
| 15 | nit | `PedirCaptura.kt:24` | "Start reading" logo depois do pedido, antes de a tela dele ser destruída, não abre o painel. | PR: dura uma fração de segundo |
| 16 | nit | `CapturaTest.kt:203` | O teste da falha ao carregar supõe que a carga ainda corre. | PR: o CI mostra se é instável |

## Rodada 3 — `code-review high 3e1ce45..HEAD` (62293c2), depois do fix 2

Teto de dois fixes atingido. Nenhum achado é Critical.

| # | Severidade | Local | Achado | Decisão |
| --- | --- | --- | --- | --- |
| 17 | important | `CapturaService.kt:412` | O achado 6 voltou: depois do fim da captura, a notificação ainda diz que o app lê a tela. | PR: texto errado, sem AC. Correção sugerida: título pelo estado e `cancel(AVISO)` no `onDestroy`, conferidos na API 30 |
| 18 | pre_existing | `CapturaService.kt:74` | Trocar o idioma no mesmo instante em que a leitura para pode deixar uma notificação órfã. | PR: a janela é de uma mensagem na fila; a mesma correção do 17 resolve |
| 19 | nit | `CapturaTest.kt:201` | Nenhum teste confere as sobras depois de uma sessão que acabou sozinha. | PR: `liga_le_um_quadro_…` pegou o defeito na API 30, mas o CI só roda a 35 |
| 20 | nit | `findings.md` | Registros em conflito entre si. | Corrigido nos artefatos |
