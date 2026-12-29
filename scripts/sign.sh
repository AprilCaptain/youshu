#!/bin/bash
set -eu
umask 077
dir="$HOME/.youshu"
ks="$dir/release.p12"
export PATH="${ANDROID_HOME:?}/build-tools/34.0.0:$PATH"
if [ "${1:-}" = init ]; then
  mkdir -p "$dir"
  test ! -e "$ks"
  python3 -c 'import secrets; print("add-generic-password -a youshu -s cn.youshu.local.release -w",secrets.token_hex(32))' | security -i >/dev/null 2>/dev/null
  export YS_SECRET="$(security find-generic-password -a youshu -s cn.youshu.local.release -w)"
  test -n "$YS_SECRET"
  keytool -genkeypair -alias youshu -keyalg RSA -keysize 3072 -validity 15000 -storetype PKCS12 -keystore "$ks" -storepass:env YS_SECRET -dname "CN=YouShu"
  exit
fi
apk=release/YouShu-0.1.0-build3.apk
export YS_SECRET="$(security find-generic-password -a youshu -s cn.youshu.local.release -w)"
test -n "$YS_SECRET"
mkdir -p release
apksigner sign --ks "$ks" --ks-pass env:YS_SECRET --out "$apk" app/build/outputs/apk/release/app-release-unsigned.apk
unset YS_SECRET
apksigner verify --verbose --print-certs "$apk" > release/signature.txt
aapt dump badging "$apk" > release/apk.txt
aapt dump xmltree "$apk" AndroidManifest.xml > release/manifest.txt
if grep -E 'INTERNET|application-debuggable' release/apk.txt; then exit 1; fi
shasum -a 256 "$apk" > "$apk.sha256"
cp app/build/intermediates/merged_manifests/release/processReleaseManifest/AndroidManifest.xml release/merged.xml
if grep -q INTERNET release/merged.xml; then exit 1; fi
grep -q 'android:allowBackup="false"' release/merged.xml
grep -q 'certificate SHA-256 digest: 2446e33b9a34d45c38612f658339a3a3539ed18f70c6109fe458805dbe391d2b' release/signature.txt
aapt dump permissions "$apk" > release/permissions.txt
zipalign -c 4 "$apk"
# Validate the upgrade path from the previous distributed build.
grep -q "package: name='cn.youshu.local' versionCode='3' versionName='0.1.0'" release/apk.txt
if [ -f release/YouShu-0.1.0.apk ]; then
  apksigner verify --print-certs release/YouShu-0.1.0.apk > release/previous-signature.txt
  diff <(grep 'certificate SHA-256 digest' release/previous-signature.txt) <(grep 'certificate SHA-256 digest' release/signature.txt)
fi
