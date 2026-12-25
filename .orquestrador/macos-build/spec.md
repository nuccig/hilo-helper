---
title: macOS (experimental) — build, sign and attach the app to the release
status: approved
created: 2026-12-25
issue: 17
---

# Spec — empacotar, assinar e anexar o app de Mac

## Problem

O app roda num Mac a partir do código (#16). Quem usa Mac ainda não tem um arquivo para abrir com dois cliques.
O projeto não tem conta de desenvolvedor da Apple, então o app não pode ser notarizado.

## Users & job to be done

- Quem joga MADFUT 27 num Mac com Apple Silicon e macOS 15 ou mais novo: baixar, abrir e não perder a permissão
  de gravação de tela a cada versão.
- O dono do projeto: criar uma tag e receber um rascunho com o que ficou pronto, sem esperar conserto do Mac.

## Decisões anteriores (issues #17 e #26, não reabrir)

- Mesma `VERSAO`, mesma tag, um release só. Arquivo: `HiLo-Helper-macOS.zip`.
- Assinatura com certificado próprio guardado nos Secrets. Sem os Secrets, assinatura ad-hoc.
- Uma falha no macOS nunca segura o release do Windows.
- Sem notarização e sem atualização pelo app. A pessoa libera o app em Privacy & Security ("Open Anyway").

## Scope

**In:**
- Pacote `.app` com ícone, identificador, versão e requisito de sistema.
- Assinatura, zip, prova do app empacotado no runner, artefato no PR.
- Rascunho do release com os arquivos que existem e um aviso do que falta.
- README (Development): criar o certificado e guardar os Secrets.

**Out:**
- Site, instruções de download, texto "experimental" das notas e formulário de bug (#18).
- Mac com Intel, `.dmg`, notarização, atualização pelo app.
- Os 16 achados abertos da #16.
- Criar tag ou publicar release: só o dono autoriza.

## Acceptance criteria

- [ ] **AC-001** — **WHEN** um PR roda o `build.yml` **THEN** o job `macos` entrega `HiLo-Helper-macOS.zip` como artefato.
- [ ] **AC-002** — **WHEN** o app extraído desse zip é aberto pelo sistema no runner **THEN** o registro chega a
      `pronto em` (ou a `estado: sem_cartas`, sem o pacote de cartas), sem erro, e o app continua aberto.
- [ ] **AC-003** — **WHEN** o app empacotado lista janelas e captura uma janela no runner **THEN** as duas ações
      funcionam. As bibliotecas de captura só são carregadas nesse momento, e o AC-002 não as prova.
- [ ] **AC-004** — **GIVEN** os Secrets **WHEN** o app é assinado **THEN** a identidade gravada nele depende do
      identificador do app e do certificado, nunca do conteúdo. Dois builds diferentes têm a mesma identidade.
- [ ] **AC-005** — **WHERE** faltam os Secrets **WHEN** o job roda **THEN** o app sai com assinatura ad-hoc, o job
      passa e um aviso diz que a permissão se perde na próxima versão.
- [ ] **AC-006** — **WHERE** os Secrets existem **WHEN** a assinatura falha **THEN** o job fica vermelho e não
      entrega o zip. Ele nunca troca para ad-hoc sem dizer.
- [ ] **AC-007** — **WHEN** uma tag roda com os dois jobs verdes **THEN** o rascunho tem `HiLo-Helper-Setup.exe` e
      `HiLo-Helper-macOS.zip`.
- [ ] **AC-008** — **WHERE** o job `macos` falha, estoura o tempo ou é cancelado sozinho **WHEN** a tag roda **THEN**
      o rascunho nasce com o instalador do Windows, e as notas e um aviso dizem que falta o arquivo de Mac.
- [ ] **AC-009** — **WHERE** o job `windows` falha **WHEN** a tag roda **THEN** nenhum rascunho nasce.
- [ ] **AC-010** — **GIVEN** um rascunho sem o arquivo de Mac **WHEN** o job `macos` roda de novo e passa **THEN** o
      zip entra no mesmo rascunho. As notas não mudam, e um release já publicado nunca é alterado.
- [ ] **AC-011** — **WHEN** a pessoa vê o app no Finder **THEN** ele tem o nome "HiLo Helper", o ícone do projeto e a
      versão de `VERSAO`. Num macOS mais velho que 15, o sistema recusa abrir.
- [ ] **AC-012** — **WHEN** o dono lê o README **THEN** ele encontra os comandos para criar o certificado no
      Windows, os nomes dos Secrets e o aviso de guardar uma cópia.
- [ ] **AC-013** — **WHILE** o build é do Windows **THEN** pacote, instalador e provas de instalação são os de antes.

## Decisões do gate (2026-12-25)

- **D1** — o controller cria o certificado agora, grava os Secrets e deixa a cópia numa pasta fora do repositório, para o dono guardar.
- **D2** — o `Info.plist` não leva texto de uso. O guia já explica a permissão nos 5 idiomas. A issue pedia a chave. A Apple não a documenta, e há
  relatos de que ela não existe (https://developer.apple.com/forums/thread/126092).

Padrões adotados, sem pergunta:

- Identificador `io.github.nuccig.hilo-helper`. Ele é definitivo: mudar faz todos perderem a permissão.
- O rascunho espera o job `macos` terminar, com qualquer resultado. Medido em 5 runs: o macOS leva de 1 a 1,5 min
  e o Windows leva 3 min. O pior caso é o limite de tempo do job.
- Os Secrets são usados em todo build que os tem, PR do próprio repositório incluído.

## Verificação

| AC | Prova |
| --- | --- |
| 001, 002, 003, 011 | log do job `macos` neste PR |
| 004 | requisito impresso por `codesign -d -r-` em dois builds diferentes |
| 005, 006 | uma run sem Secrets e uma run com a senha errada |
| 007, 010 | a montagem dos arquivos e das notas roda no PR. A gravação no release só ocorre numa tag real: não confirmada até lá |
| 008 | run do PR com o job `macos` vermelho de propósito |
| 009 | leitura da condição do job |
| 012 | os comandos do README executados neste PC |
| 013 | job `windows` e gate |

## Riscos que a run não fecha

- Só um Mac real mostra o "Open Anyway", o pedido de permissão e a permissão mantida entre versões.
- A captura do iPhone Mirroring continua sem prova.
