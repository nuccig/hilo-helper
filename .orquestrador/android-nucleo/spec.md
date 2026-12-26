---
title: Android nucleus - the reading and the math in Kotlin, checked against the PC
status: approved
created: 2026-12-25
---

# Spec — Núcleo Android: a leitura e a conta em Kotlin, iguais às do PC

## Problema

O app Android tem de dar as mesmas respostas do app do PC. Python não roda bem no Android. A
leitura e a conta precisam existir em Kotlin, com uma prova automática de que leem como o PC.

## Users & job to be done

- As issues #22 e #23 usam este núcleo: um quadro entra, um conselho sai.
- O dono precisa saber, em cada PR, se o Kotlin deixou de responder como o PC.

## Scope

**In:**
- Projeto em `android/`: Gradle, Kotlin, app id, SDK mínimo e alvo.
- Um job de CI experimental que compila o projeto e roda os testes num emulador, em pull request.
- Porte da leitura (`hol/visao.py`, sem `desenhar`) e do pré e pós-processamento do RapidOCR.
- Porte da conta (`hol/motor.py`) e da junção que gera o veredito (`Ajudante.analisar`, `hol/app.py`).
- Carga da base de cartas no formato de `hol/dados.py`, com as referências de `hol/referencias`.
- Um script Python que gera os arquivos de referência ("golden"): imagens de entrada e resultado do PC.

**Out (explicit non-goals):**
- Captura de tela, painel, permissões, telas, textos nos 5 idiomas (#21, #22).
- Download das cartas pelo app (#22, #23). Aqui a base entra no teste, por arquivo.
- `Firme`, `Runs`, `Fim`, `chance_da_carta`, gravação de runs (#22, #23).
- APK assinado, `versionCode` a partir de `VERSAO`, arquivo no release (#24).
- Aparelho real e meta de tempo de leitura. O tempo é medido e informado, sem corte.
- Mudança no comportamento do app do PC.

## Acceptance criteria

### Event-driven (WHEN/THEN)

- [ ] **AC-001** — **WHEN** o Kotlin lê cada recorte de `testes/dicas` no emulador **THEN** campo, valor e
  alternativas são iguais aos do PC. Contagem na fonte: 39 recortes em 2026-12-25.
- [ ] **AC-002** — **WHEN** o Kotlin analisa a imagem de cada rodada da demo **THEN** veredito, lado, certeza,
  status pedido, valor atual e dicas são iguais aos do PC. Contagem na fonte: 3 rodadas (`PEDIDOS`).
- [ ] **AC-003** — **WHEN** a conta roda em Kotlin para uma grade de perguntas gerada pelo PC **THEN** as contagens,
  as dicas usadas e as ignoradas são iguais, e a chance difere no máximo 1e-6. A grade cobre dica
  única, lista de valores, dica descartada, sem dica e empate.
- [ ] **AC-004** — **WHEN** abre ou recebe push um pull request que toca `android/**`, `hol/**`,
  `testes/**`, `requirements.txt`, `config.json` ou o workflow do Android **THEN** o job do Android compila o app e roda no
  emulador os testes de AC-001 a AC-003 e AC-005 a AC-007.

### Stateful (GIVEN/WHEN/THEN)

- [ ] **AC-005** — **GIVEN** os recortes de clube **WHEN** o clube certo sai da base **THEN** o Kotlin responde o
  mesmo que o PC (dica desconhecida). Contagem na fonte: 16 recortes `clube-*`.
- [ ] **AC-006** — **GIVEN** os casos de texto de `testar_placar` e os círculos de `testar_circulos` **WHEN** as
  funções portadas rodam **THEN** sequência, pontos, recorde, pulos, linha de rótulos e círculos são os do PC.

### Conditional (WHERE/WHEN/THEN)

- [ ] **AC-007** — **WHERE** o quadro tem o celular no meio de barras pretas **WHEN** o Kotlin analisa **THEN** a
  área do celular e a resposta são as do PC.
- [ ] **AC-008** — **WHERE** faltam arquivos de referência, ou a contagem deles difere da lista que o PC gravou
  **WHEN** os testes rodam **THEN** eles falham. Pasta vazia nunca passa.

### Continuous (WHILE/THEN)

- [ ] **AC-009** — **WHILE** o job do Android está vermelho **THEN** o rascunho do release do Windows continua sendo
  criado numa tag.
- [ ] **AC-010** — **WHILE** o app Android existe **THEN** o APK não contém a telemetria do ONNX Runtime, e o
  OCR funciona sem ela.

### Post-condition (AFTER/THEN)

- [ ] **AC-011** — **AFTER** o merge **THEN** nenhum modelo, carta, quadro de demo ou golden está no git, e o
  README diz como compilar e testar o Android.

## Constraints

- ONNX Runtime Android 1.32.0, OpenCV Android 5.1.0, modelos do RapidOCR 3.10.1 (detecção e
  reconhecimento PP-OCRv6 small). São os do PC.
- "Igual ao PC" quer dizer: exato no que decide a resposta (campo, valor, alternativas, status, número,
  contagens, veredito); com tolerância nas notas de ponto flutuante. A biblioteca nativa não garante o
  mesmo bit em duas compilações. As tolerâncias ficam escritas no teste.
- O gate do repo é só Python: ele prova que o PC não mudou. O valor desta feature está no teste no
  emulador, que roda à parte.
- O emulador `hilo` tem o jogo e o login do dono: nada de apagar dados nem desinstalar `com.trivela.madfut`.
- O PR vai para `fase/27-android` e não mergeia nesta run.

## Decisões (aprovadas pelo dono em 2026-12-25)

- **D1 — app id:** `io.github.nuccig.hilohelper`. É o do Mac sem o hífen, que o Android não aceita.
- **D2 — SDK:** mínimo API 30 (Android 11), alvo API 35 (Android 15). Só o 15 é testado.
- **D3 — telemetria:** o `TelemetryInitializer` do ONNX Runtime sai do app, e com ele as permissões
  `INTERNET` e `ACCESS_NETWORK_STATE`. A de internet volta na #22, com o download das cartas.

## Prior decisions

- Issues #27 e #20: Kotlin nativo, mesmo OCR, mesmas cartas, job experimental.
- Issue #19: os 4 itens passaram. Os cuidados de captura são da #22.

## Verificação

| AC | Prova |
| --- | --- |
| 001-003, 005-007 | teste instrumentado no emulador, contra os golden do PC |
| 004 | log do job no PR: contagem de testes > 0 e zero falhas |
| 008 | teste negativo: apagar um golden deixa o teste vermelho |
| 009 | leitura do workflow: o release não depende do Android |
| 010 | manifesto do APK final e teste de OCR verde |
| 011 | `git ls-files` do diff e leitura do README |
