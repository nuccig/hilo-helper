---
id: 005
title: O painel flutuante aprovado
status: pending
depends_on: [004]
covers: [AC-022, AC-023, AC-024, AC-025, AC-027]
ears_pattern: WHERE/WHEN/THEN
created: 2026-12-25
---

# Task 005 — O painel flutuante aprovado

## Goal

O painel do protótipo, em todos os estados e nos 5 idiomas, com toque e arraste.

## File scope (disjoint)

- `android/app/src/main/kotlin/Painel.kt`, `Explicar.kt`
- `android/app/src/androidTest/kotlin/PainelTest.kt`, `ExplicarTest.kt`

## Governing skill

Nenhuma.

## Steps

1. **`Explicar.kt`.** Porte de `explicar` (`hol/painel.py`): todos os ramos, inclusive carta única, sem dicas, maioria do outro lado e as três frases de pulo. `STATS` como lá.
2. **Estados.** Um composable por estado, com as cores e fontes de `Estilo.kt`. Copie medidas e textos de `painel.js` e `base.css`:
   - ACIMA verde e ABAIXO azul: seta, palavra, frase, sem porcentagem;
   - PULAR com pulos, ou sem saber quantos: "Skip", seta e porcentagem do palpite;
   - PULAR com zero pulos: "Higher?" ou "Lower?", com a porcentagem;
   - espera, lilás, com os três pontos: `estado.<codigo>.titulo` e `.ajuda`. Sem animação quando o sistema a desliga;
   - `parou`, com o botão "Start again".
   O fim de run é da #23.
3. **Discos.** Como `_disco` em `hol/painel.py`: referência do app antes da base, fundo claro para logo escuro. Posição em letras. Não reconhecida: "?". Ignorada na conta: apagada.
4. **Altura.** O cartão aberto cabe na faixa livre, nos 5 idiomas. Abaixo de 390 dp de largura vale o cartão apertado do CSS. Frase longa reduz o texto antes de cortar.
5. **Toque e arraste.** Toque encolhe e abre. Arraste começa a 8 dp. O painel fica dentro da tela. O X aparece ao arrastar, centro a 72% da altura, 64 dp, raio de soltar de 56 dp, vermelho quando o dedo está em cima. Soltar no X para a leitura. `ACTION_CANCEL` desiste. Um segundo dedo não conta.
   O arraste move a janela com `updateViewLayout`; use coordenadas da tela (`rawX`, `rawY`), porque as do Compose andam junto com a janela.
   O ponto guarda a posição escolhida; o cartão só se ajusta à tela.
6. **Lugar inicial.** Centro da faixa entre os botões do jogo e a barra do sistema: a base fica 24 dp acima da borda de baixo, ou acima da barra de três botões.
7. **Acessibilidade.** O painel é um botão com nome: "Open panel" ou "Shrink panel". A resposta é anunciada quando muda.
8. `retangulos()` devolve o cartão com a sombra, e o X quando visível.

## Acceptance check

- [ ] `ExplicarTest`: um caso por ramo, com a frase em inglês comparada à que `explicar` do PC dá.
- [ ] `PainelTest`, nos 5 idiomas e em cada estado: altura dentro da faixa, nenhum texto cortado.
- [ ] `PainelTest`: toque, arraste curto, arraste até a borda, soltar no X, cancelar.
- [ ] Uma captura por estado, em inglês, e as mesmas em russo, sobre fundo nosso, fora do repositório. Compare cada uma com a do protótipo e escreva as diferenças no Report.

## Context

- `CONTEXTO.md` desta run. A posição do X e o custo dela são decisão do dono: não mude.
- O contrato com o serviço nasceu na task 004. Se precisar mudá-lo, diga no Report antes de mexer em `CapturaService.kt`.
