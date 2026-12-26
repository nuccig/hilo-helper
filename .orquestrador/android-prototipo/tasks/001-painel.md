---
id: 001
title: Painel sobre a rodada inventada e script de captura
status: pending
depends_on: []
covers: [AC-001, AC-002, AC-003, AC-004, AC-005, AC-006, AC-007, AC-008, AC-009, AC-010, AC-017, AC-018, AC-019]
ears_pattern: WHERE/WHEN/THEN
created: 2026-12-25
---

# Task 001 — Painel sobre a rodada inventada e script de captura

## Goal

O dono abre uma página e vê o painel em cada estado, em tamanho de celular. Um script captura e mede tudo.

## File scope (disjoint)

Em `.orquestrador/android-prototipo/`:

- `prototipo/index.html`, `prototipo/base.css`, `prototipo/rodada.js`, `prototipo/painel.js`
- `prototipo/capturar.mjs`, `prototipo/textos-novos.md`
- `capturas/painel-*.png`

## Governing skill

`frontend-design:frontend-design`. A identidade já existe: siga as cores e as fontes abaixo, não invente outra.

## Steps

1. Leia `hol/painel.py` (cores, `explicar`, `_conselho`, `_fim`, `_dicas`), `site/estilo.css` e `hol/idiomas/{en,ru}.json`.
2. Desenhe a rodada do zero em HTML/CSS/SVG. Use as proporções da seção Context. Nada de arte, logo ou escudo do jogo.
3. Construa os estados do painel, com os ids da tabela.
4. Ligue os gestos com Pointer Events: toque encolhe e abre; arrastar move; durante o arraste aparece o alvo X; soltar nele remove o painel.
5. Escreva `capturar.mjs` sem dependência: Chrome sem janela, `--remote-debugging-port=0`, perfil temporário, WebSocket do Node.
6. Rode o script. Olhe cada PNG com `Read` e corrija o que estiver feio, cortado ou desalinhado.

## Estados do painel

| id | Conteúdo em inglês |
| --- | --- |
| `higher` | ↑ Higher · "All 37 possible cards are higher." · 3 dicas |
| `lower` | ↓ Lower · "All 21 possible cards are lower." · 3 dicas |
| `skip` | » Skip · "↑ 62%" · "23 of 37 possible cards are higher." + "Use a skip: you have 2." · 3 dicas |
| `risk` | ↑ Higher? · "↑ 62%" · "23 of 37 possible cards are higher." + "No skips: risk Higher." · 3 dicas |
| `waiting` | "Finding the game" + "Open Higher or Lower." · três pontos |
| `stopped` | "Reading stopped" + frase curta · botão "Start again" |
| `run-over` | "What a run!" · Streak 64, Points 1,240, Record 81 · "17 short of your record." · "Your stats ›" |
| `shrunk` | ponto com só a cor; mostre as quatro cores (verde, azul, amarelo, lilás) numa captura à parte `shrunk-colors` |
| `dragging` | painel fora do lugar, alvo X embaixo |

Os textos seguem as chaves de `hol/idiomas`: `palavra.*`, `frase.certeza.*`, `frase.parte.*`, `frase.usar_pulo.*`, `frase.arriscar`,
`palavra.duvida`, `fim.*`, `estado.procurando.*`. Em russo, use os textos de `ru.json` com os mesmos números.
Frase sem chave igual é nova: escreva em inglês e russo e registre em `textos-novos.md`.
A rodada e o painel contam a mesma história: a mesma pergunta, as mesmas dicas e os mesmos pulos.
Em `run-over` a tela de trás é a de fim, com um botão no lugar de LOWER/HIGHER.

## Acceptance check

- [ ] `node prototipo/capturar.mjs` sai 0 e grava um PNG de exatamente 1080x2400 por estado e idioma (en, ru).
- [ ] O script falha se o cartão aberto na posição inicial sai da zona livre, em en ou ru, a 412 dp.
- [ ] O script falha se um texto é cortado ou sai da tela, a 412 e a 360 dp.
- [ ] O script falha se um texto tem contraste menor que 4,5:1 com o fundo dele.
- [ ] O script falha se o ponto encolhido tem área de toque menor que 48x48 dp.
- [ ] O script toca o painel (encolhe), toca de novo (abre), arrasta (move e mostra o X) e solta no X (some).
- [ ] Prove cada medida: quebre a página de propósito, veja o script falhar, desfaça.
- [ ] Sem o script, abrir `prototipo/index.html` com dois cliques funciona (`file://`, sem servidor, sem módulos ES).

## Validation criteria

O script inteiro termina em cerca de um minuto. Reuse uma instância do Chrome para todas as capturas.

## Context

**Tela medida** (Pixel 7: 1080x2400 px, 2,625 px por dp). Posições em px do aparelho:

| Item | y | x |
| --- | --- | --- |
| Título da tela | 182–238 | centro |
| Nível e moedas | 276–324 | |
| CURRENT POINTS / STREAK (rótulo; número) | 400–440; 450–506 | centro em 270; 810 |
| SKIPS (número; rótulo) | 521–565; 590–638 | centro em 540; 1000 |
| Carta (overall 879–965, nome 1213–1265, stats 1264–1345) | | 325–755 |
| Círculos das dicas, na borda direita | centros 886, 1059 e 1232; raio 72 | 956 |
| WILL THE NEXT … BE HIGHER OR LOWER? | 1596–1642 | 122–958 |
| Botões LOWER (esq.) e HIGHER (dir.) | 1711–1943 | metades da tela |
| Botão PLAY NEXT ROUND | 1711–1943 | centro |
| Barra de gestos | 2337–2400 | |

Zona livre do cartão: 1943 a 2337 px, ou 740 a 890 dp. Deixe 4 dp de folga em cima e embaixo: o cartão tem no máximo 142 dp.

**Decisões do dono:** o cartão mostra seta, palavra, porcentagem, frase e dicas em miniatura, sem a carta atual.
Higher e Lower não mostram porcentagem. Fechar é arrastar até o X. O fim de run é compacto. O ponto encolhido só tem cor.
O selo "experimental" fica no cartão aberto e não disputa atenção com a resposta.

**Cores:** Higher `#0a8045` com branco (T1). Lower `#2459d6` com branco. Skip `#ffc23c` com `#3a2600`. Espera `#e7e2f5` com `#231942`.
Fim `#3b2a78`, fim bom `#6b2be0`, com branco. Roxo `#5b3fc0`. Folha branca com tinta `#231942`.
A resposta é o que se lê de canto de olho: a palavra é o maior texto do cartão.

**Fontes:** Anybody (títulos) e Atkinson (texto), de `../../../site/fontes/`. Se faltar cirílico, use uma alternativa do sistema e diga no Report.

**Proibido:** tocar `android/`, `hol/`, `site/`; usar emulador ou `adb`; abrir ou copiar arquivos de `~/hilo-spike`.
