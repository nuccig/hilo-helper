---
title: Android capture, floating panel and demo
status: approved
created: 2026-12-25
---

# Spec — Captura, painel flutuante e demonstração no Android

## Problema

O núcleo da #20 lê um quadro e dá a resposta, mas nada no celular entrega o quadro nem mostra a resposta.
Esta run faz o primeiro app Android que responde uma rodada.

## Users & job to be done

- Quem joga MADFUT no celular abre o app, permite a captura e vê a resposta em cima do jogo.
- Quem testa a versão experimental consegue dizer o que quebrou com um toque.
- A #23 e a #24 constroem o resto sobre este app.

## Scope

**In:**
- Primeira tela: permissões, download das cartas e o botão "Continue".
- Serviço de captura: consentimento a cada sessão, recusa, fim da sessão, rotação.
- Painel flutuante aprovado na #21, nos estados higher, lower, skip, risk, waiting, stopped, encolhido e arrastando.
- A área do painel apagada do quadro antes da leitura.
- A espera até a resposta assentar, com as regras de `Firme` (`hol/app.py`).
- Demonstração: as três rodadas inventadas do PC, lidas pela captura de verdade.
- Menu com "Tell me what broke", idioma, café, versão e o selo experimental.
- Textos nos 5 idiomas, em `hol/idiomas/`.
- Os seis achados do PR #35 marcados "To handle in #22".

**Out (explicit non-goals):**
- Fim de run no painel, contagem de pulos usados, estatísticas, guia, novidades e cartas novas depois da primeira vez (#23).
  A frase que manda usar ou arriscar um pulo entra: ela só usa a leitura e faz parte do painel aprovado.
- APK assinado, `versionCode`, atualização do app, site e formulário de bug com Android (#24).
- Faixa de avisos do PC. O painel aprovado não tem lugar para ela.
- (Emenda de 2026-12-26: a correção do campo repetido em `Motor.kt` entrou, porque o PR #39 a trouxe para a base.) Celular deitado, tablet e aparelho real.
- Mudança no comportamento do app do PC.

## Acceptance criteria

### Leitor da #20

- [ ] **AC-001** — **WHEN** a troca da base de cartas falha **THEN** o leitor continua a responder com a base antiga.
- [ ] **AC-002** — **WHEN** `close` ou `recarregar` chega durante uma leitura **THEN** a leitura termina antes, e o app não cai.
- [ ] **AC-003** — **WHEN** a thread que lê é interrompida **THEN** o quadro só é solto depois da thread das dicas, e a interrupção não se perde.
- [ ] **AC-004** — **WHEN** a criação do ajudante falha **THEN** as sessões do OCR já abertas são fechadas.
- [ ] **AC-005** — **WHEN** o leitor recebe um quadro que não tem 3 canais **THEN** ele recusa com um erro claro.
- [ ] **AC-006** — **WHEN** o leitor ou o OCR é fechado duas vezes **THEN** nada acontece na segunda.

### Primeira tela e cartas

- [ ] **AC-007** — **WHERE** falta uma permissão ou faltam as cartas **WHEN** o app abre **THEN** a primeira tela mostra o estado de cada permissão e o progresso do download.
- [ ] **AC-008** — **WHEN** sobrepor apps e notificações estão permitidos e as cartas estão no celular **THEN** "Continue" aparece e leva ao menu. Nas próximas vezes o app abre no menu.
- [ ] **AC-009** — **WHERE** o Android não mostra mais o pedido de notificação **WHEN** a pessoa toca em "Allow" **THEN** o app abre os ajustes de notificação dele.
- [ ] **AC-010** — **WHEN** o download falha, ou o sha256 não confere, ou o pacote tem caminho fora da pasta **THEN** nada é instalado, a tela diz que falta internet e o app tenta de novo.

### Captura

- [ ] **AC-011** — **WHEN** a pessoa toca em "Start reading" e aceita a captura **THEN** a notificação e o painel aparecem, e o painel diz o que espera.
- [ ] **AC-012** — **WHEN** a pessoa recusa a captura **THEN** o app volta ao menu, sem painel, sem notificação e sem serviço.
- [ ] **AC-013** — **WHEN** um quadro da captura vai para o leitor **THEN** ele tem as cores e o tamanho certos, sem as sobras de linha, com a área do painel e do X em preto.
- [ ] **AC-014** — **WHEN** o painel muda de lugar ou de tamanho **THEN** o app não lê quadro anterior à mudança.
- [ ] **AC-015** — **WHEN** a tela gira **THEN** a captura acompanha o novo tamanho, e a leitura continua ao voltar.
- [ ] **AC-016** — **WHEN** a pessoa para a leitura, no X ou na notificação **THEN** a captura para, e o painel e a notificação somem.
- [ ] **AC-017** — **WHEN** o Android encerra a captura **THEN** o painel diz que a leitura parou e mostra "Start again", que pede a captura de novo. Soltar no X tira o painel.
- [ ] **AC-018** — **WHILE** o app lê **THEN** nenhum quadro é gravado em disco nem sai do celular.

### Resposta

- [ ] **AC-019** — **WHEN** a espera em Kotlin recebe as sequências de `testar_firme` **THEN** ela dá as mesmas respostas do PC.
- [ ] **AC-020** — **WHEN** a pessoa abre a demonstração e aceita a captura **THEN** as três rodadas passam por captura, leitura e painel e mostram Higher, Lower e Skip.
- [ ] **AC-021** — **WHERE** a pergunta muda ou as dicas mudam **THEN** a resposta antiga sai do painel antes da nova.

### Painel

- [ ] **AC-022** — **WHERE** o painel está em cada estado do escopo **WHEN** a captura para o PR é feita **THEN** ele tem os elementos, as cores e os textos aprovados na #21.
- [ ] **AC-023** — **WHILE** o painel está aberto na posição inicial, no AVD `hilo` **THEN** ele fica inteiro na faixa livre entre os botões e a barra de gestos, sem texto cortado, nos 5 idiomas.
- [ ] **AC-024** — **WHEN** a pessoa toca no painel **THEN** ele encolhe a um ponto com a cor. Outro toque o abre.
- [ ] **AC-025** — **WHEN** a pessoa arrasta o painel **THEN** ele acompanha o dedo, fica dentro da tela, e o X aparece com o centro a 72% da altura.
- [ ] **AC-026** — **WHILE** o painel está na tela **THEN** toques fora dele chegam ao app de baixo.
- [ ] **AC-027** — **WHERE** uma dica não foi reconhecida ou foi ignorada na conta **THEN** o disco dela mostra "?" ou fica apagado.

### Menu e textos

- [ ] **AC-028** — **WHERE** o menu está aberto **THEN** ele mostra o selo experimental, começar, demonstração, idioma, café, versão e "Tell me what broke". Nenhum item fica sem reação.
- [ ] **AC-029** — **WHEN** a pessoa toca em "Tell me what broke" **THEN** o navegador abre o formulário do idioma dela com versão do app, versão do Android, aparelho e idioma preenchidos.
- [ ] **AC-030** — **WHEN** a pessoa troca o idioma **THEN** telas, painel e notificação passam para ele, e a escolha fica gravada. Sem escolha, vale o idioma do celular, ou inglês.
- [ ] **AC-031** — **AFTER** a run **THEN** toda frase do app Android existe nos 5 idiomas, e o gate falha quando o Kotlin cita uma chave que não existe.

### Entrega

- [ ] **AC-032** — **WHEN** o PR roda no CI **THEN** os testes novos rodam no emulador do CI junto com os da #20.
- [ ] **AC-033** — **AFTER** a run **THEN** o body do PR tem a captura de cada estado do painel e das telas, sem imagem do jogo.
- [ ] **AC-034** — **WHEN** uma rodada de verdade está na tela do emulador **THEN** o app a lê e mostra a resposta. O teste não palpita nem usa pulo.

## Constraints

- O emulador `hilo` tem o jogo e o login do dono. Ninguém apaga dados nem desinstala o jogo.
- Nenhum quadro do jogo entra no repositório, no PR ou em issue. Quadro salvo em teste: apagar e dizer no PR onde estava.
- O gate do repositório só prova que o PC não mudou e que os textos existem. O valor desta run está no emulador.
- Kotlin nativo, Android 11 (API 30) ou mais novo.

## Decisões (spec aprovada pelo dono em 2026-12-25)

- **D1 — itens do menu que ainda não existem:** escondidos até a #23 e a #24, com o "See how" da primeira tela. Dono, 2026-12-25.
- **D2 — Android encerra a captura:** o painel mostra "Reading stopped", como no protótipo. Quando a pessoa para, ele some. Dono, 2026-12-25.
- **D3 — rodada de verdade:** o controller abre o jogo por adb e entra em Higher or Lower, sem palpite e sem pulo. Capturas temporárias são apagadas e listadas no PR. Dono, 2026-12-25.
- **D4 — tela inteira:** do Android 14 em diante, o pedido só oferece a tela inteira. Com "um app só", o painel não entra no quadro e a conta da área dele sairia errada.
- **D5 — desenho da rodada da demonstração:** a posição do cartão de explicação e do painel é a do protótipo. A carta segue o desenho da demo do PC, com a linha PAC SHO PAS DRI DEF PHY e os números embaixo. O leitor não lê a grade 3 × 2 do protótipo.
- **D6 — painel em cima de uma dica:** limite conhecido. A dica coberta não entra na conta, e o painel mostra só as que leu.

Já decididas pelo dono no PR #36: X a 72% da altura e botão "Continue" na primeira tela.

## Prior decisions

- #19: a captura e a sobreposição funcionam no jogo. #20: o núcleo. #21: o layout.
- `hol/captura.py` `_apagar`, `hol/app.py` `Firme` e `Laco.run`, `hol/painel.py` `explicar`, `hol/demo.py`, `hol/rede.py`.

## Verificação

| AC | Prova |
| --- | --- |
| 001 a 006, 010, 013, 014, 019 | teste instrumentado |
| 029, 030 | teste instrumentado e toque no emulador |
| 007 a 009, 011, 012, 015 a 017, 020, 021, 024 a 026 | roteiro no emulador, dirigido por adb, com o log |
| 018 | busca por escrita em disco no código e lista de arquivos do app depois de uma sessão |
| 022, 023, 027, 028, 033 | capturas olhadas uma a uma; medida da faixa por script |
| 031 | gate, com uma chave trocada como teste negativo |
| 032 | log do job no PR |
| 034 | log da leitura, com o jogo aberto pelo controller |
