#!/usr/bin/env bash
set -euo pipefail
umask 077
cd "$(dirname "$0")/.."
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-"$HOME/Android/Sdk"}}
tools="$sdk/build-tools/35.0.0"
if [[ ! -x "$tools/apksigner" ]]; then
    tools="$sdk/build-tools/34.0.0"
fi
store=${1:-${HEALTHYBODY_STORE:?Укажите абсолютный путь к JKS в HEALTHYBODY_STORE или первым аргументом}}
dir=app/build/outputs/apk/release
unsigned="$dir/app-release-unsigned.apk"
signed="$dir/healthybody-signed.apk"
expected=ba2160e280a0a274b753d00ccad2e8a31365a176e61082dc2b5af24878c5f1b4
[[ -f "$store" && -f "$unsigned" && -x "$tools/apksigner" ]] || {
    echo 'Проверьте путь к JKS, наличие release APK и Android Build Tools 35.0.0 или 34.0.0.' >&2
    exit 1
}
if [[ -n ${2:-} ]]; then
    original=$("$tools/apksigner" verify --print-certs "$2")
    grep -Fqi "certificate SHA-256 digest: $expected" <<<"$original" || {
        echo 'Сертификат исходного APK не совпадает с найденным ключом.' >&2
        exit 1
    }
fi
temp=$(mktemp -d "$dir/sign.XXXXXXXX")
trap 'rm -f "$temp/output.apk" "$temp/output.apk.idsig"; rmdir "$temp"' EXIT
"$tools/zipalign" -c 4 "$unsigned"
"$tools/apksigner" sign --ks "$store" --ks-key-alias healthybody --v4-signing-enabled false \
    --out "$temp/output.apk" "$unsigned"
details=$("$tools/apksigner" verify --verbose --print-certs "$temp/output.apk")
echo "$details"
grep -Fqi "certificate SHA-256 digest: $expected" <<<"$details" || {
    echo 'Использован другой сертификат.' >&2
    exit 1
}
mv "$temp/output.apk" "$signed"
echo "$signed"
