---
title: macOS (experimental) — run the app on a Mac
status: approved
created: 2026-12-24
issue: 16
---

# Spec — rodar o app num Mac

## Problem

O app só funciona no Windows. No macOS a lista de janelas sai vazia, a captura devolve `so_windows`
e o guia ensina programas de Windows. Ninguém do projeto tem Mac.

## Users & job to be done

Quem joga MADFUT 27 e usa um Mac com Apple Silicon e macOS 15 ou mais novo. Essa pessoa quer o mesmo
conselho que o app dá no Windows, e quer avisar com facilidade quando algo falhar.

## Decisões anteriores (issues #16 e #26, não reabrir)

- App Python atual. Apple Silicon e macOS 15 ou mais novo.
- iPhone pelo iPhone Mirroring. Android pelo scrcpy.
- Sem atualização pelo app no Mac: ele abre a página de download.
- Selo "experimental" no painel e item de menu "Tell me what broke".
- O job de macOS não segura o rascunho do release.

## Scope

**In:**
- Captura de janela no macOS: listar, achar o celular, fotografar, deixar as janelas do app fora da foto.
- Permissão de gravação de tela: detectar a falta e levar a pessoa ao ajuste.
- Guia com passos e links de Mac. Selo. Item de menu. Tudo nos 5 idiomas.
- Pasta do usuário, fontes, idioma do sistema e nome do sistema no relato de bug.
- Job de teste `macos-15` no `build.yml`.

**Out:**
- Empacotar, assinar e anexar ao release (#17). Site, README e formulário de bug (#18). Mac com Intel.
- Provar a captura da janela real do iPhone Mirroring: não há aparelho.
- Alternativa ao iPhone Mirroring na União Europeia.

## Acceptance criteria

- [ ] **AC-001** — **WHEN** um PR ou uma tag roda o `build.yml` **THEN** um job em `macos-15` instala os
      requisitos, instala o pacote de cartas e termina `python -m hol.testes --completo` com exit 0.
- [ ] **AC-002** — **WHEN** o job de macOS falha **THEN** o PR fica vermelho, e o `draft-release` de uma tag
      roda do mesmo jeito, porque não depende desse job.
- [ ] **AC-003** — **WHEN** `python -m hol.app --listar-janelas` roda no macOS **THEN** ele imprime as janelas
      visíveis de outros programas. Janela sem título, por falta de permissão, sai com o nome do programa.
- [ ] **AC-004** — **GIVEN** a janela do iPhone Mirroring aberta com título em qualquer idioma **WHEN** o app
      procura o celular **THEN** ele a acha pelo identificador do programa. Vale para o scrcpy pelo nome do
      executável. Uma janela escolhida à mão ganha das duas.
- [ ] **AC-005** — **GIVEN** a permissão de gravação de tela **WHEN** o app captura a janela do celular no macOS
      **THEN** a imagem sai em pixels nativos (Retina), só com aquela janela, mesmo com o painel por cima.
- [ ] **AC-006** — **WHERE** a captura direta da janela falha ou sai preta **WHEN** o app fotografa a tela
      **THEN** as janelas do próprio app saem apagadas da foto.
- [ ] **AC-007** — **WHERE** falta a permissão de gravação de tela **WHEN** o app tenta capturar **THEN** o painel
      mostra um estado próprio, e o guia oferece o botão que abre o ajuste do sistema.
- [ ] **AC-008** — **WHERE** o sistema é macOS **WHEN** a pessoa abre o guia **THEN** os passos, os links e os
      estados falam de iPhone Mirroring, scrcpy e Mac, nos 5 idiomas, sem citar AirMirror, Windows ou `.exe`.
- [ ] **AC-009** — **WHILE** o app roda no macOS **THEN** o painel mostra o selo "experimental" em todos os
      estados, no idioma atual, sem cobrir outro texto.
- [ ] **AC-010** — **WHERE** o sistema é macOS **WHEN** a pessoa abre o menu **THEN** "Tell me what broke" ocupa o
      lugar de "Send your bug (GitHub)" e abre o formulário com versão, idioma e `macOS <versão> (<arquitetura>)`.
- [ ] **AC-011** — **WHERE** o app está empacotado no macOS **WHEN** ele grava arquivos do usuário **THEN** usa
      `~/Library/Application Support/HiLo Helper`.
- [ ] **AC-012** — **WHERE** o sistema é macOS **WHEN** uma janela do app abre **THEN** ela usa a fonte do sistema.
      Na primeira abertura, o app usa o idioma do sistema.
- [ ] **AC-013** — **WHEN** o app abre a partir do código no runner de macOS **THEN** o registro chega a
      `pronto em`, sem erro da janelinha, e o job guarda uma foto da tela.
- [ ] **AC-014** — **WHILE** o app roda no Windows **THEN** captura, textos, menu, painel, pasta e guia são os de antes.

## Verificação

| AC | Prova |
| --- | --- |
| 001, 003, 013 | log do job de macOS |
| 002 | leitura do `build.yml`: sem `continue-on-error`, `draft-release` só com `needs: windows` |
| 004, 006, 010, 011 | teste em `hol.testes` com dados falsos, no Windows e no macOS |
| 005 | no runner, captura de uma janela de outro processo, se o runner tiver a permissão. Sem ela: "não confirmado" |
| 007, 008, 009, 012 | teste das chaves + capturas das janelas no PR |
| 014 | gate do Windows e job `windows` |

## Riscos que a run não fecha

- O identificador `com.apple.ScreenContinuity` vem de relatos na internet, não da Apple. O runner confere se
  tiver o programa. Se estiver errado, a escolha manual de janela continua como saída.
- Ninguém viu a janela real do iPhone Mirroring ser capturada.
- `CGWindowListCreateImage` é obsoleta. Há relato de imagem cinza no macOS 27 para o papel de parede.

## Decisões do gate (2026-12-24)

- **D1** — selo no canto superior direito do painel, em pílula escura.
- **D2** — a permissão aparece na faixa de estado do passo Espelhar, com o botão "Abrir ajustes". O guia continua com três passos.
- **D3** — a dica do passo 1 do iPhone avisa que o iPhone Mirroring não existe na União Europeia. A fonte é
  https://support.apple.com/120421. O texto sai quando a Apple liberar.
