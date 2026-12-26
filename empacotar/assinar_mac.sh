#!/usr/bin/env bash
# bash empacotar/assinar_mac.sh <app>
# Com o certificado próprio dos Secrets a identidade é a mesma em todo build, e a permissão de gravação de tela continua
# valendo na versão seguinte. Sem os Secrets (fork), ad-hoc. Com eles, qualquer falha é erro: nunca cai para ad-hoc.
set -euo pipefail

app=$1
p12=${MACOS_CERT_P12:-}
senha=${MACOS_CERT_PASSWORD:-}
sha1=""

if [ -z "$p12" ] && [ -z "$senha" ]; then
  echo "::warning::No signing certificate: ad-hoc signature. The screen recording permission will be lost on the next version."
  codesign --force --deep --sign - "$app"
else
  if [ -z "$p12" ] || [ -z "$senha" ]; then
    echo "::error::Set both MACOS_CERT_P12 and MACOS_CERT_PASSWORD, or neither"
    exit 1
  fi
  dir=$(mktemp -d "${RUNNER_TEMP:-${TMPDIR:-/tmp}}/assinar.XXXXXX")
  chaveiro="$dir/assinar.keychain-db"
  antes=()
  restaurar=""
  limpar() {
    # ${antes[@]+...}: o bash 3.2 do macOS trata lista vazia como variável não definida
    [ -z "$restaurar" ] || security list-keychains -d user -s ${antes[@]+"${antes[@]}"} || true
    [ ! -e "$chaveiro" ] || security delete-keychain "$chaveiro" || true
    rm -rf "$dir"
  }
  trap limpar EXIT

  lista=$(security list-keychains -d user)
  while IFS= read -r linha; do          # cada linha vem indentada e entre aspas
    linha=${linha#*\"}
    [ -z "$linha" ] || antes+=("${linha%\"*}")
  done <<< "$lista"
  restaurar=1

  printf '%s' "$p12" | base64 --decode > "$dir/certificado.p12"
  chave=$(openssl rand -hex 24)
  security create-keychain -p "$chave" "$chaveiro"
  security unlock-keychain -p "$chave" "$chaveiro"
  security import "$dir/certificado.p12" -k "$chaveiro" -f pkcs12 -P "$senha" -T /usr/bin/codesign
  security set-key-partition-list -S apple-tool:,apple:,codesign: -s -k "$chave" "$chaveiro" > /dev/null
  security list-keychains -d user -s "$chaveiro" ${antes[@]+"${antes[@]}"}

  # sem -v: um certificado próprio não é "válido" para o sistema, mas assina
  identidades=$(security find-identity -p codesigning "$chaveiro")
  sha1=$(grep -oE '[0-9A-Fa-f]{40}' <<< "$identidades" | head -n 1 || true)
  [ -n "$sha1" ] || { echo "::error::No code signing identity in the certificate"; exit 1; }
  # sem --options runtime: com o hardened runtime e certificado próprio as bibliotecas não carregam
  codesign --force --deep --timestamp=none --sign "$sha1" "$app"
fi

codesign --verify --deep --strict "$app"
requisito=$(codesign -d -r- "$app" 2>&1)
echo "$requisito"
if [ -n "$sha1" ]; then
  esperado="identifier \"io\.github\.nuccig\.hilo-helper\" and certificate (leaf|root) = H\"$sha1\""
  grep -qiE "$esperado" <<< "$requisito" || { echo "::error::The signature does not carry the certificate identity"; exit 1; }
fi
