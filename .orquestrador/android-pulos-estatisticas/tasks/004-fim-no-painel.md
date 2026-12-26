---
id: 004
title: A run no laço, o cartão de fim e a notificação por estado
covers: [AC-003, AC-004, AC-005, AC-006, AC-007, AC-008, AC-009, AC-010, AC-011, AC-012, AC-033, AC-034, AC-039]
depends_on: [003]
skills: []
scope:
  - android/app/src/main/kotlin/{CapturaService,Painel,Demo}.kt
  - android/app/src/androidTest/kotlin/{CapturaTest,PainelTest,DemoTest}.kt
---

# 004 — Fim de run no painel

## O que fazer

1. **Laço.** `Runs` é do serviço (`filesDir/runs.csv`). Depois de decidir `mostrada`, chame `runs.ver(leitura, mostrada)` para toda leitura que veio, pronta ou não, como `Laco.run` (`hol/app.py:574`). Erro aqui vira log e nunca derruba a leitura. Não chame enquanto a tela `Demo` está visível (visível, não só criada).
2. **Cartão.** `painel-run-over-en.png` e `-ru.png`; medidas `.fim`, `.media`, `.numeros`, `.atalho` e `.estreito .fim` em `base.css`; estrela em `painel.js:31`. Bom (recorde novo ou 50+): `#6b2be0` com a estrela. Comum: `#3b2a78`, sem estrela, título na borda. Selo na linha da frase. Recorde nulo: "-".
   "Your stats" tem 48 dp de toque e não encolhe o painel. O anúncio do leitor de tela inclui título, frase e os três números.
3. **Quanto dura.** `estado(s)` não apaga o resumo quando `s` está em `SEGURA_RESUMO` (`hol/painel.py:44`). `mostrar`, `parou` e os outros estados apagam. Encolhido continua encolhido, com o ponto na cor do cartão.
4. **Atalho.** O serviço abre `Estatisticas` com `FLAG_ACTIVITY_NEW_TASK`.
5. **Notificação (achados 17 e 18).** Título pelo estado: com sessão, `android.servico.titulo`; sem ela, `android.parou.titulo`, ou `estado.erro_carregar.titulo` se não carregou. Atualize quando a sessão acaba e quando volta. Depois de `onDestroy` nada publica: a mensagem que `aoTrocar` pôs na fila não pode rodar, e `onDestroy` termina com `cancel(AVISO)`.
   O fix anterior (fb60994, revertido em 62293c2) deixou uma notificação órfã no Android 11. Leia os dois commits antes de escrever.

## Acceptance check

- [ ] `PainelTest`: o cartão bom, o comum e o sem recorde, nos 5 idiomas, a 412 e a 360 dp, sem corte e dentro da faixa livre; sequência 999, pontos 9.999.999.
- [ ] `PainelTest`: resumo + cada estado de `SEGURA_RESUMO` fica; resposta e `parou` trocam; encolhido fica encolhido com a cor certa.
- [ ] `CapturaTest`: o Android encerra → título "Reading stopped"; "Start again" → "reading the screen" de novo; parar depois disso não deixa notificação; trocar o idioma e parar na mesma passada da thread principal não deixa notificação (falha sem a correção).
- [ ] `CapturaTest`: tocar em "Your stats" abre `Estatisticas` sem parar a leitura, e Voltar devolve a tela que estava na frente.
- [ ] `DemoTest`: com a leitura ligada, passar pelas três rodadas não muda o histórico.
- [ ] A run continua depois de "Start again": o mesmo `Runs`, com as respostas de antes.
- [ ] Capturas do cartão em en e ru, bom e comum, fora do repositório, com o caminho no Report.

## Context

- `naTela { }` descarta o que é de uma geração antiga. O `Fim` já gravado não pode se perder por isso só no painel: diga no Report o que acontece.
- Não há tela RESULTS nossa. Se precisar de uma leitura de ponta a ponta, injete `Leitura` pronta: o controller joga a run de verdade no verify.
- Para a API 30: o verify roda os seus testes lá. Não use API acima da 30 sem conferir a versão.
