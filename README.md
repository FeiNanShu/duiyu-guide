# FN 编译

安卓端自研编译器：把 `.duiyu` 文本编成可安装的 APK，全程在设备内完成。

- 介绍与下载：<https://feinanshu.github.io/duiyu-guide/>
- 语法速查：<https://feinanshu.github.io/duiyu-guide/syntax.html>
- 完整介绍：<https://feinanshu.github.io/duiyu-guide/intro.html>
- 安装包：见右侧 Releases，或直接 [下载最新版](https://github.com/FeiNanShu/duiyu-guide/releases/latest)

> 只有一个版本，不区分专业版与普通版。FN 是作者名字缩写，不是站点名。分发渠道是堆域应用市场。

## 特点

- 页面段写 HTML / CSS / JavaScript，不需要学新语言
- 产物是原生 View，不是 WebView 壳；CSS 动画与变换原生支持
- 需要系统能力时挂 Java：`[[java:名]]`、`[[file:类名:java]]`、`[[root]]`、`[[service:]]`、`[[receiver:]]`
- 需要逐帧自绘时换引擎：jar / dex / so / assets 丢进 `engine/`，写 `engine=入口类`
- 一个项目就是一个文件夹，可以放多个 `.duiyu`
- `[[server]]` 直接把外部页面当键值库，不用自己搭后端

## 仓库结构

| 路径 | 内容 |
| --- | --- |
| `index.html` | 宣传落地页（GitHub Pages 首页） |
| `syntax.html` | 语法速查（可搜索、点击复制） |
| `intro.html` | 完整介绍：段、CSS、脚本、engine、server、编译 |
| `pro.html` | 旧地址，跳转到 `intro.html` |
| `compiler/src` | 编译器本体的 Java 源码 |
| `compiler/assets/main.tmpl` | 产物 Main.java 模板 |
| `compiler/assets/engine.src` | 产物运行时引擎（与 `Engine.java` 保持一致） |
| `compiler/cli/build-apk.sh` | 桌面侧编译单个项目的脚本 |
| `compiler/build.sh` | 构建编译器本体的脚本 |
| `images/` | 页面用图 |
| `samples/js-console` | 示例工程：WebView 版 JS 控制台 |

工具链二进制（`android.jar`、`d8.zip`、`ecj.zip`、`rhino.jar`、签名密钥）不在仓库内，构建前需自行放入 `assets/`。

## 版本

当前 0.9.43。

> 页面均为纯静态，不请求任何接口；改版本号时需同步 `index.html` 的下载区、`intro.html` 的版本行与本文件。
