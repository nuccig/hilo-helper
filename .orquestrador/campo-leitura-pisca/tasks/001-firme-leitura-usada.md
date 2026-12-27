---
id: 001
title: Firme compara a leitura usada de cada campo
status: done
depends_on: []
covers: [AC-001, AC-002, AC-003, AC-004, AC-005, AC-006, AC-007, AC-008]
created: 2026-12-27
---

# Task 001 — `Firme` compara a leitura usada de cada campo

## File scope

- `hol/app.py`, só a classe `Firme`
- `hol/testes.py`, só `testar_firme`, só linhas novas

## Governing skill

none.

## Contexto

Leia `spec.md` desta run, a classe `Firme` e `por_campo` em `hol/app.py`, e `testar_firme` em `hol/testes.py`.

"Usadas" = o conjunto `(campo, valor com alternativas, sem ordem)` da leitura que `por_campo` escolhe em cada campo.
`Firme.dicas` já monta esse par para todas as leituras. Reaproveite a mesma expressão, sem duplicar.

Regra final de `Firme.ler`:

1. Pergunta nova: recomeça. Como hoje.
2. Há resposta e as usadas de agora são iguais às usadas da resposta: a resposta fica.
3. Senão, a resposta reabre quando:
   - uma leitura da tela, de qualquer campo, não bate com nenhuma leitura da resposta (a expressão de hoje); ou
   - uma leitura usada na resposta continua na tela e perdeu (a expressão de hoje, por `valor`), e o par dela, com as
     alternativas e sem ordem, não está nas usadas de agora.
4. Uma leitura "se repete" quando todas as leituras são iguais às do quadro anterior (como hoje), **ou** as usadas são
   iguais às usadas do quadro anterior. Sem resposta:
   - com três campos distintos: aceita se a tela está parada ou se a leitura se repete;
   - com menos: aceita se a leitura se repete e já passou `INSISTIR`.

Armadilhas:

- As duas metades da regra 4 são necessárias. Só as usadas: duas confianças quase iguais que se alternam nunca respondem
  (achado 6 do #43). Só todas as leituras: é o defeito da issue #45.
- Depois de `recomecar`, o quadro anterior não conta: as duas comparações da regra 4 têm de dar falso.
- `reler` conta campos distintos. Não mude o resultado dele.
- Sem campo repetido, usadas = todas as leituras, e nada muda.
- Não guarde leituras toleradas entre quadros. Foi medido e rejeitado: deixa a resposta velha na tela.

## Steps

1. Testes primeiro, no fim de `testar_firme`, com o `ler` e o `clube` locais. Um caso por AC:
   - AC-001: `clube=1` (0,9) e `posicao` fixos, `clube=21` (0,55) presente em leituras alternadas. A resposta sai na
     primeira leitura depois de 1,2 s, e é a mesma (`is`) nas seguintes.
   - AC-002: o mesmo, com o valor fraco diferente em cada leitura.
   - AC-003: `nacao` 18 com alternativa 215 (0,60) e `nacao` 215 com alternativa 18 (0,55), `posicao`. Aceita. Depois as
     confianças se invertem: a resposta fica. Depois `posicao` sai da tela, ainda invertidas: a resposta fica.
   - AC-004: aceita com `clube=1` (0,9) e `posicao`. Aparece `clube=21` (0,55): a resposta fica.
   - AC-005: `clube=1` (0,60) fixo, `clube=21` (0,90) em leituras alternadas: nenhuma resposta, até 3 s.
   Cubra AC-001 e AC-002 com `parada=False` e com `parada=True`.
2. Rode sem a correção. Cite que AC-001 a AC-004 falham, um por um. AC-005 já passa hoje: ele prende a escolha D2.
   Para provar que ele testa algo, troque por um momento a regra 4 por "as usadas estão entre as leituras do quadro
   anterior, com os mesmos campos" e cite que ele falha. Desfaça.
3. Mude `Firme`. O menor diff que cumpre a regra. Atualize a docstring da classe para a regra nova, curta.
4. Rode `.venv/Scripts/python -m hol.testes --completo`, sem pipe, e leia o exit code.

Não toque em `android/`, idiomas, versão ou changelog. Nenhum teste existente muda.

## Done when

- [x] Vermelho sem a correção, verde com ela, os dois citados por AC.
- [x] Gate com exit 0.
- [x] `git diff` só nos dois arquivos; em `hol/testes.py`, só linhas novas.
