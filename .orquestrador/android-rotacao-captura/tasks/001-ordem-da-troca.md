---
id: 001
title: Ordem da troca do leitor em redimensionar
covers: [AC-001, AC-002, AC-003, AC-004, AC-005]
status: done
---

# Task 001

Leia `spec.md` (Causa medida) e `plan.md` (Ordem nova da troca) desta pasta.

**Escopo de escrita:** só `android/app/src/main/kotlin/CapturaService.kt`, função `redimensionar`.

1. Aplique a ordem do plano. Toda leitura e escrita de `leitor` e `ultima` fica sob `trava`. As chamadas ao `VirtualDisplay` ficam fora dela.
2. O leitor velho fecha também quando a troca lança exceção. O novo já está em `leitor`: `encerrar` o fecha.
3. Um comentário curto, em português, com o porquê da ordem: a escala sai da superfície no `resize`, e quadro que chega antes de `leitor` trocar se perde. Nada mais.
4. Não mude testes, nem outra função, nem outro arquivo.

**Verificação** (o emulador está em uso pelo controller: não instale nem rode nada nele):

```bash
export ANDROID_HOME="$LOCALAPPDATA/Android/Sdk"
cd android && ./gradlew assembleDebug --build-cache --console=plain
```
