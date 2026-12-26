---
title: macOS — não avisar de versão sem arquivo de Mac
status: approved
created: 2026-12-25
issue: 32
---

# Spec — aviso de versão nova só quando há arquivo de Mac

## Problema

Uma falha no job de macOS não segura o release (#17). Um release publicado pode ter só o instalador de Windows. O app
de Mac avisa dessa versão e leva a pessoa a uma página sem nada para Mac.

## Users & job to be done

Quem usa o app no Mac: saber de uma versão nova só quando pode baixá-la.

## Scope

**In:**
- `programa_novo`, em `hol/rede.py`: no Mac, devolve `None` se o último release não tem `HiLo-Helper-macOS.zip`.
- Um teste em `hol/testes.py`, com uma resposta falsa do release.

**Out:**
- Procurar um release mais antigo que tenha o arquivo de Mac.
- Texto novo, `hol/painel.py`, `VERSAO`, `CHANGELOG.md` e `novidades`. O app de Mac ainda não saiu.
- Atualização pelo app no Mac. O botão de Mac do site (#18, D2).

## Acceptance criteria

- [ ] **AC-001** — **GIVEN** o app no Mac **WHEN** o último release é mais novo e não tem `HiLo-Helper-macOS.zip`
      **THEN** `programa_novo` devolve `None`.
- [ ] **AC-002** — **GIVEN** o app no Mac **WHEN** o último release é mais novo e tem o arquivo **THEN** `programa_novo`
      devolve o mesmo resultado de hoje.
- [ ] **AC-003** — **GIVEN** o app no Windows **WHEN** o último release é mais novo **THEN** o resultado é o de hoje,
      com ou sem o arquivo de Mac no release.
- [ ] **AC-004** — **WHEN** `python -m hol.testes` roda, em qualquer sistema, **THEN** ele prova os três casos acima com
      uma resposta falsa, sem internet.

## Constraints

- O sistema vem de `pastas.EH_MAC`, lido na hora da chamada, como em `atualiza_sozinho`.
- O CI roda os testes no Windows e no macOS. Cada caso força o sistema.

## Decisões anteriores (não reabrir)

- Falha no macOS nunca segura o release do Windows (#17, `CLAUDE.md`).
- A issue #32 fixa o comportamento. Não há decisão de produto aberta.

## Consequência

Quem procura uma versão à mão no Mac, nesse caso, lê "You have the latest version". O texto não muda.

## Verificação

| AC | Prova |
| --- | --- |
| 001, 002, 003 | teste em `hol.testes`: vermelho no caso 001 sem a correção, verde com ela |
| 004 | o teste roda no gate local e nos jobs `windows` e `macos` do CI |
| 001, 003 | uma leitura real da API, com `VERSAO` baixa e o sistema forçado |

Estado do release real em 2026-12-25: `v1.2.0`, um arquivo só, `HiLo-Helper-Setup.exe`. Ele serve de caso 001 real.
Comando: `gh api repos/nuccig/hilo-helper/releases/latest`.
