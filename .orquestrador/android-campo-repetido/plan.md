---
title: Plano — android-campo-repetido
status: approved
---

# Plano

Sem dependência nova e sem ADR. `ler`, `reler`, `recomecar` e `paradas` mantêm a assinatura: `CapturaService` não muda.

## Desenho

1. **`porCampo(dicas)`** em `Ajudante.kt`, porte de `por_campo` (`hol/app.py`). `analisar` e `Firme` usam a mesma função. O campo fica na posição em que apareceu primeiro: a ordenação é estável e depende disso.
2. **`Firme.ler`**: porte literal da regra final do #51. `Firme` passa a guardar também as leituras usadas do quadro anterior.
3. **Grupo `analisar`** de `android.preparar`: casos com campo repetido, os mesmos de `testar_leitura`.
4. **Grupo novo `firme`**: sequências de leituras com a resposta do PC a cada passo. O teste no Kotlin repete a sequência e compara.

## Trade-offs

D1 — origem das sequências do grupo `firme`:

| Opção | Consequência |
| --- | --- |
| **A. Gravar o que `testar_firme` faz, mais sequências sorteadas com semente fixa** (escolhida pelo dono) | Todo caso que o PC ganhar em `testar_firme` chega ao Android sem cópia. O sorteio cobre combinações que ninguém escreveu. `android.preparar` passa a importar `hol.testes` |
| B. Só gravar o que `testar_firme` faz | Menor. Só cobre os casos já pensados |
| C. Copiar os casos à mão para `FirmeTest.kt` | Não muda `preparar.py`. É a cópia manual que deixou esta diferença passar, e não cumpre o "Done when" da issue |

## Tasks

| AC | Task |
| --- | --- |
| AC-001, AC-002 | 001 |
| AC-003 | 002 |
| AC-004, AC-005, AC-006 | 001 e 002 |

Em série: as duas mudam `android/preparar.py`, e a 002 usa `porCampo`, da 001.

## Riscos

- `reler` devolve infinito, e o JSON não aceita infinito: o grupo grava a decisão com uma marca.
- O PC compara a resposta por identidade: o grupo grava o número do passo que virou resposta.
