# Findings — android-captura-painel

## Rodada 1 — `code-review xhigh origin/fase/27-android...HEAD` (4d60175)

| # | Severidade | Local | Achado | Decisão |
| --- | --- | --- | --- | --- |
| 1 | important | `CapturaService.kt:287`, `:372` | Quando a leitura não carrega ou morre, a sessão e a captura ficam ligadas. "Start reading" não faz nada. | fix: quebra AC-028; a captura fica ligada sem uso. Conferido: `lendo` só olha `sessao`, e nenhum dos dois `catch` a solta |
| 2 | important | `CapturaService.kt:275` | O erro de carregar se perde se a demonstração chamou `recomecar()` antes. O painel fica em "Getting ready". | fix: mesma causa do 1, mesmo trecho. Conferido: `feita` só é relida depois do carregamento |
| 3 | important | `CapturaService.kt:145`, `:224` | Um quadro antigo pode receber os retângulos novos. O painel aberto vai para o leitor. | fix: quebra AC-014. Conferido: `apagados` é gravado antes de `mudouEm`, sem trava, e lido depois da conversão |
| 4 | important | `CapturaService.kt:266` | Antes do Android 14, a captura pode ficar com o tamanho da rotação anterior. | PR: não reproduziu. Com o caminho antigo forçado na API 35, o tamanho veio certo nas duas rotações |
| 5 | important | `Cartas.kt:37` | Um pacote com sha256 certo e sem imagens é instalado e nunca trocado. | PR: o pacote é o nosso, com sha256, e a conferência é a mesma do PC (`hol/rede.py`) |
| 6 | nit | `CapturaService.kt:259` | Depois do fim da captura, a notificação ainda diz que o app lê a tela. | fix junto do 1: a correção do 1 cria um segundo caminho para este estado |
| 7 | nit | `Demo.kt:106` | Se o Android mata o processo, a demonstração volta sem captura. | PR: fechar e abrir resolve; nenhum AC |
| 8 | nit | `MainActivity.kt:190` | Pacote que baixa e não instala é baixado de novo a cada 5 s. | PR: AC-010 pede a nova tentativa; o intervalo crescente fica para a #23, que mexe na busca de cartas |
| 9 | nit | `android.yml` | `projeto.json` e `.github/ISSUE_TEMPLATE` não disparam o job Android. | PR: não muda o app; fica para a #24 |
| 10 | nit | `PedirCaptura.kt:23` | "Start reading" com a leitura ligada não reage. | fix: quebra AC-028 ("nenhum item fica sem reação"). Conferido: `finish()` sem mais nada |
| 11 | nit | `Demo.kt:117` | Ao fechar a demonstração com a leitura já ligada, a resposta inventada fica no painel por 1,5 a 2 s. | PR: a leitura seguinte a tira; nenhum AC |
