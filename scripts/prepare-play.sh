#!/usr/bin/env bash
set -euo pipefail
umask 077
cd "$(dirname "$0")/.."
if [[ -x /usr/lib/jvm/java-17-openjdk-amd64/bin/java ]]; then
    export PATH="/usr/lib/jvm/java-17-openjdk-amd64/bin:$PATH"
fi

if (( $# > 1 )) || [[ ${1:-"--sign-only"} != --sign-only ]]; then
    echo "Использование: $0 [--sign-only]" >&2
    exit 1
fi
store=${HEALTHYBODY_STORE:?Укажите абсолютный путь к JKS в HEALTHYBODY_STORE}
dir=app/build/outputs/bundle/release
bundle="$dir/app-release.aab"
signed="$dir/healthybody-signed.aab"
expected=ba2160e280a0a274b753d00ccad2e8a31365a176e61082dc2b5af24878c5f1b4
[[ -f "$store" && -s "$bundle" ]] || {
    echo 'Проверьте путь к JKS и наличие release AAB.' >&2
    exit 1
}
cert=$(keytool -exportcert -alias healthybody -keystore "$store" </dev/null 2>/dev/null | sha256sum | cut -d' ' -f1)
[[ "$cert" == "$expected" ]] || { echo 'Не совпал сертификат healthybody.' >&2; exit 1; }
unzip -p "$bundle" BUNDLE-METADATA/com.android.tools.build.obfuscation/proguard.map | cmp - app/build/outputs/mapping/release/mapping.txt
tmp=$(mktemp -d "$dir/sign.XXXXXXXX")
trap 'rm -f "$tmp/signed.aab"; rmdir "$tmp"' EXIT
echo 'Подпись Android App Bundle'
jarsigner -keystore "$store" -signedjar "$tmp/signed.aab" "$bundle" healthybody
jarsigner -verify "$tmp/signed.aab"
fingerprint=$(keytool -printcert -jarfile "$tmp/signed.aab" -rfc | openssl x509 -outform DER | sha256sum | cut -d' ' -f1)
[[ "$fingerprint" == "$expected" ]] || { echo 'Подпись AAB не совпала с исходным сертификатом.' >&2; exit 1; }
mv "$tmp/signed.aab" "$signed"
echo "Готово: $signed"
