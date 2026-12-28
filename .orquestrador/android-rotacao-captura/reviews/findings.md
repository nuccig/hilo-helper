# Findings — android-rotacao-captura

Review `high origin/fase/27-android...HEAD` em `9db44dc`.

| # | Severidade | Local | Finding | Decisão |
| --- | --- | --- | --- | --- |
| 1 | nit | `CapturaService.kt:146` | Um quadro desenhado entre a superfície nova e o `resize` tem o tamanho novo e a escala velha, e agora pode ser lido uma vez | PR. O quadro seguinte ao `resize` o substitui; nenhum AC quebra. A frase do plano foi corrigida |
| 2 | nit | `spec.md:21` | `verify-001.log` ainda não estava na branch | O log entra no verify |
