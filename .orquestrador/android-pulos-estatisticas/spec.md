---
title: Android skips, run summary, stats, guide, what's new and new cards
status: approved
created: 2026-12-26
---

# Spec — Pulos, resumo da run, estatísticas, guia, novidades e cartas novas no Android

## Problema

O app Android responde a rodada e esquece tudo. Ele não diz como a run terminou, não guarda números, não ensina o painel
e nunca troca a base de cartas depois da primeira vez.

## Users & job to be done

- Quem joga vê o resumo quando a run acaba e acompanha os próprios números no celular.
- Quem abre o app pela primeira vez aprende a ligar a leitura, o que cada cor manda fazer e como mover o painel.
- Quem já usa recebe cartas novas sem fazer nada, e vê o que mudou depois de atualizar.

## Scope

**In:**
- Contagem de pulos, certezas, riscos vencidos, menor chance vencida e tempo da run, com as regras de `Runs` (`hol/app.py`).
- Cartão de fim de run no painel, compacto, como aprovado na #21 (D7 do protótipo).
- Histórico no celular e a tela de estatísticas, com as contas de `resumir` (`hol/estatisticas.py`).
- Guia de três passos, aberto pelo menu e por "See how" na primeira tela.
- Novidades da versão, com as frases de `site/idiomas/`.
- Cartas novas: busca quando o app abre e pelo item "Update cards" do menu.
- Achados 8, 17 e 18 do PR #40.
- Frases novas nos 5 idiomas, e as frases de novidades do Android para a 1.4.0.

**Out (explicit non-goals):**
- No painel, o que o cartão compacto da #21 deixou fora: a carta que encerrou a run e a chance dela (`explicar_fim`), pulos, certezas
  e tempo daquela run. Os totais ficam nas estatísticas.
- O aviso de cada 50 acertos e os números na espera, que só o PC tem. O painel aprovado não tem lugar para eles.
- "Check for app updates", APK assinado, `versionCode`, página do site e notas de versão (#24). O item continua escondido.
- Backup na nuvem: desinstalar o app apaga o histórico.
- Exportar ou apagar o histórico. Registro de rodadas (`rodadas.csv`).
- Mudança no comportamento do app do PC. Aparelho real, tablet, celular deitado.

## Acceptance criteria

### Pulos e run

- [ ] **AC-001** — **WHEN** a lógica de run em Kotlin recebe as sequências de `testar_placar` **THEN** ela dá os mesmos resultados do PC: sequência, pontos, recorde, recorde novo, certezas, pulos, riscos e menor chance.
- [ ] **AC-002** — **WHEN** a tela RESULTS aparece depois de uma run lida **THEN** a run entra no histórico uma única vez, mesmo que a pessoa saia da tela antes de o recorde ser lido.
- [ ] **AC-003** — **WHERE** a demonstração está aberta **THEN** nada dela entra na run nem no histórico, inclusive quando a leitura já estava ligada antes.
- [ ] **AC-004** — **WHEN** o Android encerra a captura no meio da run e a pessoa toca em "Start again" **THEN** a contagem da run continua.
- [ ] **AC-005** — **WHEN** o histórico não pode ser gravado **THEN** o resumo aparece mesmo assim, e a leitura continua.
- [ ] **AC-006** — **WHERE** a resposta manda pular **WHEN** o número de pulos foi lido **THEN** o painel diz para usar um pulo, ou para arriscar quando não há nenhum. (Já existe; não pode regredir.)

### Fim de run no painel

- [ ] **AC-007** — **WHEN** uma run termina **THEN** o painel mostra o título, uma frase, sequência, pontos, recorde, o selo e "Your stats", com as cores e as medidas aprovadas. Recorde não lido aparece como "-".
- [ ] **AC-008** — **WHERE** a run bateu o recorde ou chegou a 50 **THEN** o cartão é o roxo vivo com a estrela; nas outras, o roxo escuro sem estrela. Os títulos seguem `titulo_fim` do PC.
- [ ] **AC-009** — **WHILE** o jogo está entre a tela RESULTS e a próxima pergunta respondida **THEN** o resumo continua no painel. A próxima resposta o troca.
- [ ] **AC-010** — **WHERE** o painel está encolhido **WHEN** a run termina **THEN** ele continua encolhido, e o ponto fica com a cor do fim de run.
- [ ] **AC-011** — **WHEN** a pessoa toca em "Your stats" no painel **THEN** as estatísticas abrem sobre o jogo, e Voltar retorna ao jogo. A leitura não para.
- [ ] **AC-012** — **WHILE** o cartão de fim está na posição inicial, no AVD `hilo` **THEN** ele fica inteiro na faixa livre, sem texto cortado, nos 5 idiomas, a 412 e a 360 dp.
- [ ] **AC-013** — **WHEN** uma run de verdade termina no jogo do emulador **THEN** o resumo aparece com a sequência e os pontos da tela, e a run entra no histórico. O teste palpita e pula, e não gasta moedas nem mexe na conta.

### Estatísticas

- [ ] **AC-014** — **WHERE** há runs gravadas **WHEN** a pessoa abre as estatísticas **THEN** a tela mostra os nove números, as frases e as 8 runs mais recentes, da mais nova para a mais antiga, com as contas do PC e o layout aprovado.
- [ ] **AC-015** — **WHERE** não há run **THEN** a tela diz como os números aparecem, e não mostra zeros.
- [ ] **AC-016** — **WHEN** uma run termina com a tela aberta **THEN** os números mudam sem fechar a tela.
- [ ] **AC-017** — **WHERE** uma linha do histórico está estragada **THEN** só ela fica de fora.
- [ ] **AC-018** — **WHERE** o idioma muda **THEN** data, separador de milhar e decimal seguem o idioma, como no PC.

### Guia

- [ ] **AC-019** — **WHEN** a pessoa toca em "Setup guide" ou em "See how" **THEN** o guia abre no passo 1, e Voltar e Avançar percorrem os três passos do layout aprovado, com a mudança da D2.
- [ ] **AC-020** — **WHERE** o guia está no passo 3 **THEN** há um painel de exemplo que encolhe, se move e some no X, mesmo sem a permissão de sobrepor. Com a leitura ligada, a pessoa treina no painel de verdade e não aparece um segundo.
- [ ] **AC-021** — **WHEN** a pessoa sai do passo 3 ou do guia **THEN** o painel de exemplo some.
- [ ] **AC-022** — **WHEN** a pessoa toca em "Start playing" **THEN** o app pede a captura. **WHERE** falta permissão ou faltam as cartas, ele vai à primeira tela.
- [ ] **AC-023** — **WHEN** a pessoa toca em "See the demo" no passo 2 **THEN** a demonstração abre, e ao fechar o guia continua onde estava. **WHERE** o app não está pronto, "See the demo" não aparece.
- [ ] **AC-024** — **WHEN** a pessoa toca em "Continue" na primeira vez **THEN** o guia abre no passo 1. Ao sair dele, a pessoa cai no menu. Nas próximas vezes o app abre direto no menu.

### Novidades

- [ ] **AC-025** — **WHEN** o app abre no menu pela primeira vez depois de uma atualização **THEN** as novidades da versão abrem uma vez. Instalação nova não as mostra.
- [ ] **AC-026** — **WHERE** as novidades estão abertas **THEN** elas mostram a versão, as frases de `site/idiomas/` no idioma da pessoa, "All changes", que abre o site no idioma, e "Close".
- [ ] **AC-040** — **AFTER** a run **THEN** `site/idiomas/` tem as frases do Android para a 1.4.0 nos 5 idiomas, cada uma começa com o nome do sistema, e um teste as mostra na tela de novidades.
- [ ] **AC-027** — **WHERE** a versão não tem frase **THEN** nada abre sozinho, e o item não aparece no menu.

### Cartas novas

- [ ] **AC-028** — **WHEN** o app abre no menu e existe pacote mais novo **THEN** ele baixa, confere e instala as cartas sem perguntar. Sem internet, a base atual vale e nada aparece.
- [ ] **AC-029** — **WHEN** a pessoa toca em "Update cards" **THEN** a linha diz que procura, que baixa e o resultado: quantas cartas há, ou que não deu.
- [ ] **AC-030** — **WHERE** a leitura está ligada **WHEN** as cartas mudam **THEN** a próxima leitura usa a base nova, sem parar a captura e sem cair.
- [ ] **AC-031** — **WHERE** a base não veio do nosso pacote (não tem `cards.json`) **THEN** ela nunca é trocada, como no PC.
- [ ] **AC-032** — **WHEN** o download das cartas falha repetidas vezes na primeira tela **THEN** o intervalo cresce de 5 s até no máximo 5 min, e o pacote que baixa e não instala segue a mesma regra. Voltar à tela tenta na hora. (Achado 8.)

### Notificação (achados 17 e 18)

- [ ] **AC-033** — **WHEN** o Android encerra a captura **THEN** a notificação diz "Reading stopped". **WHEN** a leitura volta **THEN** ela diz de novo que lê a tela.
- [ ] **AC-034** — **WHEN** a leitura para, inclusive com troca de idioma no mesmo instante **THEN** nenhuma notificação sobra, na API 30 e na 35.

### Menu, textos e persistência

- [ ] **AC-035** — **WHERE** o menu está aberto **THEN** ele tem as linhas do protótipo na ordem dele, menos "Check for app updates". Nenhum item fica sem reação.
- [ ] **AC-036** — **WHEN** uma versão nova é instalada por cima **THEN** histórico, idioma, cartas e "guia já visto" continuam.
- [ ] **AC-037** — **AFTER** a run **THEN** toda frase nova existe nos 5 idiomas, nenhum texto é cortado a 412 e a 360 dp, e o gate passa.
- [ ] **AC-038** — **AFTER** a run **THEN** o body do PR tem a captura de cada tela nova e do cartão de fim, ao lado do que a #21 aprovou, sem imagem do jogo.
- [ ] **AC-039** — **WHILE** o app lê **THEN** nenhum quadro é gravado nem sai do celular. O histórico só tem números e datas.

## Constraints

- O emulador `hilo` é compartilhado e tem o jogo com o login do dono. Um emulador carregado por vez.
- Nenhum quadro do jogo entra no repositório, no PR ou em issue. Quadro salvo em teste: apagar e dizer no PR onde estava.
- `connectedDebugAndroidTest` desinstala o app: a AC-036 pede prova própria.
- Os testes não escrevem no histórico de verdade.

## Decisões

- **D1 — guia na primeira vez:** abre uma vez, como no PC. Quem já concluiu ou fechou o guia não o vê de novo. Dono, 2026-12-26.
- **D2 — passo 2 do guia:** o passo diz que o Android pede para capturar a tela e que é só permitir, com o desenho do botão. Dono, 2026-12-26. Motivo: o desenho aprovado manda escolher "Entire screen" e não "A single app". O app só pede a tela inteira do Android 14 em diante, e antes dele a escolha não existe. A pessoa nunca vê essa escolha.
- **D3 — frases das novidades:** esta run escreve as frases do Android da próxima versão (1.4.0) em `site/idiomas/`, nos 5 idiomas. Dono, 2026-12-26. `VERSAO`, `site/index.html` e `CHANGELOG.md` mudam no release (#24): antes disso o site anunciaria uma versão que não existe. Até lá, o app mostra a frase da 1.3.0, do macOS, sem filtro de sistema, como no PC.
- **D4 — cartão de fim:** a frase do cartão é uma só, porque há uma linha. Ordem: recorde novo, quanto faltou, menor chance vencida.
- **D5 — cartas em rede móvel:** baixa em qualquer rede, como na primeira vez. O pacote tem 3,4 MB.

## Prior decisions

- #21: layout. #22: D4 (tela inteira), base de cartas em `filesDir/dados`, `allowBackup` desligado.
- PC: `Runs`, `Fim` e `Laco` (`hol/app.py`), `titulo_fim`, `frase_fim`, `duracao`, `milhar`, `abre_ao_iniciar`, `SEGURA_RESUMO` (`hol/painel.py`), `resumir` (`hol/estatisticas.py`), `novidades` (`hol/textos.py`), `cartas_novas` (`hol/rede.py`).
- O repositório não tem `docs/adr`.

## Verificação

| AC | Prova |
| --- | --- |
| 001, 002, 005, 017, 018, 031, 032 | teste instrumentado |
| 003, 004, 009 a 011, 016, 020, 021, 030, 033, 034 | teste instrumentado com o serviço; 033 e 034 também na API 30 |
| 007, 008, 012, 014, 015, 019, 026, 035, 037 | teste de corte nos 5 idiomas; capturas olhadas uma a uma, ao lado das da #21 |
| 006 | `PainelTest` que já existe |
| 013 | run de verdade no emulador, com o log |
| 022 a 025, 027 a 029, 040 | teste e roteiro no emulador |
| 036 | instalar uma versão por cima da outra com histórico e idioma gravados |
| 038 | body do PR |
| 039 | lista de arquivos do app antes e depois; leitura do histórico |
