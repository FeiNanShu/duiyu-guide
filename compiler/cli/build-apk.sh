#!/bin/bash
# 堆域编译 · 命令行版
# 用法：cli/build-apk.sh <项目文件夹> [包名后缀] [输出文件名]
# 例：  cli/build-apk.sh samples/multi demo out/multi.apk
set -e

export JAVA_HOME=/home/user/douyu-toolchain/jdk-17.0.21.1+2
BT=/home/user/douyu-toolchain/android-14
AJ=/home/user/douyu-toolchain/android-35/android.jar
P=/home/user/Doubao/chats/38452140298552322/duiyu-compiler
CLI=$P/cli

PROJ=$(cd "$1" && pwd)
NAME=$(basename "$PROJ")
PKG_SUFFIX=${2:-$(echo "$NAME" | tr -cd 'a-z0-9')}
LABEL="$NAME"
VER="1.0"
CODE="1"
ICON=""
ORIENT="portrait"
if [ -f "$PROJ/duiyu.conf" ]; then
  while IFS='=' read -r k v; do
    case "$k" in
      name) [ -n "$v" ] && LABEL="$v" ;;
      pkg)  [ -n "$v" ] && PKG_SUFFIX=$(echo "$v" | tr -cd 'a-z0-9') ;;
      ver)  [ -n "$v" ] && VER="$v" ;;
      code) [ -n "$v" ] && CODE="$v" ;;
      icon) ICON="$v" ;;
      orient) [ -n "$v" ] && ORIENT="$v" ;;
    esac
  done < "$PROJ/duiyu.conf"
fi
ICONFILE="$P/assets/appres/ic_launcher.png"
if [ -n "$ICON" ]; then
  case "$ICON" in
    /*) [ -f "$ICON" ] && ICONFILE="$ICON" ;;
    *)  [ -f "$PROJ/$ICON" ] && ICONFILE="$PROJ/$ICON" ;;
  esac
fi
OUT=${3:-$P/cli/out/$NAME.apk}
case "$OUT" in
  /*) ;;
  *) OUT="$PWD/$OUT" ;;
esac
mkdir -p "$(dirname "$OUT")"

W=$(mktemp -d)
trap 'rm -rf "$W"' EXIT

echo "== 1. 合并源文件 =="
python3 - "$PROJ" "$P" "$W" <<'PYEOF'
import os, sys, re
proj, root_p, work = sys.argv[1], sys.argv[2], sys.argv[3]

used = set()
def files(d):
    out = []
    for n in sorted(os.listdir(d)):
        p = os.path.join(d, n)
        if os.path.isdir(p):
            out += files(p)
        elif n.endswith('.duiyu'):
            out.append(p)
    return out

def resolve(frm, ref, global_):
    rel = ref if '.' in os.path.basename(ref) else ref + '.duiyu'
    base = os.path.join(proj, '_global') if global_ else os.path.dirname(frm)
    return os.path.join(base, rel)

allf = files(proj)
refd = set()
for f in allf:
    for line in open(f, encoding='utf-8').read().split('\n'):
        t = line.strip()
        if t.startswith('[[include:') and t.endswith(']]'):
            refd.add(os.path.abspath(resolve(f, t[10:-2].strip(), False)))
        elif t.startswith('[[import:') and t.endswith(']]'):
            refd.add(os.path.abspath(resolve(f, t[9:-2].strip(), True)))

def expand(f, chain, depth):
    if depth > 10 or f in chain or not os.path.exists(f):
        return ''
    chain = chain | {f}
    out, tail = [], []
    for line in open(f, encoding='utf-8').read().split('\n'):
        t = line.strip()
        if t.startswith('[[include:') and t.endswith(']]'):
            tail.append(expand(os.path.abspath(resolve(f, t[10:-2].strip(), False)), chain, depth + 1))
        elif t.startswith('[[import:') and t.endswith(']]'):
            tail.append(expand(os.path.abspath(resolve(f, t[9:-2].strip(), True)), chain, depth + 1))
        else:
            out.append(line)
    return '\n'.join(out + tail)

order = [f for f in allf if os.path.abspath(f) not in refd]
if not order:
    order = allf
merged = '\n'.join(expand(os.path.abspath(f), frozenset(), 0) for f in order)
open(os.path.join(work, 'merged.duiyu'), 'w', encoding='utf-8').write(merged)

natives = dispatch = jsd = web = ''
perms = []
globals_src = ''
ra = merged.find('[[root]]')
if ra >= 0:
    rb = merged.find('[[/root]]')
    if rb < 0:
        sys.exit('[[root]] 没有结尾 [[/root]]')
    block = merged[ra + 8:rb]
    merged = merged[:ra] + merged[rb + 9:]
    keep = []
    for line in block.split('\n'):
        t = line.strip()
        if t.startswith('android.permission.') or t.startswith('permission '):
            perms.append(t[11:].strip() if t.startswith('permission ') else t)
            continue
        keep.append(line)
    globals_src = '\n'.join(keep)


i = 0
while True:
    a = merged.find('[[java:', i)
    if a < 0:
        break
    he = merged.find(']]', a)
    head = merged[a + 7:he].strip()
    b = merged.find('[[/java]]', he)
    if he < 0 or b < 0:
        sys.exit('[[java:' + head + ']] 没有结尾 [[/java]]')
    body = merged[he + 2:b]
    m, params = head, []
    if ':' in head:
        m, rest = head.split(':', 1)
        m = m.strip()
        params = [x.strip() for x in rest.split(',') if x.strip()]
    gives = re.search(r'\breturn\b', body) is not None
    decl = ', '.join('String ' + x for x in params)
    call = ', '.join('__arg(args,%d)' % k for k in range(len(params)))
    natives += '\n    %s%s(%s) {\n%s\n    }\n' % ('public String ' if gives else 'public void ', m, decl, body)
    if gives:
        dispatch += '            if (n.equals("%s")) {\n                toast(%s(%s));\n                return;\n            }\n' % (m, m, call)
        jsd += '        if (name.equals("%s")) {\n            return %s(%s);\n        }\n' % (m, m, call)
    else:
        dispatch += '            if (n.equals("%s")) {\n                %s(%s);\n                return;\n            }\n' % (m, m, call)
        jsd += '        if (name.equals("%s")) {\n            %s(%s);\n            return "";\n        }\n' % (m, m, call)
    wd = ', '.join('String a%d' % k for k in range(len(params)))
    wa = ', '.join('a%d' % k for k in range(len(params)))
    web += '        @android.webkit.JavascriptInterface\n        public String %s(%s) {\n            return __webCall("%s", new String[] { %s });\n        }\n\n' % (m, wd, m, wa)
    i = b + 9

tmpl = open(os.path.join(root_p, 'assets/main.tmpl'), encoding='utf-8').read()
main = tmpl.replace('{{NATIVES}}', natives).replace('{{DISPATCH}}', dispatch) \
           .replace('{{JSDISPATCH}}', jsd).replace('{{WEBAPI}}', web) \
           .replace('{{GLOBALS}}', globals_src)
os.makedirs(os.path.join(work, 'src/com/duiyu/app'), exist_ok=True)
os.makedirs(os.path.join(work, 'src/com/feinanshu/duiyucompiler'), exist_ok=True)
print('DEBUG javasegs', len(re.findall(r'\[\[file:([A-Za-z0-9_]+):java\]\]', merged)))
for cm in re.finditer(r'\[\[file:([A-Za-z0-9_]+):java\]\]', merged):
    cls = cm.group(1)
    hb = merged.find(']]', cm.start())
    fe = merged.find('[[/file]]', hb)
    if fe < 0:
        sys.exit('[[file:' + cls + ':java]] 没有结尾 [[/file]]')
    jp = os.path.join(work, 'src/com/duiyu/app/' + cls + '.java')
    code = merged[hb + 2:fe]
    code = '\n'.join(l for l in code.split('\n') if not l.strip().startswith('package '))
    open(jp, 'w', encoding='utf-8').write('package com.duiyu.app;\n' + code)

open(os.path.join(work, 'src/com/duiyu/app/Main.java'), 'w', encoding='utf-8').write(main)
open(os.path.join(work, 'src/com/feinanshu/duiyucompiler/Engine.java'), 'w', encoding='utf-8').write(
    open(os.path.join(root_p, 'assets/engine.src'), encoding='utf-8').read())

perms += [x.strip() for x in re.findall(r'\[\[perm:([^\]]+)\]\]', merged)]
merged = '\n'.join(l for l in merged.split('\n') if not l.strip().startswith('[[perm:'))
open(os.path.join(work, 'merged.duiyu'), 'w', encoding='utf-8').write(merged)
open(os.path.join(work, 'perms.txt'), 'w', encoding='utf-8').write('\n'.join(perms))

segs = re.findall(r'\[\[(?:file|web):([^\]]+)\]\]', merged)
if not segs:
    sys.exit('没有任何界面段')
print('   界面段：' + '、'.join(s.strip() for s in segs))
if perms:
    print('   权限：' + '、'.join(perms))
PYEOF

echo "== 2. 清单 =="
cat > "$W/AndroidManifest.xml" <<EOF
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="com.duiyu.$PKG_SUFFIX"
    android:versionCode="$CODE"
    android:versionName="$VER">
    <uses-sdk android:minSdkVersion="24" android:targetSdkVersion="28" />
    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
    <application android:label="$LABEL" android:icon="@mipmap/ic_launcher" android:usesCleartextTraffic="true">
        <activity android:name="com.duiyu.app.Main" android:exported="true" android:screenOrientation="$ORIENT">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
EOF

python3 - "$W/AndroidManifest.xml" "$W/perms.txt" <<'PYEOF'
import os, sys
mp, pp = sys.argv[1], sys.argv[2]
if os.path.exists(pp) and os.path.getsize(pp) > 0:
    s = open(mp, encoding='utf-8').read()
    added = []
    for pm in open(pp, encoding='utf-8').read().split('\n'):
        pm = pm.strip()
        if pm and ('name="%s"' % pm) not in s:
            added.append('    <uses-permission android:name="%s" />' % pm)
    if added:
        s = s.replace('    <application', '\n'.join(added) + '\n    <application')
        open(mp, 'w', encoding='utf-8').write(s)
        print('   清单已加权限 ' + str(len(added)) + ' 条')
PYEOF

echo "== 3. javac =="
mkdir -p "$W/classes"
$JAVA_HOME/bin/javac -encoding UTF-8 -source 8 -target 8 -nowarn \
  -classpath "$AJ:$P/assets/rhino.jar" -d "$W/classes" \
  $(find "$W/src" -name '*.java') 2>&1 | grep -v "bootstrap class path" || true
if [ ! -f "$W/classes/com/duiyu/app/Main.class" ]; then
  echo "编译失败：Main.class 没有生成" >&2
  exit 1
fi

echo "== 4. dex =="
mkdir -p "$W/dex"
$BT/d8 --release --lib "$AJ" --min-api 24 --output "$W/dex" \
  $(find "$W/classes" -name '*.class') "$P/assets/rhino.jar"

echo "== 5. 打包 =="
mkdir -p "$W/res/mipmap"
cp "$ICONFILE" "$W/res/mipmap/ic_launcher.png"
$BT/aapt2 compile --dir "$W/res" -o "$W/res.zip"
$BT/aapt2 link -I "$AJ" --manifest "$W/AndroidManifest.xml" \
  -o "$W/unsigned.apk" --min-sdk-version 24 --target-sdk-version 28 \
  --auto-add-overlay "$W/res.zip"
cd "$W"
for d in dex/classes*.dex; do
  cp "$d" .
  zip -q -j unsigned.apk "$(basename "$d")"
done

if [ ! -f "$W/unsigned.apk" ]; then
  echo "打包失败：清单链接没出 apk" >&2
  exit 1
fi

echo "== 6. 对齐 =="
$BT/zipalign -f 4 "$W/unsigned.apk" "$W/aligned.apk"

echo "== 7. 签名 =="
if [ ! -f "$CLI/duiyu-cli.jks" ]; then
  $JAVA_HOME/bin/keytool -genkeypair -keystore "$CLI/duiyu-cli.jks" \
    -alias duiyu -keyalg RSA -keysize 2048 -validity 12000 \
    -storepass android -keypass android \
    -dname "CN=Duiyu CLI, O=FeiNanShu, C=CN" >/dev/null 2>&1
fi
$BT/apksigner sign --ks "$CLI/duiyu-cli.jks" --ks-pass pass:android \
  --key-pass pass:android --out "$OUT" "$W/aligned.apk"

echo "== 完成 =="
ls -lh "$OUT"
echo "包名 com.duiyu.$PKG_SUFFIX"