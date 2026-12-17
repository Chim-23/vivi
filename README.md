# Vivi Browser

基于系统 WebView 的 Android 轻量浏览器：简洁壳层 UI、多标签、书签/历史、下载、广告拦截、全站 CSS/JS 注入、站点规则、阅读模式、原生视频播放（ExoPlayer）。

## 环境

- JDK 11+
- Android SDK（`local.properties` 中 `sdk.dir`）
- 真机或模拟器 API 26+

## 构建

```bash
./gradlew assembleDebug
```

输出：`app/build/outputs/apk/debug/app-debug.apk`

## 使用说明

- **地址栏**：输入 URL 或关键词（默认 DuckDuckGo 搜索）。
- **菜单（⋮）**：阅读模式、书签、历史、新标签、标签概览、广告拦截与暗色注入开关。
- **滚动网页**：向下滚动可隐藏顶部 Omni；向上滚动显示。
- **视频**：检测到媒体 URL 时底部提示可用原生播放。
- **下载**：保存到 `Download/vivi/`。

## 模块

| 模块 | 说明 |
|------|------|
| `core-design` | 主题、留白、字体层级 |
| `core-data` | Room + DataStore |
| `core-web` | WebView 客户端 |
| `core-inject` | 全站注入资源 |
| `core-rules` | 站点规则 JSON |
| `core-adblock` | 基础过滤列表 |
| `core-download` | 系统 DownloadManager |
| `feature-browser` | 主界面 |
| `feature-reader` | 阅读模式 |
| `feature-player` | ExoPlayer |

## 后续可增强

- Noto 字体通过 Google Fonts 下载
- 规则 OTA、更完整的 EasyList
- 标签 WebView 状态持久化、`WebView.saveState`
- JDK 17 + AGP 8 以使用 `compileSdk 35`