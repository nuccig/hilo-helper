# Findings — android-apk-atualizacao

Review: `code-review xhigh origin/fase/27-android...1f6b120`, mais o roteiro de ponta a ponta no emulador.
Régua: entra no fix só o que quebra um AC, grava dado errado, regride contra a base, ou expõe dado ou acesso.

| # | Severidade | Onde | Finding | Conferido | Decisão |
| --- | --- | --- | --- | --- | --- |
| 1 | important | `.github/workflows/build.yml:271` | PR de branch do repositório recebe os Secrets e publica por 7 dias um APK de código não revisado com a assinatura definitiva | leitura do passo; o repositório é público | **fix**: expõe acesso, e o dono pediu assinatura de debug em PR. **resolved** |
| 2 | important | `Programa.kt:203` | o instalador abre por cima do jogo se o download termina com a leitura ligada | reproduzido no emulador | PR: não quebra AC nem dado |
| 3 | important | `.github/workflows/build.yml:267` | a assinatura roda na mesma máquina depois do build; dependência comprometida poderia ler a chave | leitura; hipótese de dependência maliciosa | PR; o comentário que prometia isolamento é corrigido junto com o 1 |
| 4 | important | `Programa.kt:148` | "Tap to try again" repete a oferta guardada; se o release mudou, falha até o processo morrer ou a próxima busca | leitura | PR: caso raro |
| 5 | important | `Programa.kt:203` | com o app fora da tela e sem leitura, o Android 15 corta a rede em cerca de 5 s e o download recomeça do zero | reproduzido no emulador (`Software caused connection abort`) | PR: o app avisa e deixa tentar de novo (AC-014) |
| 6 | nit | `assinar_apk.sh:46` | nada compara o certificado com uma impressão digital esperada | leitura; a chave ainda não existe | PR: ação depois de criar a chave |
| 7 | nit | `Programa.kt:79` | release sem `digest` vira oferta que sempre falha | leitura | PR |
| 8 | nit | `.github/workflows/build.yml:351` | rascunho já criado não atualiza as notas quando o APK chega depois | conhecido desde a task 002; igual ao macOS | PR |
| 9 | nit | `ProgramaTest.kt:45` | uma busca deixada por teste anterior pode atrapalhar o seguinte | leitura; não ocorreu nas runs | PR |
| 10 | nit | `Programa.kt:130` | versões baixadas e não instaladas se acumulam, 75 MB cada, no cache | leitura | PR |
| 11 | nit | `README.md:102` | o texto diz que só no Mac o item se chama "Tell me what broke"; no Android também | leitura | PR |

## Depois do fix (`6a21185`)

Review: `code-review high 1f6b120..6a21185`. O finding 1 deixa de publicar por acidente um APK de PR com a assinatura definitiva. Ele não impede quem tem permissão de escrita de mudar o workflow numa branch (finding 12).

| # | Severidade | Onde | Finding | Decisão |
| --- | --- | --- | --- | --- |
| 12 | pre_existing | `.github/workflows/build.yml:272` | quem tem permissão de escrita pode mudar o workflow na própria branch e ler os Secrets | PR: ação do dono, Environment restrito a tags `v*` |
| 13 | pre_existing | `.github/workflows/build.yml:148` | o macOS passa os Secrets a runs de PR, como o Android passava | PR: já existia, fora do escopo |
| 14 | nit | `.github/workflows/build.yml:272` | Secret errado só aparece na tag | PR |
| 15 | nit | `README.md:265` | o texto cita só o fork como build de debug; todo PR também é | PR |
