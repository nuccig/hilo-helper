# Findings — android-instalador-download

Review: `code-review high origin/fase/27-android...e1a03ee`, mais o roteiro de ponta a ponta no emulador.
Régua: entra no fix só o que quebra um AC, grava dado errado, regride contra a base, ou expõe dado ou acesso.

| # | Severidade | Onde | Finding | Conferido | Decisão |
| --- | --- | --- | --- | --- | --- |
| 1 | important | `MainActivity.kt` `onResume` | "Start playing" do guia com o APK na espera: o app pede a captura e, em seguida, o instalador | reproduzido: os dois pedidos saem com 8 ms de diferença. O instalador ficou por baixo e a abertura automática se perdeu | **fix**: quebra AC-001 e AC-002. **resolved** |
| 2 | important | `Programa.kt` `espera` | o Android mata o processo depois do download, e a volta ao menu não abre o instalador | reproduzido com `am kill` | **fix**: quebra AC-002. **resolved** |
| 3 | important | `Programa.kt` `abrir` | o APK some do cache antes da volta, e o instalador abre com um arquivo que não existe | leitura; e o Android apagou de verdade o cache do app neste emulador, com o disco a 92% | **fix**: erro que a base não tinha. **resolved** |
| 4 | nit | `MainActivity.kt` `onResume` | sem uma permissão, a primeira tela aparece e o instalador abre por cima dela | reproduzido | **fix**: quebra AC-001. **resolved** |
| 5 | nit | `BaixarService.kt` | a notificação fica no idioma antigo se a pessoa troca o idioma durante o download | leitura | PR |
| 6 | important | `Programa.kt` `pasta` | com pouco espaço livre, o Android apaga o cache do app, também no meio do download. A linha diz que falhou | visto no roteiro: `installd: Purging .../HiLo-Helper-1.4.0.apk.parte` | PR: a pasta já era o cache no #48. Trocar de pasta muda o que o achado 10 do #48 deixou de fora |

## Depois do primeiro fix (`9da8ab8`)

Review: `code-review high e1a03ee..9da8ab8`.

| # | Severidade | Onde | Finding | Conferido | Decisão |
| --- | --- | --- | --- | --- | --- |
| 7 | important | `MainActivity.kt` `startActivityForResult` | a marca "saindo" vem depois do pedido da outra tela: o download que termina nesse instante ainda abre o instalador | leitura | **fix**: quebra AC-001. **resolved** |
| 8 | important | `Programa.kt` `retomar` | num processo novo, o instalador abre a versão que a pessoa pediu, mesmo se a busca já achou outra mais nova ou se o release foi retirado | leitura | PR: é a versão que ela pediu, conferida pelo sha256; não quebra AC |
| 9 | important | `MainActivity.kt` `startActivityForResult` | com o app fixado na tela, o Android recusa o navegador sem pausar o menu, e "saindo" fica ligado | leitura | **fix: revert do trecho em 9da8ab8**: sai a sobrescrita geral; a marca fica só nas telas do próprio app. **resolved** |
| 10 | important | `Programa.kt` `buscar` | busca pedida durante a retomada, sem internet, troca "Update to version X" por "sem internet" | leitura | **fix**: quebra AC-002. **resolved** |

## Depois do segundo fix (`5446a52`)

Review: `code-review high 9da8ab8..5446a52`. O teto de dois fixes foi atingido e nenhum achado é crítico: todos vão para o PR.

| # | Severidade | Onde | Finding | Conferido | Decisão |
| --- | --- | --- | --- | --- | --- |
| 11 | important | `MainActivity.kt` `navegar` | o download que termina no instante entre o toque em um link e a pausa do menu abre o instalador por cima do navegador | leitura | PR |
| 12 | important | `MainActivity.kt` `sair` | toque duplo muito rápido em um item do menu pode deixar a marca ligada: o instalador não abre naquela volta, só na seguinte. O toque na linha também não abre até lá | leitura | PR |
| 13 | nit | `Programa.kt` `buscar` | uma busca antiga que falha depois pode trocar "Update failed" por "Update to version X" | leitura | PR |
