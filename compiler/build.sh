#!/bin/bash
set -e

export JAVA_HOME=/home/user/douyu-toolchain/jdk-17.0.21.1+2
BT=/home/user/douyu-toolchain/android-14
AJ=/home/user/douyu-toolchain/android-35/android.jar
P=/home/user/Doubao/chats/38452140298552322/duiyu-compiler
OUT=$P/build

rm -rf $OUT
mkdir -p $OUT/gen $OUT/classes $OUT/dex

echo "== 1. 编译资源 =="
$BT/aapt2 compile --dir $P/res -o $OUT/res.zip

echo "== 2. 链接资源 + 生成 R.java =="
$BT/aapt2 link -I $AJ \
  --manifest $P/AndroidManifest.xml \
  -o $OUT/unsigned.apk \
  --java $OUT/gen \
  -A $P/assets \
  $OUT/res.zip --auto-add-overlay

echo "== 3. 编译 Java =="
SRC=$(find $P/src $OUT/gen -name '*.java')
$JAVA_HOME/bin/javac -encoding UTF-8 -source 8 -target 8 \
  -classpath "$AJ:$P/assets/rhino.jar:$P/libs/jgit/*" -d $OUT/classes $SRC 2>&1 | grep -v "bootstrap class path" || true

echo "== 3.5 生成运行时 dex =="
rm -rf $OUT/rt && mkdir -p $OUT/rt/src/com/duiyu/app $OUT/rt/src/com/feinanshu/duiyucompiler $OUT/rt/out $OUT/rt/dex
python3 - "$P" "$OUT" <<'PYEOF'
import sys
p, out = sys.argv[1], sys.argv[2]
t = open(p + '/assets/main.tmpl', encoding='utf-8').read()
t = t.replace('{{NATIVES}}', '').replace('{{DISPATCH}}', '').replace('{{JSDISPATCH}}', '').replace('{{WEBAPI}}', '').replace('{{GLOBALS}}', '')
open(out + '/rt/src/com/duiyu/app/Main.java', 'w', encoding='utf-8').write(t)
e = open(p + '/assets/engine.src', encoding='utf-8').read()
open(out + '/rt/src/com/feinanshu/duiyucompiler/Engine.java', 'w', encoding='utf-8').write(e)
PYEOF
$JAVA_HOME/bin/javac -encoding UTF-8 -source 8 -target 8 -nowarn \
  -classpath $AJ:$P/assets/rhino.jar:$P/assets/android.jar -d $OUT/rt/out \
  $(find $OUT/rt/src -name '*.java') 2>&1 | grep -v "bootstrap class path" || true
$BT/d8 --release --lib $AJ --min-api 24 --output $OUT/rt/dex \
  $(find $OUT/rt/out -name '*.class') $P/assets/rhino.jar
cp $OUT/rt/dex/classes.dex $P/assets/runtime.dex

echo "== 4. dex =="
$BT/d8 --release --lib $AJ --min-api 26 \
  --output $OUT/dex $(find $OUT/classes -name '*.class') $P/assets/rhino.jar $P/libs/jgit/*.jar

echo "== 5. 打包 =="
cp $OUT/unsigned.apk $OUT/app-unsigned.apk
cd $OUT && cp dex/classes*.dex . && zip -q -j app-unsigned.apk classes*.dex

echo "== 6. 对齐 =="
$BT/zipalign -f 4 $OUT/app-unsigned.apk $OUT/app-aligned.apk

echo "== 7. 签名 =="
if [ ! -f $P/keystore/duiyu-compiler.jks ]; then
  $JAVA_HOME/bin/keytool -genkeypair -keystore $P/keystore/duiyu-compiler.jks \
    -alias duiyu -keyalg RSA -keysize 2048 -validity 12000 \
    -storepass android -keypass android \
    -dname "CN=Duiyu Compiler, O=FeiNanShu, C=CN"
fi
$BT/apksigner sign --ks $P/keystore/duiyu-compiler.jks --ks-pass pass:android \
  --key-pass pass:android --out $OUT/duiyu-compiler-0.9.7.apk $OUT/app-aligned.apk

echo "== 完成 =="
ls -lh $OUT/duiyu-compiler-0.9.7.apk