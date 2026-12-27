#!/usr/bin/env bash
# bash empacotar/assinar_apk.sh <sem-assinatura.apk> <saída.apk>
# Com a chave dos Secrets a assinatura é a mesma em todo release, e o Android instala a versão nova por cima. Sem os
# Secrets (fork), uma chave de debug feita na hora. Com eles, qualquer falha é erro: nunca cai para debug.
set -euo pipefail

entrada=$1
saida=$2
p12=${ANDROID_CERT_P12:-}
export ANDROID_CERT_PASSWORD=${ANDROID_CERT_PASSWORD:-}          # apksigner e keytool leem do ambiente

if { [ -z "$p12" ] && [ -n "$ANDROID_CERT_PASSWORD" ]; } || { [ -n "$p12" ] && [ -z "$ANDROID_CERT_PASSWORD" ]; }; then
  echo "::error::Set both ANDROID_CERT_P12 and ANDROID_CERT_PASSWORD, or neither"
  exit 1
fi

sdk=${ANDROID_HOME:?ANDROID_HOME is not set}
sdk=${sdk//\\//}          # no Windows vem com barra invertida
ferramentas=$(printf '%s\n' "$sdk"/build-tools/*/ | sort -V | tail -n 1)
apksigner=${ferramentas}apksigner
[ -f "$apksigner" ] || apksigner+=.bat
[ -f "$apksigner" ] || { echo "::error::No apksigner in $sdk/build-tools"; exit 1; }
keytool=${JAVA_HOME:+${JAVA_HOME//\\//}/bin/}keytool

dir=$(mktemp -d "${RUNNER_TEMP:-${TMPDIR:-/tmp}}/assinar.XXXXXX")
trap 'rm -rf "$dir"' EXIT
chave=$dir/chave.p12

if [ -z "$p12" ]; then
  echo "::warning::No signing key: debug signature. This APK does not go into a release."
  assinado=false
  ANDROID_CERT_PASSWORD=android
  "$keytool" -genkeypair -keystore "$chave" -storetype PKCS12 -storepass:env ANDROID_CERT_PASSWORD -alias debug \
    -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
else
  assinado=true
  printf '%s' "$p12" | tr -d '[:space:]' | base64 --decode > "$chave" ||
    { echo "::error::ANDROID_CERT_P12 is not valid base64"; exit 1; }
  "$keytool" -list -keystore "$chave" -storetype PKCS12 -storepass:env ANDROID_CERT_PASSWORD > /dev/null ||
    { echo "::error::ANDROID_CERT_PASSWORD does not open the key, or ANDROID_CERT_P12 is not a PKCS12 file"; exit 1; }
fi

mkdir -p "$(dirname "$saida")"
# sem v4: ele só serve à instalação incremental pelo adb e deixa um .idsig ao lado
"$apksigner" sign --ks "$chave" --ks-pass env:ANDROID_CERT_PASSWORD --v4-signing-enabled false --out "$saida" "$entrada"
"$apksigner" verify --print-certs "$saida"          # mostra o SHA-256 do certificado
echo "assinado=$assinado" >> "${GITHUB_OUTPUT:-/dev/stdout}"
