---
title: macOS (experimental) — site, README, bug form and release notes
status: approved
created: 2026-12-25
issue: 18
---

# Spec — mostrar o app de Mac a quem vai baixar

## Problema

O app de Mac já é gerado, assinado e anexado ao rascunho do release (#16 e #17). Ninguém fica sabendo: o site diz
"Coming later" e o README só fala de Windows. Quem baixar também precisa de ajuda, porque o macOS bloqueia o app na
primeira abertura.

## Users & job to be done

- Quem joga MADFUT 27 e tem um Mac com Apple Silicon e macOS 15 ou mais novo: baixar, passar pelo bloqueio, dar a
  permissão de tela e começar. Essa pessoa precisa saber antes que o app é experimental.
- O dono do projeto: receber relatos que já dizem de que sistema vieram.

## Decisões anteriores (issues #18, #17 e #26, não reabrir)

- Selo "experimental" no site, no README e nas notas do release. Ele diz que ninguém testou num Mac real e que os
  relatos são o que conserta o app.
- Os relatos chegam pelo formulário do GitHub que já existe, nos 5 idiomas.
- Sem notarização e sem atualização pelo app. As notas de um rascunho que já existe não mudam (#17, AC-010).
- O PR entra em `fase/26-macos`. O site só publica quando a fase chega à `main`.

## Scope

**In:**
- Site, nos 5 idiomas: botão, selo, requisitos e passos de Mac.
- README, em inglês como hoje: download, requisitos, passos curtos e a linha de Mac em "Connect your phone".
- Formulários `bug_*.yml`: o campo de sistema cita Windows e macOS.
- Marca de sistema no `CHANGELOG.md` e nas `novidades`.
- Parágrafo fixo sobre macOS nas notas do rascunho, e a regra de mantê-lo.

**Out:**
- Tag e release: só com o ok do dono.
- #32 (aviso de versão sem arquivo de Mac) e os achados abertos da #16 e da #17.
- Textos do site escritos para Windows: `pagina.descricao`, a descrição de prévia de link, `usar.*`, `iphone.*`,
  `android.*`, `faq.*`, `sac.*`. Ficam iguais. O bloco de Mac traz a versão de Mac do que muda: conectar o celular,
  atualizar e remover.
- README em outros idiomas. Mac com Intel. Detectar o sistema de quem visita o site.

## Acceptance criteria

- [ ] **AC-001** — **WHEN** a pessoa abre o site em qualquer dos 5 idiomas **THEN** a lista de sistemas mostra, na
      linha do macOS, o botão de download, o selo "experimental" e os requisitos: Apple Silicon e macOS 15 ou mais novo.
- [ ] **AC-002** — **WHEN** a pessoa clica no botão de Mac **THEN** o navegador baixa `HiLo-Helper-macOS.zip` do último release (D2).
- [ ] **AC-003** — **WHEN** a pessoa lê o bloco de Mac **THEN** ela encontra, nesta ordem: baixar e abrir o zip,
      liberar o app com "Open Anyway", permitir a gravação de tela e reabrir, mostrar o celular no Mac.
- [ ] **AC-004** — **WHEN** a pessoa lê o bloco de Mac **THEN** ele diz que ninguém testou num Mac real, pede o
      relato e cita o item de menu com o nome que ele tem no app, no mesmo idioma.
- [ ] **AC-005** — **WHEN** a pessoa lê o README **THEN** ela encontra o download de Mac com selo e requisitos, os
      passos do bloqueio e da permissão, e a linha de Mac em "Connect your phone" (iPhone Mirroring e scrcpy).
- [ ] **AC-006** — **GIVEN** o app num Mac **WHEN** a pessoa abre o formulário pelo menu **THEN** o campo de sistema
      chega preenchido com `macOS <versão> (<arquitetura>)`.
- [ ] **AC-007** — **WHEN** a pessoa abre o formulário à mão, em qualquer dos 5 idiomas, **THEN** o campo de sistema
      dá um exemplo de Windows e um de macOS.
- [ ] **AC-008** — **WHERE** uma mudança vale para um sistema só **WHEN** ela entra no `CHANGELOG.md` e nas
      `novidades` **THEN** a linha começa com o nome do sistema. Linha sem marca vale para todos. O README diz a regra.
- [ ] **AC-009** — **WHERE** o arquivo de Mac existe **WHEN** a tag cria o rascunho **THEN** as notas trazem o
      parágrafo fixo: experimental, requisitos, link do bloco de Mac e como relatar.
- [ ] **AC-010** — **WHERE** falta o arquivo de Mac **WHEN** a tag cria o rascunho **THEN** as notas só dizem que ele
      falta. **WHERE** o rascunho já existe **THEN** as notas não mudam.
- [ ] **AC-011** — **WHILE** o dono reescreve as notas antes de publicar **THEN** o README e a skill `/fechar-rodada`
      mandam manter o parágrafo de macOS.
- [ ] **AC-012** — **WHILE** a pessoa usa Windows **THEN** o link de download, os passos e todo texto que já existia
      no site são os de antes. A única chave que sai é `baixar.mac` ("Coming later").
- [ ] **AC-013** — **WHILE** a tela tem 375 px de largura **THEN** a página não rola para o lado, nos 5 idiomas.

## Consumidores do que muda

- Chaves `novidades.*`: `site/index.html`, `textos.novidades()` (janela "What's new" do app), `testar_novidades` e a
  prova do instalador no `build.yml`. O app mostra todas as frases da versão, em qualquer sistema. A marca no texto
  resolve isso sem filtro. Filtrar deixaria a janela vazia no Windows numa versão só de Mac.
- Chave `baixar.mac`: só `site/index.html`.

## Decisões do gate (2026-12-25)

- **D1** — bloco próprio de Mac depois dos passos do Windows, com a âncora `#mac`. Sob o botão do topo entra uma linha
  pequena que leva a ele.
- **D2** — o botão vai direto a `releases/latest/download/HiLo-Helper-macOS.zip`. O dono aceita o erro 404 enquanto o
  último release não tiver o arquivo.
- **D3** — esta run cria a versão 1.3.0: `VERSAO`, `CHANGELOG.md` e `novidades` nos 5 idiomas. Tag e release continuam fora.

Decidido na spec, como a issue pede: **sem campo novo de plataforma no formulário**. `rede.sistema()` já manda
`macOS 15.x (arm64)` no campo "Operating system". O que falta é o formulário aberto à mão, que hoje só cita Windows.

## Fontes dos nomes de tela da Apple

- "Open Anyway", em https://support.apple.com/102445 e no guia `mh40616`, nos 5 idiomas: Abrir Mesmo Assim, Abrir
  igualmente, Dennoch öffnen, Все равно открыть. O botão fica disponível por cerca de uma hora e pede a senha do Mac.
- As páginas em espanhol e russo se contradizem: a legenda de uma imagem diz "Abrir de Todos Modos", e o artigo em
  russo diz «Подтвердить вход». A spec segue o texto do guia. Falta um Mac real para confirmar.
- Gravação de tela: os passos apontam para o botão "Open settings" do guia do app, sem caminho manual.
- iPhone Mirroring: https://support.apple.com/120421. Pede iOS 18 e não existe na União Europeia.
- scrcpy: https://github.com/Genymobile/scrcpy/blob/master/doc/macos.md.

## Verificação

| AC | Prova |
| --- | --- |
| 001, 003, 004, 013 | capturas nos 5 idiomas e medida de largura no navegador |
| 002, 006, 007, 008 | teste em `hol.testes` |
| 005, 011 | leitura do README e da skill |
| 009, 010 | o passo do `build.yml` executado com um `gh` falso, com e sem o zip |
| 012 | script que compara cada chave, o link e os passos do README com a base |

## Riscos que a run não fecha

- `releases/latest` é a 1.2.0, que não tem arquivo de Mac. O botão só funciona depois do próximo release.
- Só um Mac real confirma os nomes de botão e a ordem dos avisos.
