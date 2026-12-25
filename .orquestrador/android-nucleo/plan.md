---
title: Android nucleus - technical plan
status: approved
spec: spec.md
created: 2026-12-25
---

# Plan — Núcleo Android

## Abordagem

Um módulo Gradle, `:app`, em `android/`. O Kotlin espelha os arquivos e os nomes do Python, para que uma
mudança no PC tenha lugar óbvio no Android. O PC é o oráculo: `android/preparar.py` importa `hol`, roda o
leitor de verdade e grava as entradas e os resultados, por etapa. Os testes instrumentados comparam.

Nada gerado entra no git. No CI, o job gera tudo de novo com as cartas atuais. Assim uma base de cartas nova
não deixa golden velho, e uma mudança em `hol/visao.py` sem porte deixa o Android vermelho.

## Componentes

| Caminho | O que é | Task |
| --- | --- | --- |
| `android/settings.gradle.kts`, `android/app/build.gradle.kts`, wrapper, manifesto | projeto: AGP 8.11.1, Kotlin 2.2.21, Gradle 8.13, JDK 17 (combinação provada na #19) | 001 |
| `android/preparar.py` | copia os 2 modelos do pacote `rapidocr`, empacota as cartas (`hol.dados.empacotar`) e grava os golden | 001 |
| `.github/workflows/android.yml` | job experimental: Python, `preparar`, build, emulador | 001 |
| `Ocr.kt` | porte do RapidOCR: reconhecimento na 001, detecção na 003 | 001, 003 |
| `Motor.kt` | porte de `hol/motor.py` | 002 |
| `BancoDicas.kt` | porte de `BancoDicas` | 004 |
| `Leitor.kt`, `Ajudante.kt` | porte de `Leitor` e de `Ajudante.analisar` | 005 |

Pacote Kotlin: `io.github.nuccig.hilohelper`. Testes em `app/src/androidTest`.

## Dados e contratos

`android/gerado/` (ignorado pelo git):

- `app/modelos/*.onnx`: vira asset do app. `hol/referencias` entra como asset pelo caminho, sem cópia no git.
- `teste/cards.zip`, `teste/ouro/*.json`, `teste/ouro/img/*.png`: viram assets só do APK de teste.
- `teste/ouro/manifesto.json`: contagem de cada grupo, contada na fonte. O teste exige a mesma contagem.

Golden por etapa: um erro aponta a etapa, não só a resposta final.

| Grupo | Conteúdo |
| --- | --- |
| recortes (39) | parece texto, texto lido, 5 melhores notas, dica final; clubes também sem o clube na base |
| desenhadas (9) | ouro/bronze, Heritage/Upgraded com a arte da base em 2 opacidades, e a mistura em dúvida |
| rodadas (3 + 2) | recorte útil, círculos, caixas do OCR, números, dicas, conselho; a 4ª tem barras pretas, a 5ª tem 1080 px de largura, como um celular |
| ocr (4) | caminhos do OCR fora das rodadas: tira larga, redução, texto em pé, lado maior que 2000 px |
| placar e círculos | casos de `testar_placar` e `testar_circulos` |
| conta | grade de `prever`, de `identificar` e de `analisar` com leitura pronta (certeza, descarte, sem dica, dúvida) |

Tolerâncias: nota de imagem 0,01; confiança do OCR 0,02; caixa do OCR 2 px; círculo 1,5 px; chance 1e-6.
O resto é exato. Uma tolerância só cresce com a medida e o motivo escritos ao lado.

## Decisões

- **Goldens gerados, não commitados.** Dependem da base de cartas e contêm arte do jogo.
- **Workflow separado (`android.yml`).** O release (`build.yml`) não tem como depender dele, e não conflita
  com a reescrita do `build.yml` na fase 26. A #24 pode chamá-lo por `workflow_call`.
- **ABIs `arm64-v8a` e `x86_64`.** Celular de 64 bits e emulador. Só o OpenCV soma cerca de 185 MB nas quatro.
- **Escalas finas sob demanda.** O PC guarda as 8 escalas de 945 imagens, centenas de MB em float. No celular,
  só os 40 finalistas de cada dica são escalados. A conta é a mesma.
- **Sem Activity.** A primeira tela é da #22.
- **Sem ADR novo.** O repo não tem `docs/adr`; as decisões ficam aqui.

## Trade-off resolvido no gate

- **T1 — quando o job roda.** Só quando o PR toca o que o Android usa (`android/**`, `hol/**`,
  `testes/**`, `requirements.txt`, `config.json`, o próprio workflow). O dono aprovou o filtro em 2026-12-25.

## Riscos

- Recorte do OCR diferente por 1 px muda o texto → porte fiel do Clipper (`JT_ROUND`) e golden de caixas.
- Memória no emulador → escalas sob demanda e `largeHeap`.
- Emulador do CI lento ou instável → timeout próprio; vermelho não segura release.
- O emulador `hilo` é compartilhado → um agente por vez, sem limpar dados.

## Tasks e cobertura

Em série: 001 → 002 → 003 → 004 → 005. O projeto Gradle e o emulador são um só, então paralelo não serve.

| AC | Tasks |
| --- | --- |
| 001 | 004, 005 |
| 002 | 005 |
| 003 | 002, 005 |
| 004 | 001 |
| 005 | 004, 005 |
| 006 | 005 |
| 007 | 005 |
| 008 | 001 |
| 009 | 001 |
| 010 | 001 |
| 011 | 001 |

## Verificação

1. Gate do repo (Python): o PC não mudou.
2. `connectedDebugAndroidTest` no AVD `hilo`: todos os testes, contagem conferida.
3. O mesmo no emulador do CI, no PR.
4. Teste negativo: um golden a menos e um valor trocado deixam a suíte vermelha.
5. Manifesto do APK final sem telemetria e sem permissão de rede.
