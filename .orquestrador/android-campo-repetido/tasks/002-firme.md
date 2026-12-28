---
id: 002
title: Firme segue a regra final do PC
status: done
depends_on: [001]
covers: [AC-003, AC-004, AC-005, AC-006]
---

# Task 002 — Firme segue a regra final do PC

## Escopo de escrita

- `android/app/src/main/kotlin/Firme.kt`
- `android/preparar.py`: função nova `firme`, a chamada em `main` e os imports
- `android/app/src/androidTest/kotlin/FirmeTest.kt`: só linhas novas

## Skill de domínio

Nenhuma.

## Contexto

Leia `spec.md` e `plan.md` desta pasta, a classe `Firme` e `por_campo` em `hol/app.py` (a referência), e `testar_firme` em `hol/testes.py`. `porCampo` já existe em `Ajudante.kt` (task 001).

Regra final, do #51. "Leitura" é o par (campo, valor com alternativas, sem ordem). "Usadas" são as de `porCampo`.

1. Pergunta nova recomeça.
2. Usadas iguais às da resposta: a resposta fica.
3. Senão, reabre quando:
   - uma leitura da tela, usada ou não, não tem valor em comum com nenhuma leitura daquele campo no quadro da resposta; ou
   - uma leitura usada na resposta segue na tela (mesmo valor principal), outro valor principal daquele campo vale agora, e o par da resposta, sem ordem, não está entre as usadas de agora.
4. Um quadro se repete quando todas as leituras são iguais às do anterior, ou quando as usadas são. Recomeçar esquece o anterior.
5. Sem resposta, aceita quando: três campos distintos e (tela parada ou quadro repetido); ou quadro repetido e 1,2 s desde o recomeço.
6. `reler` conta campos distintos.

**Grupo `firme` (`preparar.py`)**, conforme D1 no `plan.md`:

- Grave as sequências de `hol.testes.testar_firme` com uma subclasse de `Firme` que anota cada `ler`, posta no lugar de `hol.testes.Firme` durante a chamada e desfeita em `finally`. Fique com as sequências de dois passos ou mais. `testar_firme` compara por identidade e às vezes passa o mesmo `Conselho` duas vezes: cada passo precisa de um número sem ambiguidade.
- Some sequências sorteadas com `random.Random(47)`: campo repetido, confianças empatadas, alternativas em ordem trocada, `desconhecida`, tela parada, dica que sai e volta, troca de pergunta. Intervalos que cruzem 1,2 s.
- Cada passo grava: hora, `parada`, pergunta, dicas (campo, valor, conf, alternativas), o número do passo que é a resposta (ou nulo), e `reler`: `0`, `"nunca"` para infinito, ou a hora.
- Conferências, no estilo das que já existem: há sequência com campo repetido e resposta; há resposta que reabre com campo repetido; há resposta que fica quando a leitura fraca muda.

**`FirmeTest`**: um teste novo que repete cada sequência do grupo e compara a resposta (por identidade, pelo número do passo) e `reler`. A falha diz a sequência e o passo. Use só `ler` e `reler`: o teste precisa compilar também com o `Firme.kt` antigo.

`hol/` não muda. `ler`, `reler`, `recomecar` e `paradas` mantêm a assinatura.

## Verificação

A mesma da task 001. O controller roda os testes no emulador.

## Aceite

`FirmeTest` passa com o porte e falha com o `Firme.kt` de `3a5af4a`.
