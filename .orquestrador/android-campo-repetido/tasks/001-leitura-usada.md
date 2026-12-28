---
id: 001
title: A conta usa a leitura mais confiável do campo
status: done
depends_on: []
covers: [AC-001, AC-002, AC-004, AC-005, AC-006]
---

# Task 001 — a conta usa a leitura mais confiável do campo

## Escopo de escrita

- `android/app/src/main/kotlin/Ajudante.kt`
- `android/preparar.py`, só a função `analisar`
- `android/app/src/androidTest/kotlin/AjudanteTest.kt`, só `analisarComLeituraProntaComoNoPc`

## Skill de domínio

Nenhuma.

## Contexto

Leia `spec.md` e `plan.md` desta pasta, `por_campo` e `Ajudante.analisar` em `hol/app.py`, e `testar_leitura` em `hol/testes.py` (bloco "Campo lido duas vezes").

1. `porCampo(dicas: List<Dica>): Map<String, Dica>`, `internal`, no nível do arquivo `Ajudante.kt`. Pula `desconhecida`. Empate de confiança: a última da tela (`>=`; `maxBy` devolve a primeira e não serve). O campo fica na posição da primeira aparição, como no `dict` do Python (`LinkedHashMap`).
2. `analisar`: as dicas da conta e a ordem de descarte saem das leituras usadas. A contagem de desconhecidas não muda.
3. `preparar.py`: some ao grupo `analisar` os casos de campo repetido de `testar_leitura`: clube 21 (0.95) e clube 1 (0.51) com posição LW, nas duas ordens; a liga -1 (0.70) entre os dois, nas duas ordens; as alternativas de cada leitura, nas duas ordens; o empate em 0.95. Depois, uma conferência no estilo das que já existem: há caso em que a leitura usada não é a última da tela, e o resultado gravado usa a mais confiável.
4. `AjudanteTest`: `cobertos` ganha "campo repetido", para um golden velho falhar.

Comentários em português, curtos, só onde o porquê não é óbvio. Não mude caso existente.

## Verificação

```bash
.venv/Scripts/python -m android.preparar
export ANDROID_HOME="$LOCALAPPDATA/Android/Sdk"
cd android && ./gradlew assembleDebug assembleDebugAndroidTest --console=plain
```

O controller roda os testes no emulador: não ligue nem use o emulador.

## Aceite

Com o golden novo, `AjudanteTest` passa com o porte e falha com o `Ajudante.kt` de `3a5af4a`.
