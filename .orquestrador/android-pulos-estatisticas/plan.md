---
title: Android skips, run summary, stats, guide, what's new and new cards - technical plan
status: approved
spec: spec.md
created: 2026-12-26
---

# Plan — Pulos, resumo da run, estatísticas, guia, novidades e cartas novas

## Abordagem

`Runs.kt` é o porte de `Runs` e `resumir`. O serviço o chama a cada leitura, como `Laco.run`, e entrega o `Fim` ao painel.
Cada tela nova é uma `Activity` pequena com a anatomia de `Tela`, que sai de `MainActivity.kt` e ganha a barra de voltar.
O menu continua em `MainActivity`, que também decide o que abre sozinho e busca as cartas.

## Componentes

| Arquivo (`android/app/src/main/kotlin/`) | O que é | Task |
| --- | --- | --- |
| `hol/idiomas/*.json`, `site/idiomas/*.json` | frases novas; novidades do Android na 1.4.0 | 001 |
| `Runs.kt` | `Fim`, `Runs`, `resumir`, `tituloFim`, `fraseFim`, `duracao`, `milhar`, `decimal`, data | 002 |
| `Tela.kt`, `Estatisticas.kt` | a moldura comum com voltar; os números e as runs recentes | 003 |
| `CapturaService.kt`, `Painel.kt`, `Demo.kt` | a run no laço, o cartão de fim, a notificação por estado | 004 |
| `Guia.kt`, `Painel.kt` (janela do app), `MainActivity.kt` | os três passos, o painel de exemplo, a primeira vez | 005 |
| `Novidades.kt`, `Cartas.kt`, `CapturaService.kt`, `MainActivity.kt`, Gradle, `android.yml` | novidades, cartas novas, intervalo crescente, menu completo | 006 |

## Dados e contratos

- **Histórico.** `filesDir/runs.csv`, com `;`, as colunas de `Runs.COLUNAS` sem `estimado`: no Android nenhuma run é estimada. Mesma leitura tolerante do PC. `Runs.versao` é um estado do Compose que muda a cada gravação: a tela aberta se redesenha (AC-016).
- **Vida da run.** `Runs` pertence ao serviço, não à sessão: "Start again" continua a contagem (AC-004). Parar pelo X e começar de novo no meio da run conta só o que veio depois, como fechar o app no PC.
- **Demonstração.** Enquanto a tela `Demo` está visível, o laço não chama `Runs.ver`.
- **Painel.** `Painel.fim(f)` guarda o resumo. `estado(s)` não o apaga quando `s` está em `SEGURA_RESUMO`; `mostrar` e `parou` apagam.
- **Estatísticas pelo painel.** `Estatisticas` tem `taskAffinity=""`. O serviço a abre com `NEW_TASK`: vira uma tarefa própria, e Voltar mostra o jogo. O menu a abre sem a flag, na mesma tarefa.
- **Notificação.** O título sai do estado: sem sessão, `android.parou.titulo` ou `estado.erro_carregar.titulo`; com sessão, `android.servico.titulo`. `avisar` não publica depois de `onDestroy`, e `onDestroy` termina com `cancel(AVISO)`.
- **Preferências.** `guia_visto` e `versao_vista` em `preferencias`. `abreAoIniciar` é o porte da função do PC, pura e testada.
- **Guia.** É aberto por `MainActivity` com `registerForActivityResult`. `RESULT_OK` é "Start playing": quem confere se está tudo pronto é `abrirSePronto`, que já existe.
- **Painel de exemplo.** `Painel` ganha o tipo da janela como parâmetro. O guia usa uma janela da própria `Activity`, que não pede permissão. Com a leitura ligada ele não cria painel.
- **Novidades.** `site/idiomas/*.json` tem os mesmos nomes de `hol/idiomas/*.json`. Uma tarefa `Sync` do Gradle os copia para `site/` dentro de uma pasta gerada de assets. A função recebe a versão como parâmetro, com `BuildConfig.VERSAO` de padrão: o teste pede a 1.4.0.
- **Cartas.** Uma trava só para a troca da pasta: `instalarCartas` a segura enquanto renomeia, e o serviço enquanto carrega o `Ajudante` ou o recarrega. O download fica fora dela, senão a leitura esperaria a rede. Depois da troca, o serviço marca `recarregar` e volta a leitura do zero, como o `cap = None` do PC.
- **Intervalo.** 5 s, dobra a cada falha, teto de 300 s. Voltar à tela recomeça em 0.

## Decisões técnicas

- **CSV, não SQLite:** é o formato do PC, cresce uma linha por run e dá para reaproveitar os casos de `testar_placar`.
- **Activities, não navegação dentro de uma tela:** o Voltar do sistema funciona sem código, e a de estatísticas precisa de tarefa própria.
- **Sem dependência nova.** **Sem ADR:** o repositório não tem `docs/adr`.
- **Fora do porte:** `explicar_fim`, `chance_da_carta`, `fim.marco`, confete.

## Trade-offs

Nenhum em aberto. O dono decidiu D1 a D3 na spec.

## Riscos

- O painel pode cobrir o recorde na tela RESULTS → o resumo só sairia ao deixar a tela. O controller mede numa run de verdade.
- A correção do 17 já falhou uma vez no Android 11 → a task 004 testa a regra, e o verify roda `CapturaTest` na API 30 antes do review.
- `MainActivity` passa a abrir o guia sozinha → os testes que abrem o menu gravam `guia_visto` antes.
- Dois emuladores ligados já travaram o pedido de captura → um carregado por vez.
- Mudar `site/idiomas/` publica o site no merge da fase na `main` → as chaves da 1.4.0 não são citadas em `index.html`, então nada muda na página.

## Tasks e cobertura

Serial Lock: `MainActivity.kt`, `Painel.kt`, `CapturaService.kt`, `AndroidManifest.xml` e `TelasTest.kt` são tocados por mais de uma task, e só há um emulador e uma árvore para compilar.
Ordem: 001 e 002 em paralelo (escopos disjuntos; a 001 não usa Gradle), depois 003 → 004 → 005 → 006.
Sem esqueleto: as integrações (captura, painel, cartas) já existem desde a #22.

| Task | ACs |
| --- | --- |
| 001-textos | 037, 040 |
| 002-runs | 001, 002, 005, 017, 018 |
| 003-estatisticas | 014, 015, 016, 037 |
| 004-fim-no-painel | 003, 004, 005, 006, 007, 008, 009, 010, 011, 012, 033, 034, 039 |
| 005-guia | 019, 020, 021, 022, 023, 024, 037 |
| 006-novidades-e-cartas | 025, 026, 027, 028, 029, 030, 031, 032, 035, 040 |
| controller | 013, 036, 038, 039 |

## Verificação

1. Gate do repositório.
2. Suíte inteira no AVD `hilo` (API 35), com `pedidoReal=true`.
3. `CapturaTest`, `PainelTest` e `RunsTest` num AVD temporário da API 30, com o `hilo` parado.
4. Por cima: instalar, gravar runs, idioma e guia visto, compilar com `VERSAO` 1.4.0 (temporário, nunca commitado) e instalar com `adb install -r`. Tudo continua, e as novidades abrem uma vez.
5. Uma run de verdade até RESULTS.
6. Lista de arquivos do app antes e depois.
7. Capturas nos 5 idiomas, olhadas uma a uma, ao lado das da #21.
8. CI do PR.
