---
id: 005
title: O guia de três passos e a primeira vez
covers: [AC-019, AC-020, AC-021, AC-022, AC-023, AC-024, AC-037]
depends_on: [004]
skills: []
scope:
  - android/app/src/main/kotlin/{Guia,Painel,MainActivity}.kt
  - android/app/src/main/AndroidManifest.xml
  - android/app/src/androidTest/kotlin/{GuiaTest,TelasTest,CapturaTest,DemoTest,Ouro}.kt
---

# 005 — Guia

## O que fazer

1. `Guia.kt`: `Activity`, retrato, não exportada. Três passos como `tela-guide-{start,colors,panel}-en.png` e `telas.js`. Pé com Voltar, os três pontos (`android.guia.passo`) e Avançar. O Voltar do sistema volta um passo e, no 1, sai. O passo sobrevive a recriar a tela.
   Passo 1: o desenho do passo 2 muda (D2 da spec). No lugar da escolha, o botão do pedido do Android (`android.guia.comecar.2.botao`). O celular em miniatura do passo 3 é desenho nosso, sem texto que precise de tradução.
   Passo 2: "See the demo" só quando o app está pronto (dito por quem abre o guia).
   Passo 3: `android.guia.treinar` só aparece quando há painel para treinar.
2. **Painel de exemplo.** `Painel` ganha o tipo da janela como parâmetro, com o de hoje de padrão. No guia, a janela é da própria `Activity`: não pede permissão. Resposta de exemplo verde, com dicas que existem sem as cartas baixadas (`hol/referencias` e a posição). O X fecha o exemplo. Com `CapturaService.ativo` e o painel dele na tela, não crie outro.
   Ele some ao sair do passo 3, ao fechar o guia e quando a tela sai da frente; volta quando a tela volta. Sem janela vazada no log.
   O painel não cobre os botões do pé: veja `.a-sobre-painel` em `base.css`.
3. **`MainActivity`.** Linha `menu.tutorial` depois das estatísticas. "See how" (`android.ver_como`, botão de contorno) na linha da captura da primeira tela. O guia é aberto com `registerForActivityResult`: `RESULT_OK` ("Start playing") chama `abrirSePronto(PedirCaptura)`.
4. **Primeira vez.** `abreAoIniciar(guiaVisto, versaoVista, versao, temNovidades)`: porte de `hol/painel.py:140`, pura. A task 006 liga as novidades; aqui, `temNovidades` é falso. Quando o app chega ao menu, por "Continue" ou direto, o guia abre se nunca foi visto. Fechar o guia de qualquer jeito grava `guia_visto`.

## Acceptance check

- [ ] `GuiaTest`: ir e voltar pelos passos; o exemplo aparece só no passo 3, encolhe, se move, some no X e ao sair; sem a permissão de sobrepor também; com a leitura ligada não há segundo painel.
- [ ] `GuiaTest`: `abreAoIniciar` com os cinco casos de `testar_novidades` (`hol/testes.py:182`).
- [ ] `TelasTest`: os três passos e a primeira tela com "See how", 5 idiomas, 412 e 360 dp, sem corte.
- [ ] No emulador, do zero: "See how" → fechar → permissões → "Continue" vai direto ao menu (o guia já foi visto). Do zero sem "See how": "Continue" abre o guia uma vez.
- [ ] "Start playing" abre o pedido da captura; sem permissão, a primeira tela.
- [ ] Os testes que abrem `MainActivity` gravam `guia_visto` antes, num lugar só.
- [ ] Capturas dos três passos em en e ru, fora do repositório, com o caminho no Report.
