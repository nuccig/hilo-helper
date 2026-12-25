# Findings — code-review xhigh origin/main...HEAD (4280200)

Decisão comum: nenhum quebra um AC medido, e o código é descartável. Nenhum fix.
Vale levar F1, F2 e F3 para a sub-issue de captura do app real.

| # | Sev. | Local | Achado | Decisão |
| --- | --- | --- | --- | --- |
| F1 | important | CapturaService.kt:184 | CAPTURAR pode gravar um quadro anterior ao último PAINEL ou resize e logar ok | sem fix. Não afetou a medição: jogo1.png tem 0 px do painel, jogo4.png mostra a tela nova |
| F2 | important | CapturaService.kt:74 | API 30-33 não trata rotação | sem fix. A medição foi em API 35, em retrato |
| F3 | nit | CapturaService.kt:231 | PAINEL ok loga o pedido, não a posição nem a visibilidade reais | sem fix. A visibilidade foi medida nos pixels |
| F4 | nit | CapturaService.kt:203 | carimbo em ms no toque e em ns no quadro | sem fix |
| F5 | nit | CapturaService.kt:129 | createVirtualDisplay nulo não é tratado | sem fix |
| F6 | nit | CapturaService.kt:97 | falha em startForeground pode virar crash (não reproduzido) | sem fix |
| F7 | nit | MainActivity.kt:47 | toque duplo pode abrir dois pedidos (não reproduzido) | sem fix |
| F8 | nit | README.md:12 | comando de build sem .\ nem cd | sem fix |
| F9 | nit | README.md:22 | adb pull no Git Bash precisa de MSYS_NO_PATHCONV=1 | sem fix |
| F10 | nit | gradlew:1 | sem bit de execução | sem fix |
