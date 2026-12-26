---
title: Android panel and screens prototype
status: approved
created: 2026-12-25
---

# Spec — Protótipo do painel e das telas do Android

## Problem

No PC, o painel fica ao lado da janela do celular. No Android, ele flutua sobre o próprio jogo e
disputa espaço com os botões. O dono precisa ver e aprovar o layout antes da construção das telas.

## Users & job to be done

- O dono do projeto olha as capturas no PR. Ele aprova o layout ou pede mudanças.
- As issues #22 e #23 constroem o que foi aprovado.

## Medidas que o layout respeita

Fonte: posições de texto e de cor num quadro do jogo no AVD `hilo` (Pixel 7, 1080x2400, 420 dpi).
Nenhuma imagem do jogo foi aberta, copiada ou publicada.

| Medida | px | dp |
| --- | --- | --- |
| Tela | 1080 x 2400 | 411 x 914 |
| Base dos botões LOWER e HIGHER | y ≈ 1943 | y ≈ 740 |
| Barra de gestos (24 dp, padrão do Android, não medida) | 63 | 24 |
| Faixa livre entre os botões e a barra | ≈ 394 | ≈ 150 |

O botão PLAY NEXT ROUND, da tela entre rodadas, tem o texto em y ≈ 1782 a 1917 px. A faixa livre serve às duas telas.

## Scope

**In:**
- Uma página HTML que mostra o painel e as telas em tamanho de celular.
- O painel em cada estado, sobre uma rodada inventada, desenhada do zero com as proporções medidas.
- As telas do app: primeira vez e permissões, menu, guia, estatísticas, demonstração, novidades.
- Capturas em 1080x2400, no body do PR.
- A lista das frases novas em inglês, para a #22 e a #23 traduzirem.

**Out (explicit non-goals):**
- Código de produção, Kotlin e qualquer arquivo em `android/`. O emulador.
- Mudança em `hol/`, `site/` ou `projeto.json`.
- Tradução das telas do app. Frases novas nos 5 idiomas são da #22 e da #23.
- Tema escuro, tablet, celular deitado e letra ampliada do sistema.
- Imagem do jogo no repositório ou no PR.

## Decisions

| # | Decisão | Origem |
| --- | --- | --- |
| D1 | O cartão mostra seta, palavra, porcentagem, frase e uma fila de dicas em miniatura. Ele não mostra a carta atual. | dono, 2026-12-25 |
| D2 | Arrastar mostra um alvo X embaixo. Soltar o painel nele para a leitura. A notificação também tem Parar. | dono, 2026-12-25 |
| D3 | As telas saem em inglês. Os estados do painel saem também em russo. | dono, 2026-12-25 |
| D4 | Um toque encolhe o painel a um ponto só com a cor. O painel começa embaixo e pode ser arrastado. | issue #21 |
| D5 | Selo "experimental" no painel e item fixo "Tell me what broke" no menu. | issue #21 |
| D7 | O fim de run é compacto: título, sequência, pontos, recorde e atalho. Tem a altura do cartão normal. | dono, 2026-12-25 |
| D6 | As cores são as do PC, com o verde um pouco mais escuro (`#0a8045`), por contraste. | dono, 2026-12-25 |

## Acceptance criteria

### Painel

- [x] **AC-001** — **WHERE** o painel está em Higher ou Lower **WHEN** a captura é feita **THEN** ela mostra seta, palavra, frase, fila de dicas e selo "experimental", sem porcentagem, como no PC.
- [x] **AC-002** — **WHERE** o painel está em Skip **WHEN** há pulos **THEN** a captura mostra "Skip", a seta e a porcentagem do palpite e a frase que manda usar um pulo.
- [x] **AC-003** — **WHERE** o painel está em Skip **WHEN** não há pulos **THEN** a captura mostra "Higher?" com a porcentagem e a frase que manda arriscar.
- [x] **AC-004** — **WHERE** o app espera o jogo **WHEN** a captura é feita **THEN** o painel é lilás e diz o que falta.
- [x] **AC-005** — **WHERE** a captura de tela terminou **WHEN** a captura do protótipo é feita **THEN** o painel diz que a leitura parou e tem um botão para recomeçar.
- [x] **AC-006** — **WHERE** uma run terminou **WHEN** a captura é feita **THEN** o painel mostra sequência, pontos, recorde e um atalho para as estatísticas.
- [x] **AC-007** — **WHERE** o painel está encolhido **WHEN** a captura é feita **THEN** só um ponto com a cor da resposta aparece, com área de toque de pelo menos 48 dp.
- [x] **AC-008** — **WHILE** o painel está aberto na posição inicial **THEN** ele fica inteiro entre a base dos botões e a barra de gestos, em todos os estados, em inglês e em russo.
- [ ] **AC-009** — **WHILE** o painel é arrastado **THEN** um alvo X aparece embaixo. Uma captura mostra isso.
- [ ] **AC-010** — **WHEN** o dono abre a página e toca no painel **THEN** o painel encolhe, e outro toque o abre de novo. Arrastar move o painel.

### Telas do app

- [x] **AC-011** — **WHERE** é a primeira vez **WHEN** a captura é feita **THEN** a tela explica as permissões (sobrepor apps, notificação, captura a cada sessão) e mostra o download das cartas.
- [x] **AC-012** — **WHERE** o menu está aberto **WHEN** a captura é feita **THEN** ele tem começar a leitura, "Tell me what broke", estatísticas, guia, demonstração, novidades, idioma, cartas, café e versão, com o selo "experimental".
- [x] **AC-013** — **WHERE** o guia está aberto **WHEN** as capturas são feitas **THEN** elas ensinam a começar, o que cada cor manda fazer, e os gestos do painel.
- [x] **AC-014** — **WHERE** há runs gravadas **WHEN** a captura das estatísticas é feita **THEN** ela mostra os mesmos nove números do PC e as runs recentes.
- [x] **AC-015** — **WHERE** a demonstração está aberta **WHEN** a captura é feita **THEN** ela mostra uma rodada inventada, o painel com a resposta, a explicação e a navegação.
- [x] **AC-016** — **WHERE** o app acabou de atualizar **WHEN** a captura das novidades é feita **THEN** ela mostra a versão e a lista de mudanças.

### Qualidade e entrega

- [x] **AC-017** — **WHILE** a tela tem 411 ou 360 dp de largura **THEN** nenhum texto é cortado nem sai da tela, em todos os estados e telas.
- [x] **AC-018** — **WHILE** há texto sobre cor **THEN** o contraste é de pelo menos 4,5:1, medido por script.
- [x] **AC-019** — **AFTER** a implementação **THEN** o diff só toca `.orquestrador/android-prototipo/`.
- [x] **AC-020** — **AFTER** a run **THEN** o body do PR mostra todas as capturas em 1080x2400, e a issue #21 tem o link.

## Verification

- AC-008, AC-017 e AC-018: um script mede a página no Chrome sem janela e falha com exit ≠ 0.
- AC-010: o mesmo script toca e arrasta o painel.
- Demais ACs: o controller olha cada captura. O dono dá a aprovação final no PR.

## Not confirmed por esta run

- A faixa livre vem de um só aparelho. Em celular real, ou com barra de três botões (48 dp), ela muda.
- A tela de fim de run do jogo não foi medida.

## References

- `hol/painel.py`, `hol/tutorial.py`, `hol/estatisticas.py`, `hol/novidades.py`, `hol/demo.py`, `hol/idiomas/`.
- `site/estilo.css`: cores e o celular desenhado da página.
