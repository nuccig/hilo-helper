---
title: Plano — android-rotacao-captura
status: approved
---

# Plano

Uma task, um arquivo: `android/app/src/main/kotlin/CapturaService.kt`, função `redimensionar`. Sem dependência nova, sem ADR.

## Ordem nova da troca

1. Criar o leitor novo.
2. Sob `trava`: soltar `ultima`, publicar o leitor novo, guardar o velho.
3. `vd.surface = novo.surface`.
4. `vd.resize(...)`. O Android recalcula a escala aqui, já com a superfície nova.
5. Fechar o leitor velho, também se 3 ou 4 falhar.

## Trade-offs

| Opção | Resultado |
| --- | --- |
| **Leitor, superfície, `resize`** (escolhida) | 40 de 40 com pausa; muda poucas linhas |
| Conferir a escala e pedir outra vez depois de um tempo | esconde a corrida e pode perder a pausa longa |
| Criar outro `VirtualDisplay` a cada rotação | o Android 14 proíbe um segundo na mesma projeção |

## Teste

Nenhum teste novo no repositório: a pausa que torna a corrida certa teria de entrar no código do app. O teste que já existe cobre o fluxo, e as 60 repetições por lado medem o conserto.

## Riscos

- O caminho antigo (Android 11 a 13) usa a mesma função. O PR diz o que foi medido nele.
- `resize` e superfície são duas chamadas: um quadro intermediário pode sair em escala errada e agora entra em `ultima`. O quadro seguinte ao `resize` o substitui.

| AC | Task |
| --- | --- |
| AC-001 a AC-005 | 001 |
