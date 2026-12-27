# Code-review — android-pulos-estatisticas

## Rodada 1 — `xhigh origin/fase/27-android...HEAD` (5c4510d)

| # | Severidade | Local | Achado | Decisão |
| --- | --- | --- | --- | --- |
| 1 | important | CapturaService.kt:357 | Durante a recarga das cartas (segundos) o painel mantém a resposta da base velha | fix f9838d9: quebra AC-030 |
| 2 | important | MainActivity.kt:89 | Reabrir o app com a Activity viva (Voltar no Android 12+) não busca cartas novas | fix f9838d9: quebra AC-028 |
| 3 | important | Demo.kt:134 | Abrir a demonstração entre os dois renames da troca derruba o app | fix f9838d9: queda, "sem cair" da AC-030 |
| 4 | important | Cartas.kt:57 | Pacote que instala mas o motor não carrega troca a base boa | PR: mesma conferência do PC; pede pacote ruim publicado; o pacote seguinte conserta |
| 5 | important | Cartas.kt:60 | Processo morto entre os renames deixa a base só em `dados.velho` | PR: mesmo desenho do PC; a primeira tela baixa de novo; o histórico não fica nessa pasta |
| 6 | nit | Guia.kt:125 | Sem painel de treino se o painel real sai no passo 3 | PR |
| 7 | nit | hol/idiomas | "Start" é o rótulo do Android 14+; antes é "Start now" | PR |
| 8 | nit | Guia.kt:174 | Seta do topo e "Back" têm o mesmo nome no TalkBack | PR |
| 9 | nit | android.yml:9 | `projeto.json` não dispara o build do Android | PR |

## Achado do controller

| # | Severidade | Local | Achado | Decisão |
| --- | --- | --- | --- | --- |
| 10 | nit | painel em RESULTS | O painel aberto cobre o CONTINUE do jogo; um toque o encolhe | PR: a posição inicial já cobria essa área |

## Rodada 2 — `high 5c5efd1..HEAD` (85a9725)

| # | Severidade | Local | Achado | Decisão |
| --- | --- | --- | --- | --- |
| 11 | important | Cartas.kt:156 | "Update cards" mantém erro ou contagem velha depois de uma busca calada que deu certo | fix: revert f9838d9 (o trecho de `respondido`) |
| 12 | important | Cartas.kt:166 | A linha pode ficar presa em "Checking for new cards" | sai com o revert do 11 |
| 13 | pre_existing | Demo.kt:85 | Base que instala e não carrega derruba a demonstração | PR: mesma causa do 4 |
| 14 | pre_existing | Demo.kt:195 | Escudo da demonstração pode faltar se a pasta troca naquele instante | PR: janela de dois renames, só na demonstração |
| 15 | pre_existing | MainActivity.kt:138 | Voltar ao menu entre os dois renames mostra a primeira tela, e ela espera um "Continue" | PR: um toque sai dela; travar ali prenderia a thread da tela |
| 16 | nit | Cartas.kt:161 | Pacote publicado há menos de uma hora da última busca boa espera a próxima abertura | PR: escolha, para não ir à rede a cada volta; "Update cards" busca na hora |
| 17 | nit | DemoTest.kt:238 | O teste de reabrir usa a rede se o emulador já tem cartas baixadas | PR |

Falha avulsa: `parar_no_meio_do_carregamento_nao_derruba` falhou uma vez na API 30 ("esperei a notificação sumir"). Depois, 8 execuções seguidas de `CapturaTest` passaram ali, sem notificação sobrando ao fim de cada uma. Causa não achada.

## Rodada 3 — `high 85a9725..HEAD` (8fb2901)

Teto de dois fixes atingido e nenhum Critical: tudo vai para o PR.

| # | Severidade | Local | Achado | Decisão |
| --- | --- | --- | --- | --- |
| 18 | important | Cartas.kt:163 | O erro de "Update cards" some da linha quando a pessoa vai a outra tela e volta, porque uma busca calada começa | PR: o resultado aparece ao tocar, e a busca calada tenta de novo |
| 19 | pre_existing | Cartas.kt:158 | Se houve busca boa há menos de uma hora, o erro fica na linha até um novo toque | PR |
| 20 | pre_existing | Cartas.kt:175 | Tocar no instante em que uma busca acaba pode mostrar o resultado velho durante a nova | PR: janela mínima, só o texto da linha |
| 21 | pre_existing | CartasTest.kt:155 | O teste pode falhar se outro deixou uma busca de rede no ar | PR |
