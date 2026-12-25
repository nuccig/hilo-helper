---
id: 002
title: README, release notes and round skill
status: pending
depends_on: []
covers: [AC-005, AC-008, AC-009, AC-010, AC-011, AC-012]
ears_pattern: WHERE/WHEN/THEN
created: 2026-12-25
---

# Task 002 — README, notas do release e skill

## Goal

O README ensina a instalar no Mac, e todo rascunho com o arquivo de Mac traz o parágrafo de versão experimental.

## File scope (disjoint)

- `README.md`
- `.github/workflows/build.yml`
- `.claude/skills/fechar-rodada/SKILL.md`

## Governing skill

`harness-doctrine`, só para a edição da skill.

## Known cross-task coupling

A 001 cria a âncora `#mac` do site e o teste que procura `HiLo-Helper-macOS.zip` no README e no `build.yml`.

## Steps

1. `README.md`, em inglês. As linhas de Windows ficam iguais.
   - Depois da linha "Free, no ads..." e das instruções ilustradas: `### [Download for macOS](https://github.com/nuccig/hilo-helper/releases/latest/download/HiLo-Helper-macOS.zip)`
     com um selo `experimental` do shields.io, como o do café. Abaixo: Apple Silicon, macOS 15 ou mais novo, cerca de 110 MB.
     Diga que ninguém do projeto tem um Mac, que o app não foi testado num Mac real e que os relatos são o que o conserta.
   - Em `## Install`, depois do texto do Windows: `### On a Mac (experimental)`, com passos curtos. O conteúdo é o dos
     textos `mac.1` a `mac.3` e `mac.mais` em `tasks/001`, resumido. Link para `https://nuccig.github.io/hilo-helper/#mac`.
   - Em `## Connect your phone`: uma linha **Mac** (experimental) na tabela. iPhone: iPhone Mirroring, que vem no macOS,
     com iOS 18 ou mais novo, fora da União Europeia. Android: [scrcpy](https://github.com/Genymobile/scrcpy/blob/master/doc/macos.md).
   - Em `## Help and support`: no Mac o item de menu se chama "Tell me what broke".
   - Em `### New version`: a regra da marca (linha que vale para um sistema só começa com o nome dele, no `CHANGELOG.md` e
     nas `novidades`) e a regra das notas (o rascunho traz o parágrafo de macOS; mantenha-o ao reescrever as notas).
2. `.github/workflows/build.yml`, job `draft-release`:
   - Com o zip presente, um rascunho novo começa com o parágrafo abaixo. Sem o zip, começa com o aviso de hoje, e só ele.
   - A montagem do texto fica no passo "Check the release files", que roda também em PR, e o texto aparece no log.
   - Um rascunho que já existe não tem as notas mudadas. O apagar do zip antigo continua como está.
3. `.claude/skills/fechar-rodada/SKILL.md`, passo 3.3: ao trocar as notas, manter o parágrafo de macOS do rascunho.
   Aponte para `README.md` § New version. Não copie o texto. A skill diz em `Casas das regras` como as regras se dividem.

Parágrafo fixo, numa linha só:

> **macOS (experimental):** `HiLo-Helper-macOS.zip` needs a Mac with Apple Silicon and macOS 15 or later. Nobody on the project has a Mac, so this build was not tried on a real one. Reports are what gets it fixed: Menu → Tell me what broke. macOS blocks the app the first time: [how to open it](https://nuccig.github.io/hilo-helper/#mac).

## Acceptance check

- [ ] Rode os dois passos do `draft-release` em Bash com um `gh` falso no `PATH`, numa pasta temporária: com o zip, sem o
      zip, rascunho já existente com e sem o zip. Ponha no Report o argumento `--notes` de cada caso.
- [ ] `git diff README.md` não remove nem muda linha de instrução ou link de Windows.
- [ ] O YAML do workflow carrega sem erro.

## Context

- Comentários do `build.yml` em português, curtos, como os que existem.
- `${notas[@]+"${notas[@]}"}` protege o array vazio. Depois desta task ele nunca fica vazio: simplifique se couber.
- `[ "$MACOS" = success ] || rm -f HiLo-Helper-macOS.zip` vem antes da decisão e precisa continuar antes.
