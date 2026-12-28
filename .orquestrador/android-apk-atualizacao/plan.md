---
title: Android signed APK, in-app update and download - technical plan
status: approved
spec: spec.md
created: 2026-12-27
---

# Plan — APK assinado, atualização dentro do app e download

## Abordagem

O Gradle gera o APK release sem assinatura. Um script próprio assina, no molde de `empacotar/assinar_mac.sh`, e é o único lugar que vê a chave.
Um job `android` no `build.yml` faz isso, e `draft-release` trata o APK como já trata o zip do macOS.
No app, `Programa.kt` é o porte de `programa_novo` e `instalar_programa`, no molde de `Cartas.buscar`.

## Componentes

| Arquivo | O que é | Task |
| --- | --- | --- |
| `hol/idiomas/*.json`, `site/**`, `README.md`, `CHANGELOG.md`, `hol/__init__.py`, `hol/testes.py`, `.github/ISSUE_TEMPLATE/bug_*.yml` | textos, site, versão 1.4.0, documentos e o gate | 001 |
| `android/app/build.gradle.kts`, `empacotar/assinar_apk.sh`, `.github/workflows/{build,android}.yml` | `versionCode`, só ARM no release, assinatura, job, rascunho, gatilhos | 002 |
| `android/app/src/main/kotlin/{Rede,Programa,Cartas,MainActivity}.kt`, `AndroidManifest.xml`, `res/xml/arquivos.xml`, testes | busca, download, conferência, instalador, linha do menu | 003 |

## Contratos entre as tasks

- **Arquivo:** `HiLo-Helper.apk`. **Artefato do CI:** `HiLo-Helper-Android`. **Secrets:** `ANDROID_CERT_P12` (base64 de um PKCS12) e `ANDROID_CERT_PASSWORD` (uma senha só, da chave e do arquivo).
- **Âncora do site:** `#android`. As chaves do site para o app são `apk.*` e `baixar.android`; `android.*` já é o scrcpy.
- **Frases novas do app** (`hol/idiomas`): `android.procurando_versao` ("Checking for updates…"), `android.baixando_versao` ("Downloading version {versao}…"), `android.atualizacao_falhou` ("Update failed. Tap to try again."). As outras já existem: `menu.procurar`, `menu.atualizar`, `recado.em_dia`, `recado.sem_internet`.
- **`versionCode`:** maior × 10000 + menor × 100 + correção. 1.4.0 = 10400.

## Assinatura e CI

- `bash empacotar/assinar_apk.sh <sem-assinatura.apk> <saída.apk>`. Usa `apksigner` do SDK; a senha vai por `env:`, nunca na linha de comando. Sem os dois Secrets, cria uma chave de debug na hora e avisa. Com um só, erro. No fim, `apksigner verify --print-certs`.
- O script diz `assinado=true` ou `assinado=false` no `GITHUB_OUTPUT`, que vira output do job.
- `draft-release` ganha `android` em `needs`. A condição continua a exigir só o `windows`. O APK só entra no release com job verde e `assinado=true`. No PR ele entra no ensaio mesmo com a chave de debug, para provar a junção.
- Tag sem APK assinado: `::warning::`, uma linha nas notas, e o APK antigo do rascunho é apagado, como o zip do macOS.
- O job `android` do `build.yml` compila e confere; os testes do emulador continuam só no `android.yml` (D2).

## App

- **`Rede.kt`:** `abrir` sai de `Cartas.kt` e passa a escrever num `OutputStream`, com limite e progresso. `Cartas` continua em memória; o APK vai para arquivo.
- **`Programa.novo(json, instalada)`** é pura: `numeros` maior e um asset `HiLo-Helper.apk`. Devolve versão, URL e sha256.
- **Download:** `cacheDir/versoes/HiLo-Helper-<versão>.apk`, com a versão refeita de `numeros` (nunca o texto da tag). O arquivo só ganha o nome final depois do sha256. Arquivo pronto é conferido de novo antes de cada uso: é isso que evita baixar outra vez (AC-015).
- **Limpeza:** ao chegar ao menu, some todo APK de versão igual ou menor que a instalada, e todo download parcial.
- **Instalador:** `ACTION_VIEW` com `content://` de um `FileProvider` (do `androidx.core`, que já vem com o `activity`) e `REQUEST_INSTALL_PACKAGES`. O próprio instalador pede a permissão de "instalar apps desconhecidos".
- **Linha do menu:** estados `procurando`, `em_dia`, `sem_internet`, `nova`, `baixando` com porcentagem, `falhou`. A busca calada só mostra `nova`. Uma hora entre buscas caladas, como as cartas.

## Decisões técnicas

- **`ACTION_VIEW`, não `PackageInstaller.Session`:** o fluxo inteiro (permissão, confirmação, "Abrir") fica no processo do sistema. Há relatos de que o Android 11 encerra o app quando a permissão muda; uma sessão nossa morreria junto. Custo: o app não recebe o resultado, e não precisa, porque a linha continua oferecendo a versão.
- **Assinar fora do Gradle:** a chave não passa pelo build nem pelas dependências dele.
- **Sem dependência nova. Sem ADR:** o repositório não tem `docs/adr`.

## Riscos

- `abiFilters` de `defaultConfig` e de `buildTypes` se somam: a lista de ARM e Intel precisa ir para o `debug`.
- Bibliotecas comprimidas são extraídas na instalação. O controller abre a demonstração no APK release, no `hilo`, que roda ARM por tradução.
- `VERSAO`, `CHANGELOG.md` e o `<h3>` do site mudam juntos, na mesma task, senão o gate fica vermelho.
- O gate cobra que o nome do APK esteja no `build.yml`: a 001 só fecha com a 002.

## Tasks e cobertura

Ordem: 001 e 002 em paralelo, com escopos disjuntos (a 001 não usa Gradle). Depois 003, que usa as frases da 001 e o Gradle da 002.
Sem esqueleto: cada integração nova está numa task só.

| Task | ACs |
| --- | --- |
| 001-textos-e-site | 018, 019, 020, 021, 022, 023 |
| 002-apk-no-ci | 001, 002, 003, 004, 005, 006, 007, 008 |
| 003-atualizar-no-app | 009, 010, 011, 012, 013, 014, 015, 016, 017, 023 |
| controller | 013, 015, 016 (roteiro), 024 |

## Verificação

1. Gate do repositório.
2. Suíte instrumentada no `hilo`.
3. APK release com a chave descartável no `hilo`: abre, demonstração lê e responde.
4. Atualização de ponta a ponta: duas versões release com a mesma chave e um servidor HTTPS local (URL e certificado trocados só no build de teste, nunca commitados). Casos: aceitar, cancelar, negar a permissão, sha256 errado, download cortado. Dados comparados antes e depois.
5. O app de verdade contra a API do GitHub: o release 1.3.0 não tem APK, então responde "latest version".
6. `draft-release` com `gh` de mentira, por caso.
7. Capturas do site e do menu.
8. CI do PR.
