---
title: macOS (experimental) — site, README, bug form and release notes — technical plan
status: approved
spec: ./spec.md
created: 2026-12-25
---

# Plan — mostrar o app de Mac a quem vai baixar

## Approach

O site ganha um bloco de Mac com os componentes que já existem: `.sistemas`, `.passos`, `.botao` e `details`. Só o selo
é novo, e ele usa o par de cores do estado Skip (`#3a2600` sobre `#ffc23c`). Não há par de cores novo.
As frases dos 5 idiomas estão prontas em `tasks/001`. O README, as notas do release e a skill ficam na `tasks/002`.

## Components & changes

| Component | Change | Notes |
| --- | --- | --- |
| `site/index.html` | modify | linha no topo, linha do macOS em `.sistemas`, bloco `#mac`, versão 1.3.0 |
| `site/estilo.css` | modify | `.selo`, e o link da linha do topo na cor do fundo |
| `site/app.js` | modify | `links.mac` |
| `site/idiomas/*.json` | modify | sai `baixar.mac`; entram `mac.*` e `novidades.130.mac` |
| `.github/ISSUE_TEMPLATE/bug_*.yml` | modify | exemplo do campo `os` |
| `hol/__init__.py`, `CHANGELOG.md` | modify | 1.3.0 |
| `hol/testes.py` | modify | nome do zip, nomes citados do app, exemplo do formulário, marca |
| `README.md` | modify | download, passos, linha de Mac, regra da marca, parágrafo das notas |
| `.github/workflows/build.yml` | modify | parágrafo fixo nas notas do rascunho novo |
| `.claude/skills/fechar-rodada/SKILL.md` | modify | manter o parágrafo ao trocar as notas |

## Trade-offs

- **T1 — os textos de Mac citam nomes do app, e um teste confere.** "Tell me what broke" e "Open settings" vêm de
  `hol/idiomas`. Se alguém renomear o item no app, o teste acusa o site.
- **T2 — o parágrafo das notas mora no `build.yml`.** O job do rascunho não baixa o código, e o texto só serve ali. O
  README e a skill mandam manter o parágrafo, sem copiar o texto.
- **T3 — a marca é texto, e não um filtro no app.** A janela de novidades mostra a linha de Mac também no Windows.

Não há `docs/adr/` neste repo. As decisões ficam aqui e no corpo do PR.

## Tasks

| Task | ACs | Depende de |
| --- | --- | --- |
| 001 site, formulários e versão | 001, 002, 003, 004, 006, 007, 008, 012, 013 | — |
| 002 README, notas do release e skill | 005, 008, 009, 010, 011, 012 | — |

As duas rodam em paralelo, sem arquivo em comum. O README cita a âncora `#mac`, que nasce na 001. O teste do nome do
zip na 001 lê o README e o `build.yml`: ele só vale na árvore combinada.

## Verification approach

O gate, a comparação das chaves antigas com a base, o passo das notas com um `gh` falso e capturas do site nos 5
idiomas, em 1280 px e 375 px.
