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
