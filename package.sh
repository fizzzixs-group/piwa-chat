set -eu
B=/tmp/android-14
D=/tmp/piwapack06
mkdir -p "$D"
"$B/aapt2" compile --dir res -o "$D/res.zip"
"$B/aapt2" link "$D/res.zip" -I /tmp/android-34/android.jar --manifest AndroidManifest.xml -o "$D/base.apk"
python - <<'PY'
from zipfile import ZipFile,ZIP_DEFLATED
with ZipFile('/tmp/piwapack06/base.apk','a') as z:
 z.write('/tmp/pclasses06/classes.dex','classes.dex',compress_type=ZIP_DEFLATED)
 z.write('libpiwa.so','lib/arm64-v8a/libpiwa.so',compress_type=ZIP_DEFLATED)
 for k in ('prompt.txt','llama-LICENSE','NOTICE','corpus-license.txt'):z.write(k,'assets/'+k)
 z.write('q/LICENSE','assets/Qwen-LICENSE')
PY
"$B/zipalign" -f 4 "$D/base.apk" "$D/align.apk"
python -c "from pathlib import Path; Path('/tmp/piwapack06/base.apk').unlink()"
"$B/apksigner" sign --ks "${KEYSTORE:?Set KEYSTORE}" --ks-pass env:KS_PASSWORD --v4-signing-enabled false --out PiwaChat-0.6.apk "$D/align.apk"
"$B/apksigner" verify --verbose PiwaChat-0.6.apk
"$B/zipalign" -c 4 PiwaChat-0.6.apk
