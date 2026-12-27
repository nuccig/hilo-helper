---
id: 003
title: Procurar, baixar, conferir e instalar a versão nova
status: pending
depends_on: [001, 002]
covers: [AC-009, AC-010, AC-011, AC-012, AC-013, AC-014, AC-015, AC-016, AC-017, AC-023]
created: 2026-12-27
---

# 003 — Procurar, baixar, conferir e instalar a versão nova

## File scope (disjoint)

`android/app/src/main/kotlin/{Rede,Programa,Cartas,MainActivity}.kt`, `android/app/src/main/AndroidManifest.xml`, `android/app/src/main/res/xml/arquivos.xml`, `android/app/src/androidTest/kotlin/{ProgramaTest,CartasTest,TelasTest}.kt`. Se `Linha` (`Tela.kt`) precisar de uma cor, `Tela.kt` também.

## Governing skill

none. API do Android ou do Compose que você não usou aqui: confira na documentação.

## Steps

1. **`Rede.kt`:** tire `abrir` e `copiar` de `Cartas.kt`, como o plan diz. O comportamento das cartas não muda.
2. **`Programa.kt`:** porte de `numeros`, `programa_novo` (`hol/rede.py`) e do fluxo de `procurar_programa` e `atualizar_programa` (`hol/painel.py`). Release sem `HiLo-Helper.apk` não é versão nova. Sem `digest` sha256 de 64 hexadecimais não se baixa: é falha. Servidor trocável nos testes, como em `Cartas.atualizar`. A escrita em disco nunca deixa um arquivo com o nome final sem ter sido conferido. Uma busca e um download por vez.
3. **Instalador** como no plan. O `FileProvider` só expõe a pasta das versões, não é exportado, e a autoridade usa `${applicationId}`. Nenhum app que abra o arquivo: falha, não queda. O sistema pode matar o processo quando a permissão muda (relatos no Android 11): ao voltar, a busca calada refaz a oferta e o arquivo já baixado serve.
4. **Menu:** a linha depois de "Update cards", com os estados do plan. `nova` em roxo (`Cores.roxo`), e a porcentagem no lugar da seta durante o download. Tocar em `nova` ou `falhou` baixa e instala; nos outros estados, procura. Toque durante o trabalho não faz nada. Trocar de tela e voltar não perde o estado. A busca calada roda onde a das cartas roda.
5. **Limpeza** ao chegar ao menu.

## Acceptance check

- [ ] `ProgramaTest`: versão maior, igual, menor e com dois dígitos (1.10.0); release sem APK; sem digest; JSON estragado; sha256 errado, download cortado e disco sem espaço não deixam arquivo nem abrem o instalador; arquivo pronto não baixa de novo, e estragado baixa; a limpeza apaga o velho e guarda o novo; a busca calada só mostra versão nova; toque repetido faz um download só.
- [ ] Mutação: sem a conferência do sha256, um teste falha.
- [ ] `TelasTest`: a linha nova na ordem do protótipo, com cada estado, nos 5 idiomas, a 412 e 360 dp, sem corte e com 48 dp.
- [ ] `CartasTest`, `NovidadesTest` e `GuiaTest` verdes.
- [ ] No `hilo`, com o app de debug: tocar em "Check for app updates" contra o GitHub de verdade responde "You have the latest version" (a 1.3.0 publicada é mais velha); sem rede, a frase de erro; religue a rede. Capturas do menu em en e ru em `%TEMP%\hilo24\menu`.
- [ ] Gate com exit 0.

O controller faz a atualização de ponta a ponta no verify.

## Acertos vindos da 001 e da 002

- `NovidadesTest`: a 1.4.0 agora tem quatro frases por idioma (`novidades.140.dicas` vem primeiro, com "Windows and macOS"). Acerte o teste ao arquivo. A linha fica na tela do Android também: o app não filtra por sistema, como no PC.
- O APK release mediu 75 MB. Troque "80 MB" por "75 MB" em `apk.requisitos` (`site/idiomas/*.json`) e no `README.md`. Só esse número. Esses arquivos e `NovidadesTest.kt` entram no seu escopo.
