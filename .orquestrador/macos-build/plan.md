---
title: macOS (experimental) — build, sign and attach — technical plan
status: approved
spec: ./spec.md
created: 2026-12-25
---

# Plan — empacotar, assinar e anexar o app de Mac

## Approach

O job `macos` que já existe passa a gerar o pacote com o mesmo `hilo.spec`, assinar, zipar e provar o app tirado do
zip. As provas do app empacotado substituem os passos "List windows" e "Open the app", que abriam o app pelo código.
O job `draft-release` espera os dois jobs, exige só o do Windows e junta os arquivos que existem.

## Components & changes

| Component | Change | Notes |
| --- | --- | --- |
| `empacotar/hilo.spec` | modify | no macOS, um `BUNDLE` depois do `COLLECT`: ícone, identificador, versão, macOS mínimo 15.0 |
| `empacotar/assinar_mac.sh` | create | chaveiro temporário, importa o certificado, assina, confere a identidade; sem Secrets, ad-hoc |
| `.github/workflows/build.yml` | modify | jobs `macos` e `draft-release` |
| `README.md` | modify | Development: certificado, Secrets, `empacotar/` |

## Contratos

- Secrets: `MACOS_CERT_P12` (o `.p12` em base64) e `MACOS_CERT_PASSWORD`.
- Identificador: `io.github.nuccig.hilo-helper`.
- Artefatos: `HiLo-Helper-Setup` e `HiLo-Helper-macOS`. O `draft-release` baixa pelo padrão `HiLo-Helper-*`.
- Assinado: `codesign -d -r-` diz `identifier "io.github.nuccig.hilo-helper" and certificate (leaf|root) = H"<sha1>"`.
  Ad-hoc: diz `cdhash`.

## Trade-offs

- **T1 — assinar depois do build, e não pelo PyInstaller.** Com `codesign_identity`, o PyInstaller liga o *hardened
  runtime*, e a documentação dele diz que isso não funciona com certificado próprio: as bibliotecas não carregam.
- **T2 — um job que espera os dois, e não um job extra que anexa depois.** O job extra tiraria a espera pelo Mac, mas
  teria que reescrever notas que o dono pode já ter editado. O Mac hoje termina antes do Windows.
- **T3 — a montagem do rascunho roda também no PR.** Só a gravação no release fica presa à tag. Assim um PR prova
  a junção dos arquivos e o aviso, por alguns segundos a mais em cada PR.
- **T4 — `always()` no `draft-release`, com o Windows verde como única exigência.** Um job que estoura o tempo pode
  sair como "cancelled", e `!cancelled()` depende de como o GitHub classifica isso. Efeito: cancelar a run depois do
  Windows verde ainda cria o rascunho. Rascunho não é público.

Não há `docs/adr/` neste repo. As decisões ficam aqui e no corpo do PR.

## Tasks

| Task | ACs | Depende de |
| --- | --- | --- |
| 001 pacote, assinatura, rascunho e README | 001 a 013 | — |

Uma task só: os quatro arquivos dividem os mesmos nomes, e só o runner prova o conjunto.

## Risks

- Ninguém confirmou que o `codesign` aceita um certificado próprio sem confiança do sistema. O primeiro build com os
  Secrets mostra. Saída: `security add-trusted-cert` só no runner.
- O PyInstaller pode esquecer uma biblioteca do PyObjC. A captura feita pelo app empacotado mostra.

## Verification approach

Três builds do mesmo código, nesta ordem, e nenhum pede commit descartável:

1. Sem Secrets: ad-hoc, verde, com aviso (AC-005).
2. Certificado certo e senha errada: `macos` vermelho sem zip (AC-006) e `draft-release` com o aviso de falta (AC-008).
3. Senha certa: assinado, verde, com a montagem dos dois arquivos (AC-001 a 004, 007, 011).

O build seguinte, de outro commit, repete a identidade do 3 (AC-004). A gravação no release é testada neste PC com
um `gh` falso: criar, anexar a um rascunho existente, recusar um publicado (AC-007, 010).
