---
id: 001
title: Package, sign and attach the macOS app
status: done
depends_on: []
covers: [AC-001, AC-002, AC-003, AC-004, AC-005, AC-006, AC-007, AC-008, AC-009, AC-010, AC-011, AC-012, AC-013]
created: 2026-12-25
---

# Task 001 — pacote, assinatura, rascunho e README

## File scope

- `empacotar/hilo.spec`
- `empacotar/assinar_mac.sh`
- `.github/workflows/build.yml` (jobs `macos` e `draft-release`; o job `windows` não muda)
- `README.md` (só a seção Development)

## Governing skill

none.

## Steps

1. `hilo.spec`: guarde o `COLLECT` numa variável. Em `sys.platform == "darwin"`, chame `BUNDLE` com
   `name="HiLo Helper.app"`, `icon` = o mesmo `hilo.ico` (o PyInstaller converte com o Pillow),
   `bundle_identifier="io.github.nuccig.hilo-helper"`, `version` = `hol.VERSAO` e `info_plist` com
   `LSMinimumSystemVersion: "15.0"` e `CFBundleVersion` = `VERSAO`. Não ponha texto de uso de gravação de tela (D2).
   Não use `codesign_identity` (T1); um comentário diz por quê. Nada muda no Windows.
2. `assinar_mac.sh <app>`, bash com `set -euo pipefail`, lê `MACOS_CERT_P12` e `MACOS_CERT_PASSWORD` do ambiente:
   - As duas vazias: `codesign --force --deep --sign -`, e `::warning::` dizendo que a permissão de gravação de tela
     se perde na próxima versão.
   - Só uma vazia: erro. É Secret mal configurado, não é fork.
   - As duas presentes: chaveiro temporário em `$RUNNER_TEMP` (ou `mktemp -d`) com senha aleatória, `security import`
     com `-T /usr/bin/codesign`, `set-key-partition-list`, e o chaveiro somado à lista de busca que já existe. Pegue o
     SHA-1 do certificado e assine com ele: `codesign --force --deep --timestamp=none --sign <sha1>`, sem
     `--options runtime`. `find-identity` sem `-v`: com `-v` um certificado próprio não aparece.
   - `trap` apaga o chaveiro e o `.p12` e devolve a lista de busca, também quando falha.
   - Nenhum caminho com Secrets cai para ad-hoc. Nunca imprima a senha nem o `.p12`.
   - No fim: `codesign --verify --deep --strict`, imprima `codesign -d -r- <app>` e confira. Com certificado, o
     requisito tem o identificador e `certificate ... = H"<sha1>"`. Outra coisa é erro.
3. Job `macos`:
   - `pip install -r empacotar/requirements.txt`. Cartas e self-test como hoje.
   - `pyinstaller --noconfirm --log-level WARN empacotar/hilo.spec`; assinar, com os dois Secrets em `env` só nesse passo.
   - `ditto -c -k --keepParent "dist/HiLo Helper.app" dist/HiLo-Helper-macOS.zip`. Um `zip` comum perde os links e
     quebra a assinatura.
   - Prova com o app extraído do zip numa pasta nova (`ditto -x -k`), nunca com o de `dist/`:
     - `codesign --verify --deep --strict`; versão, identificador, ícone e macOS mínimo lidos do `Info.plist`.
     - `open` no app; espere `pronto em` até 90 s em
       `$HOME/Library/Application Support/HiLo Helper/registros/ajudante.log`; 5 s depois o processo ainda existe e o
       log não tem `ERROR` nem `CRITICAL`. Feche o app.
     - Rode o executável de dentro do pacote direto do shell, porque assim ele herda a permissão de gravação do
       runner: `--listar-janelas` imprime ao menos uma janela (abra uma do Finder com `open .`, como hoje); depois
       `--titulo <nome dessa janela> --segundos 20`, e o log precisa ganhar uma linha `captura: modo`. Essa linha só
       sai quando o ScreenCaptureKit devolveu uma imagem.
     - `screencapture -x macos-screen.png` ao fim, também quando falha, e o artefato `macos-screen` como hoje.
   - Suba `HiLo-Helper-macOS` (`dist/HiLo-Helper-macOS.zip`, 7 dias, `if-no-files-found: error`) só com tudo verde.
   - Os passos "List windows" e "Open the app" de hoje saem: as provas acima cobrem o mesmo.
4. Job `draft-release`:
   - `needs: [windows, macos]` e `if: ${{ always() && needs.windows.result == 'success' }}`. Roda no PR também (T3).
     Ajuste os comentários do topo do arquivo e do job, que hoje dizem outra coisa.
   - `download-artifact@v8` com `pattern: HiLo-Helper-*` e `merge-multiple: true`: com `name`, um artefato ausente
     derruba o passo; com `pattern`, não.
   - Um passo confere o que existe. O `HiLo-Helper-Setup.exe` ausente é erro. O zip ausente gera `::warning::` e uma
     linha nas notas que nomeia o arquivo que falta. As notas são em inglês, como as de hoje.
   - Um passo só de tag grava: sem release, `gh release create` como hoje, com os arquivos que existem e a linha antes
     das notas geradas; com rascunho, `gh release upload --clobber`, sem tocar nas notas quando há zip (sem zip, o fix 1 apaga o antigo e põe o aviso no topo); com release publicado, erro.
5. `README.md` § Development:
   - Tabela: `empacotar/` inclui a assinatura do Mac. Em New version, diga que o rascunho traz também o zip de Mac e que
     as notas avisam quando ele falta.
   - Seção curta "macOS signing": por que o certificado próprio existe; os comandos para o Git Bash no Windows; os dois
     Secrets; o aviso de guardar uma cópia do `.p12` e da senha, porque o GitHub não devolve um Secret e um
     certificado novo faz todo usuário de Mac dar a permissão outra vez; sem Secrets o build sai ad-hoc.
   - Comandos já testados neste PC (OpenSSL 3.5.5):
     `MSYS_NO_PATHCONV=1 openssl req -x509 -newkey rsa:2048 -nodes -days 7300 -subj "/CN=HiLo Helper" -addext "basicConstraints=critical,CA:false" -addext "keyUsage=critical,digitalSignature" -addext "extendedKeyUsage=critical,codeSigning" -keyout key.pem -out cert.pem`
     e `openssl pkcs12 -export -inkey key.pem -in cert.pem -name "HiLo Helper" -keypbe PBE-SHA1-3DES -certpbe PBE-SHA1-3DES -macalg sha1 -out hilo-macos.p12`.
     Os algoritmos antigos são de propósito: o macOS não importa o `.p12` padrão do OpenSSL 3. Não ponha senha na linha
     de comando. `gh secret set` precisa de `-R nuccig/hilo-helper`.
   - Não escreva instruções para jogadores: são da #18.

## Acceptance check

- [ ] `.venv/Scripts/python -m hol.testes --completo` sai com 0.
- [ ] `.venv/Scripts/python -m pip install -r empacotar/requirements.txt` e o `pyinstaller` no Windows geram
      `dist/HiLo Helper/` como antes (`.venv`, `build/` e `dist/` são ignorados pelo git).
- [ ] O YAML abre com um parser, e `bash -n` passa em `assinar_mac.sh` e em cada `run` alterado.
- [ ] Neste PC, com um `gh` falso no `PATH`: o passo que grava cria com dois arquivos; cria com um arquivo e a linha de
      falta; anexa ao rascunho existente; recusa o publicado. Cole as chamadas no Report.
- [ ] `assinar_mac.sh` com só uma variável sai diferente de 0. Teste com `codesign` e `security` falsos no `PATH`.
- [ ] O runner de macOS é do controller: ele faz push e devolve o log se algo falhar.

## Context

Repo em português, linhas de até cerca de 130 colunas, comentários que dizem o porquê e nada mais. O texto do
workflow que aparece no GitHub é em inglês, e o README também. A receita do Windows no `build.yml` ("Install, launch and
uninstall") é o modelo da prova. Na #16 o runner listou a janela do Finder como ` - hilo-helper`.
`gh` puro devolve saída vazia nesta sessão: use `rtk proxy gh … -R nuccig/hilo-helper`, só para leitura.
Não crie certificado nem Secret: isso é do controller. Finais de linha: `assinar_mac.sh` precisa de LF no checkout
(veja `.gitattributes`; se ele não garantir, reporte, porque o arquivo está fora do escopo).
