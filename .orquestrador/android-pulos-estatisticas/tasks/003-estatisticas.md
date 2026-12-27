---
id: 003
title: A tela de estatísticas
covers: [AC-014, AC-015, AC-016, AC-037]
depends_on: [001, 002]
skills: []
scope:
  - android/app/src/main/kotlin/{Tela,Estatisticas,MainActivity}.kt
  - android/app/src/main/AndroidManifest.xml
  - android/app/src/androidTest/kotlin/{TelasTest,EstatisticasTest}.kt
---

# 003 — Estatísticas

## O que fazer

1. `Tela.kt`: mova de `MainActivity.kt` a moldura (`Tela`, `Selo`, `Divisor`, `Linha` e os traços) sem mudar o visual do que existe. A moldura ganha a barra opcional com voltar e título (`.a-barra`, `.a-voltar` em `base.css`); com a barra não há selo, como no protótipo. O nome do botão é `tutorial.voltar`.
2. `Estatisticas.kt`: `Activity` com `taskAffinity=""`, retrato, não exportada. Lê `filesDir/runs.csv` por `Runs.historico`, fora da thread da tela, e de novo quando `Runs.versao` muda. Layout de `tela-stats-en.png`: nove números em cima, frases e tabela das 8 últimas embaixo. Conteúdo de `hol/estatisticas.py:50-92`.
   Run sem tempo mostra "-". Sem runs: só `estat.vazia`.
   Os composables recebem os dados prontos, para o teste.
3. Menu: a linha `menu.estatisticas` como primeira linha, como em `tela-menu-en.png`.

## Acceptance check

- [ ] `TelasTest` cobre a tela cheia, a vazia e o menu, nos 5 idiomas, a 412 e a 360 dp, com números grandes (1.234.567 pontos, 123 h 45): nada cortado, alvos de 48 dp.
- [ ] `EstatisticasTest`: com 10 runs, aparecem 8, da mais nova para a mais antiga, e os nove números batem com `resumir`; gravar mais uma com a tela aberta muda os números; sem runs, só a frase.
- [ ] As telas que já existiam continuam iguais: compare capturas do menu e da primeira tela de antes e depois.
- [ ] Capturas da tela em en e ru, fora do repositório, com o caminho no Report.
