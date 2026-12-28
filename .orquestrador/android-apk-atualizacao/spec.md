---
title: Android signed APK in the release, in-app update and download
status: approved
created: 2026-12-27
---

# Spec — APK assinado no release, atualização dentro do app e download

## Problema

O app Android só existe para quem compila o código. Não há APK para baixar, e quem instalasse um não receberia a versão seguinte.

## Users & job to be done

- Quem joga no Android baixa o app pelo site ou pelo README e consegue instalar.
- Quem já usa recebe a versão nova com um toque, e não perde números nem ajustes.
- O dono publica Windows, macOS e Android no mesmo release, sem que o Android atrase ou derrube o Windows.

## Scope

**In:**
- APK `HiLo-Helper.apk` feito e assinado pelo CI e anexado ao mesmo rascunho do instalador do Windows.
- `versionCode` derivado de `VERSAO`.
- "Check for app updates" no menu, busca calada ao abrir, download, conferência de sha256 e instalador do sistema.
- Site nos 5 idiomas: botão no topo, linha de download, passos de instalação. README. Exemplo do campo "sistema" nos 5 formulários de bug.
- Versão 1.4.0: `VERSAO`, `CHANGELOG.md` e as novidades do site.
- Achado 9 do #40: `projeto.json` e os formulários disparam o job do Android.
- Instruções da chave para o dono.

**Out (explicit non-goals):**
- Criar a chave de verdade, gravar os Secrets, criar tag, publicar release. São atos do dono.
- Atualização sem confirmação, download em segundo plano, notificação de versão nova.
- Play Store, F-Droid, AAB, um APK por arquitetura.
- Registro na verificação de desenvolvedor do Google. O PR avisa o dono.
- Mudança no app do PC. As perguntas gerais do site continuam sobre o Windows, como no macOS.
- A captura que fica errada depois de girar o celular (achado 23 do #44).

## Acceptance criteria

### Build e release

- [ ] **AC-001** — **WHEN** uma tag `v*` roda com os dois Secrets do Android **THEN** o rascunho recebe `HiLo-Helper.apk` assinado com a chave deles, ao lado do instalador do Windows, e as notas começam com um parágrafo do Android "experimental".
- [ ] **AC-002** — **WHERE** nenhum dos dois Secrets existe **THEN** o build assina com a chave de debug, avisa e passa. **WHERE** só um existe, ou a senha não abre a chave, **THEN** o job do Android falha com uma mensagem clara, e nunca cai para a assinatura de debug.
- [ ] **AC-003** — **WHERE** o APK tem assinatura de debug **THEN** ele nunca entra num release. O rascunho sai sem ele, com aviso no log e nas notas.
- [ ] **AC-004** — **WHEN** o job do Android falha, é cancelado ou estoura o tempo **THEN** o rascunho sai com o instalador do Windows, e um APK antigo do mesmo rascunho é retirado.
- [ ] **AC-005** — **WHEN** o APK fica pronto no CI **THEN** o job confere nele o pacote, a versão igual a `VERSAO`, o `versionCode` e a assinatura, e mostra no log a impressão digital do certificado.
- [ ] **AC-006** — **WHERE** duas versões são comparadas **THEN** a maior tem `versionCode` maior (1.3.9 < 1.4.0 < 1.10.0 < 2.0.0).
- [ ] **AC-007** — **WHILE** o CI roda **THEN** a chave e a senha só chegam ao passo que assina, e não aparecem no log, no artefato nem no git.
- [ ] **AC-008** — **WHEN** um PR muda `projeto.json` ou um formulário de issue **THEN** o job de testes do Android dispara.

### Atualização dentro do app

- [ ] **AC-009** — **WHERE** o menu está aberto **THEN** "Check for app updates" vem depois de "Update cards", como no protótipo da #21.
- [ ] **AC-010** — **WHEN** a pessoa toca no item **THEN** a linha diz que procura e depois o resultado: a versão nova, "You have the latest version" ou que não deu para procurar.
- [ ] **AC-011** — **WHEN** o app chega ao menu e há versão nova com APK **THEN** a linha passa a "Update to version X", em destaque, sem abrir nada. Sem internet ou sem versão nova, nada aparece.
- [ ] **AC-012** — **WHERE** o último release não é maior que a versão instalada, ou não tem `HiLo-Helper.apk` **THEN** não há versão nova.
- [ ] **AC-013** — **WHEN** a pessoa toca em "Update to version X" **THEN** o app baixa o APK, mostra o progresso, confere o sha256 que o GitHub publica e abre o instalador do sistema. Toque repetido não abre dois downloads.
- [ ] **AC-014** — **WHEN** o sha256 não confere, falta, ou o download para no meio **THEN** o instalador não abre, o arquivo é apagado, e a linha diz que falhou e deixa tentar de novo.
- [ ] **AC-015** — **WHEN** a pessoa recusa a permissão de instalar apps ou cancela o instalador **THEN** a versão antiga continua a funcionar, e a linha continua a oferecer a versão. Tocar de novo abre o instalador sem baixar outra vez.
- [ ] **AC-016** — **WHEN** a pessoa aceita **THEN** uma versão mais antiga, no emulador, passa à mais nova pelo próprio app, e histórico, idioma, cartas e "guia já visto" continuam.
- [ ] **AC-017** — **WHEN** o app já está na versão nova **THEN** o APK baixado não fica no celular.

### Download, site e documentos

- [ ] **AC-018** — **WHERE** a página está aberta **THEN** o topo tem o botão do Android ao lado dos de Windows e macOS, com o selo "experimental", nos 5 idiomas e nas duas larguras, sem corte.
- [ ] **AC-019** — **WHERE** a seção de instalação está aberta **THEN** há a linha do Android com requisitos e tamanho medido, e os passos: abrir o arquivo, permitir a instalação, o aviso do Play Protect, as permissões do app, atualizar e desinstalar.
- [ ] **AC-020** — **WHERE** alguém lê o README **THEN** ele tem o download do Android com o selo, os passos de instalação, a assinatura e os passos de release com o APK. A linha "Android (experimental)" do scrcpy continua.
- [ ] **AC-021** — **WHERE** alguém abre um formulário de bug à mão **THEN** o exemplo do sistema cita Windows, macOS e Android, nos 5 idiomas.
- [ ] **AC-022** — **AFTER** a run **THEN** `VERSAO` é 1.4.0, e `CHANGELOG.md` e o site têm as novidades dela, com o nome do sistema nas linhas que não valem para todos. O que o PC ganhou desde a 1.3.0 (#39 e #43) entra numa linha "Windows and macOS": o Android ainda não tem essa correção (#47).
- [ ] **AC-023** — **AFTER** a run **THEN** toda frase nova existe nos 5 idiomas, nenhum texto do app é cortado a 412 e a 360 dp, e o gate passa.
- [ ] **AC-024** — **AFTER** a run **THEN** o PR tem capturas do site e do menu, diz ao dono que Secrets criar e o que guardar, e não tem imagem do jogo.

## Constraints

- A chave nunca muda depois do primeiro release: o Android só instala por cima com a mesma assinatura.
- A chave de teste fica fora do worktree e é apagada no fim.
- O job do Android nunca segura o release do Windows.
- Emulador `hilo`, um por vez. O jogo dele tem o login do dono.
- Nenhum print inteiro do jogo no repositório nem no PR.

## Decisões

As decisões D1 a D6 foram aprovadas pelo dono em 2026-12-27.

- **D1 — só celular de 64 bits ARM, com as bibliotecas comprimidas.** Medido no build de hoje: 240 MB como está, cerca de 123 MB com as duas arquiteturas comprimidas, cerca de 77 MB só com ARM. Sai do release quem usa Android em processador Intel (alguns Chromebooks e emuladores). Os testes continuam com as duas.
- **D2 — o build da tag não roda os testes do emulador.** Eles levam cerca de 36 min e já rodam no PR. A tag compila, assina e confere o APK. Custo: um defeito que só apareça entre o PR e a tag não é visto.
- **D3 — a linha do menu em destaque é o único aviso.** Mesmo comportamento do PC, que mostra "New version" sem abrir janela.
- **D4 — em falha, a linha oferece tentar de novo.** O PC abre a página de download. No celular isso tiraria a pessoa do app sem ela pedir.
- **D5 — o botão do site dá 404 até o primeiro release com APK.** Mesma regra do macOS (#33): a fase só vai para a `main` com o release prestes a sair.
- **D6 — nomes dos Secrets:** `ANDROID_CERT_P12` e `ANDROID_CERT_PASSWORD`, no molde dos do macOS.

## Prior decisions

- #24 e seus comentários; #21 (protótipo do menu); #41 (botão no topo); #34 (release sem o arquivo não é versão nova); #17 e #33 (macOS no mesmo rascunho).
- PC: `programa_novo`, `_conferir`, `instalar_programa` (`hol/rede.py`), `procurar_programa` e `atualizar_programa` (`hol/painel.py`). Android: `Cartas.kt`.
- O repositório não tem `docs/adr`.

## Verificação

| AC | Prova |
| --- | --- |
| 001, 003, 004 | ensaio do passo do rascunho com `gh` de mentira, por caso; junção dos arquivos no CI do PR. A tag de verdade fica em "Not confirmed" |
| 002, 005, 007 | script de assinatura rodado com chave descartável, sem chave, com um Secret e com senha errada; log do CI |
| 006, 009 a 012, 014, 017 | teste instrumentado com servidor de mentira |
| 008 | leitura do workflow e disparo no próprio PR |
| 013, 015, 016 | roteiro no emulador: duas versões release com a chave descartável e um servidor local |
| 018, 019, 024 | capturas do site e do menu, olhadas uma a uma |
| 020 a 023 | gate, teste de corte e leitura |
