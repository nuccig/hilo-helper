---
title: Android — tempos de leitura no relato, e reconhecimento das dicas mais rápido
status: approved
created: 2026-12-30
issue: 56
---

# Spec — resposta em até 3 s no Android

## Problema

Uma pessoa que testou no Android disse que as respostas demoram. A meta do dono: ler sempre em até 3 s. Nenhum celular de verdade foi medido, e o app não informa os seus tempos.

## Users & job to be done

- Quem joga no Android (experimental): ver a resposta em até 3 s.
- O dono: saber, por um relato, quanto tempo a leitura leva num celular de verdade.

## Medida antes da mudança

Emulador `hilo` (Android 15, x86_64, 4 núcleos), código de `0c8c69b`, build não depurável, 3 repetições, 2026-12-30. Mediana (mínimo a máximo), em ms.

| | Na leitura inteira | Dica sozinha |
| --- | --- | --- |
| Leitura (`Ajudante.analisar`) | 1328 (1193 a 1557) | |
| Primeira leitura do processo | 1407 (1406 a 1736) | |
| Imagens das dicas, na thread delas | 1306 (1178 a 1531) | |
| OCR | 738 (648 a 1023) | 433 (356 a 484) no `OcrTest` |
| Triagem das 945 imagens, por dica | 328 (135 a 717) | 206 (135 a 275) |
| Nota fina dos 40 finalistas, por dica | 250 (167 a 673) | 222 (169 a 307) |

As duas etapas pesam quase igual. Na nota fina, reescalar os finalistas gasta cerca de metade da CPU (432 ms de 825, somadas as 4 threads). Na triagem, refazer as janelas por bloco é cerca de 1% das operações: o peso está nos 596 milhões de produtos por dica.

## Escopo

**Dentro:**
- Os tempos das últimas respostas no texto de "Tell me what broke", nos 5 idiomas.
- O reconhecimento das dicas (`BancoDicas`) sem trabalho repetido, com resultado idêntico.
- As duas etapas medidas em separado. O corte da mais pesada, sob a regra de parada.

**Fora:**
- A lista "Not in this issue" da #56: threads, espera da aba, os 500 ms depois da mudança do painel, reuso do texto, captura menor, OCR para ARM.
- `hol/` (menos `hol/idiomas/`), site, versão, changelog, tag e release.
- Envio automático de tempos. Só vão no relato que a pessoa abre e envia.

## Critérios de aceite

- [x] **AC-001** — **GIVEN** respostas dadas desde que o app abriu **WHEN** a pessoa toca em "Tell me what broke" **THEN** o campo de detalhes traz, para cada resposta escolhida em D1: o tempo da mudança da tela até a resposta no painel, o número de leituras, o tempo do OCR, o tempo das imagens das dicas, e quantas vezes o painel mudou de lugar ou de tamanho nesse intervalo.
- [x] **AC-002** — **WHERE** ainda não houve resposta **WHEN** a pessoa abre o relato **THEN** o texto é o de hoje.
- [ ] **AC-003** — **WHEN** o tempo é contado **THEN** ele começa como D2 define e termina quando o painel recebe a resposta. Uma tela parada antes da pergunta nova não entra na conta.
- [x] **AC-004** — **WHEN** a sessão de leitura acaba **THEN** os tempos continuam no relato até o app sair da memória. Nada é gravado em disco, e nenhuma imagem nem texto do jogo entra no relato.
- [x] **AC-005** — **AFTER** a run **THEN** as frases novas existem nos 5 idiomas.
- [x] **AC-006** — **WHEN** as dicas dos testes passam pelo código novo do passo 2 **THEN** as notas da triagem e a lista final são iguais às de antes, bit a bit.
- [x] **AC-007** — **AFTER** o passo 2 **THEN** as duas etapas têm tempos separados no logcat, medidos antes e depois.
- [x] **AC-008** — **WHERE** o passo 3 muda a ordem das somas ou corta trabalho **THEN** ele só entra se todos os testes de paridade passam sem mudar golden, tolerância nem valor esperado. Senão, o código fica como no passo 2 e o PR relata os números.
- [x] **AC-009** — **AFTER** a run **THEN** o PR traz os tempos de antes e de depois, diz que são de um emulador, e não afirma nada sobre celular de verdade.
- [x] **AC-010** — **AFTER** a mudança **THEN** uma run completa do jogo, com pelo menos 30 acertos, foi jogada no emulador com o app ligado, e o PR traz o tempo de cada resposta em resumo (mediana, pior caso, quantas passaram de 3 s). Pedido do dono no gate.

## Decisões

- **D1** — Quais respostas vão no relato: as 5 últimas. O dono não escolheu entre as opções; é a recomendada. Em vez disso ele pediu a medida do AC-010.
- **D2** — Onde começa o tempo "da mudança da tela": na última captura que ainda não tinha a rodada (escolha do dono). A intenção: o número nunca é menor que o real, e pode passar dele em até uma leitura. Se antes da rodada o app viu a tela parada, conta do primeiro quadro novo. Correções do review: na releitura por prazo conta da captura anterior; tela apagada zera a conta. Limite conhecido: uma leitura que falha no meio da rodada recomeça a conta, e o número sai menor que o real. Por isso o AC-003 fica em aberto.
- **D3** — As leituras da demonstração contam: ela usa a mesma captura e o mesmo painel, e é o modo mais simples de medir um celular.
- **D4** — O tempo do OCR e o das imagens são os maiores entre as leituras daquela resposta. A releitura usa a memória das dicas e daria perto de 0.

## Decisões anteriores (não reabrir)

- #20: o PC é o oráculo. #22: a releitura usa a memória de dicas do `Leitor`. O relato abre no navegador e a pessoa vê o texto antes de enviar.

## Verificação

| AC | Prova |
| --- | --- |
| 001, 002, 003 | testes no emulador da conta e do link; ponta a ponta com a demonstração no emulador |
| 004 | teste; leitura do diff |
| 005 | gate |
| 006 | hash exato de cada `identificar` antes e depois: base com 74 linhas, sha1 `424512e5` |
| 007, 009 | logcat, 3 repetições antes e depois, mesmo build de medida |
| 010 | roteiro no emulador: o app responde, o roteiro toca no botão; tempos do logcat |
| 008 | `BancoDicasTest`, `AjudanteTest`, `LeitorTest`; diff sem golden nem tolerância |

O gate do PC só prova as frases. O valor está no Kotlin: a prova é a suíte no emulador e o CI.
