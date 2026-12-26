---
title: Android capture, floating panel and demo - technical plan
status: approved
spec: spec.md
created: 2026-12-25
---

# Plan — Captura, painel flutuante e demonstração no Android

## Abordagem

O app continua num módulo só, `:app`. As telas e o painel usam Jetpack Compose. O Kotlin espelha os nomes do Python: quem muda o PC acha o
lugar no Android. Um serviço guarda a captura, a thread de leitura e o painel. A leitura é o laço de `Laco.run`
(`hol/app.py`): miniatura para saber se a tela mudou, `Ajudante.analisar`, `Firme`, painel. As telas só pedem permissão,
baixam as cartas e ligam o serviço.

A demonstração desenha a rodada na tela, e a captura de verdade a lê. Assim o caminho inteiro é testado sem o jogo.

## Componentes

| Arquivo (`android/app/src/main/kotlin/`) | O que é | Task |
| --- | --- | --- |
| `Leitor.kt`, `Ajudante.kt`, `Ocr.kt`, `BancoDicas.kt` | os seis achados do PR #35 | 001 |
| `hol/idiomas/*.json`, `hol/testes.py` | frases do Android nos 5 idiomas; o gate confere as chaves que o Kotlin cita | 002 |
| `Textos.kt`, `Estilo.kt`, `Cartas.kt`, `Ajuda.kt`, `MainActivity.kt`, manifesto, `build.gradle.kts`, fontes | textos, cores, download das cartas, link do bug, primeira tela e menu | 003 |
| `Quadro.kt`, `Firme.kt`, `PedirCaptura.kt`, `CapturaService.kt`, `Painel.kt` (provisório) | consentimento, serviço, conversão do quadro, laço, espera | 004 |
| `Painel.kt`, `Explicar.kt` | o painel aprovado: estados, gestos, X, discos das dicas | 005 |
| `Demo.kt`, teste de ponta a ponta, `README.md` | rodadas inventadas e o caminho inteiro | 006 |

## Dados e contratos

- **Textos.** `hol/idiomas/` entra como asset. `<chave>.android` ganha de `<chave>`, como o `.mac` no PC. Frase só do Android começa com `android.`.
- **Versão e links.** O Gradle lê `VERSAO` de `hol/__init__.py` e `projeto.json`, e os põe em `BuildConfig`.
- **Cartas.** `filesDir/dados`, no formato de `hol/rede.py` `instalar_cartas`: baixa em memória, confere o sha256, abre em `dados.novo`, troca a pasta.
- **Quadro.** `ImageReader` RGBA → `Mat` BGR, respeitando `rowStride`. Os retângulos do painel e do X ficam pretos. Nada passa por arquivo.
- **Quadro velho.** Cada mudança do painel grava a hora. O laço descarta quadro anterior à hora mais uma folga e o painel se redesenha depois dela, para forçar um quadro novo numa tela parada.
- **Fim da sessão.** X ou Parar encerra tudo. `onStop` do Android troca o painel para `stopped`, sem captura.

## Decisões técnicas

- **Captura de tela inteira:** `MediaProjectionConfig.createConfigForDefaultDisplay()` no Android 14+. O fabricante pode ignorar isso.
- **Rotação:** `onCapturedContentResize` no 14+, `onConfigurationChanged` do serviço antes dele. Os dois chamam o mesmo `resize`.
- **"Start again":** o painel visível e a permissão de sobrepor deixam o app abrir a tela de consentimento.
- **Compose.** Plugin `org.jetbrains.kotlin.plugin.compose` 2.2.21, igual ao Kotlin. BOM `2025.08.00` (Compose 1.9.0), a versão que aceita `compileSdk 35`. `foundation` e `activity-compose` 1.10.1; a 1.11.0 pede `compileSdk 36`. Sem Material, sem Navigation, sem ViewModel.
- **Painel no serviço.** `ComposeView` numa janela do `WindowManager`. Fora de uma `Activity` ela precisa de `LifecycleOwner` e `SavedStateRegistryOwner` na árvore. O arraste move a janela, não o conteúdo.
- **Sem ADR.** O repositório não tem `docs/adr`.

## Trade-offs (decididos pelo dono em 2026-12-25)

| # | Opções | Decisão |
| --- | --- | --- |
| T1 | Views do Android, sem dependência; ou Jetpack Compose | **Compose.** Código de tela mais curto para a #23. O custo aceito: bibliotecas novas, APK maior e ligações extras no serviço |
| T2 | Fontes do site convertidas para TTF (180 KB); ou a fonte do Android | As do site: é o que a #21 aprovou. O Android não abre woff2. O russo usa a fonte do sistema, porque nenhuma das duas tem cirílico |
| T3 | Teste de ponta a ponta também no CI; ou só no emulador local | No CI, com a permissão dada por comando. O pedido do Android é testado só localmente. Se o CI ficar instável, o teste vira local e o PR diz |

## Riscos

- O comando que dá a permissão de captura pode não valer no Android 15 → a task 004 mede primeiro; sem ele, o teste toca no pedido.
- O Android pode derrubar o serviço quando a captura acaba → a task 004 mede `stopped` antes de o painel final existir.
- O Compose traz bibliotecas de carona → a task 003 confere permissões e serviços no manifesto final e mede o APK antes e depois.
- O emulador do CI é lento → prazo folgado no teste e só três rodadas.
- Emulador bloqueado encerra a captura → acordar antes de cada roteiro.

## Tasks e cobertura

001 e 002 em paralelo: os arquivos são disjuntos e a 002 não usa Gradle nem emulador. Depois, em série: 003 → 004 → 005 → 006.

| Task | ACs |
| --- | --- |
| 001-achados-do-leitor | 001 a 006 |
| 002-textos | 031 |
| 003-telas-e-cartas | 007 a 010, 028 a 030 |
| 004-captura | 011 a 019, 021, 026 |
| 005-painel | 022 a 025, 027 |
| 006-demo-ponta-a-ponta | 020, 032 |
| controller | 033, 034 |

## Verificação

1. Gate do repositório.
2. `connectedDebugAndroidTest` no AVD `hilo`: testes da #20 (25) mais os novos.
3. Roteiro no emulador com o pedido de verdade: aceitar, recusar, parar no X, parar na notificação, bloquear a tela, girar.
4. Lista de arquivos do app depois de uma sessão, contra a de antes.
5. Capturas de cada estado e tela, olhadas uma a uma.
6. A rodada de verdade, sem palpite.
7. CI do PR.
