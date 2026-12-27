---
id: 002
title: A run, o histórico e as contas em Kotlin
covers: [AC-001, AC-002, AC-005, AC-017, AC-018]
depends_on: []
skills: []
scope:
  - android/app/src/main/kotlin/Runs.kt
  - android/app/src/androidTest/kotlin/RunsTest.kt
---

# 002 — Runs

## O que fazer

1. `Runs.kt`: porte fiel de `Fim` e `Runs` (`hol/app.py:58-314`), com os nomes do Python. `Fim` guarda `carta` e `resposta`, como lá. Fora: `explicar_fim` e os campos que só ele preenche (`nome`, `stat`, `valor`, `chance`, `app_certo`).
   Colunas do arquivo: as do PC sem `estimado`. Arquivo com outro cabeçalho é reescrito inteiro, sem perder as linhas antigas.
   Erro ao gravar vira log, e `ver` devolve o resumo mesmo assim. O relógio é parâmetro, para o teste: tempo monotônico.
   `Runs.versao`: contador em estado do Compose, soma um a cada gravação. `ver` roda na thread de leitura; `historico` é chamado também pela tela: proteja o arquivo.
2. `resumir` (`hol/estatisticas.py:14`), sem as estimadas.
3. De `hol/painel.py`: `titulo_fim`, `duracao`, `milhar`. `decimal` de `hol/estatisticas.py`. `fraseFim` devolve **uma** frase: recorde novo → `fim.melhor`; falta > 0 → `fim.falta`; `sufoco` → `fim.sufoco`; senão vazia (D4 da spec).
4. A data de `estat.data` está em formato strftime (`%m/%d %H:%M`). Converta só os códigos que os 5 arquivos usam, e falhe no teste se aparecer outro.

## Acceptance check

- [ ] `RunsTest` porta todos os casos de run de `testar_placar` (`hol/testes.py:336`), com os mesmos números: total, recorde, recorde novo, igualar não é novo, sair da tela antes do recorde, resposta da última pergunta, certezas 1 · pulos 1 · riscos 1 · sufoco 0,3, arquivo antigo com linha estragada, `resumir`.
  As leituras vêm prontas (`Leitura(...)`): `LeitorTest` já prova o placar.
- [ ] Histórico numa pasta que não aceita escrita: `ver` devolve o `Fim`.
- [ ] `milhar`, `decimal`, `duracao` e a data nos 5 idiomas, contra os valores que o Python dá. Gere-os com o Python e cole no teste.
- [ ] Um teste negativo seu (quebre uma regra, veja falhar, desfaça) está descrito no Report.

## Context

- `Conselho` e `Leitura` já existem em `Ajudante.kt` e `Leitor.kt`, com `sequencia`, `pontos`, `recorde`, `resultado`, `pulos`. `semAcento` está em `Motor.kt`.
- `resposta is not self.resposta` compara identidade: em Kotlin é `!==`. `Conselho` é `data class`.
- A task 001 mexe nos JSON ao mesmo tempo. Nada seu depende das frases novas. Não edite JSON.
- O que é público aqui é usado pelas tasks 003 (tela) e 004 (serviço e painel): liste as assinaturas no Report.
