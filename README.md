# AlookLite

AlookLite 是一款轻量级 Android 浏览器应用，采用 Material 3 暗色主题设计，提供简洁高效的浏览体验。

## 功能特性

- **WebView 浏览** — 完整网页浏览支持，自定义 User-Agent，JavaScript/DOM 存储
- **标签页管理** — 多标签页切换，支持 WebView 状态保存与恢复
- **书签系统**
  - **主页书签** — 添加到主页的快捷卡片，支持双列布局、长按删除
  - **设置书签** — 独立书签列表页，支持搜索、删除
  - 两套数据隔离存储（Room 数据库）
- **历史记录** — 自动记录浏览历史，支持搜索
- **下载管理** — 网页资源视频嗅探与下载
- **快捷链接** — 主页默认快捷链接（Google、YouTube、GitHub 等）
- **剪贴板检测** — 搜索栏自动检测剪贴板内容，快速粘贴

## 技术架构

- **语言**: Kotlin
- **UI**: Material 3 暗色主题，ViewBinding
- **架构**: 单 Activity + Jetpack Navigation (Fragment-based)
- **数据库**: Room (Bookmark、History、DownloadRecord、HomeLink)
- **最低 SDK**: 24 (Android 7.0)
- **目标 SDK**: 34

## 构建与运行

### 前置条件

- Android Studio Hedgehog 或更高版本
- JDK 17+
- Android SDK 34

### 构建步骤

1. 克隆项目
2. 用 Android Studio 打开项目根目录
3. 等待 Gradle 同步完成
4. 连接设备或启动模拟器
5. 点击 Run 或执行:
   ```bash
   ./gradlew assembleDebug
   ```

### 安装 APK

构建完成后 APK 位于:
```
app/build/outputs/apk/debug/app-debug.apk
```

## 设计主题

- **名称**: Midnight Aurora
- **配色**: 深蓝黑背景 (`#0F172A`) + 靛蓝主色 (`#6366F1`) + 霓虹薄荷强调色 (`#10B981`)
- **风格**: 完全暗色模式，Material 3 设计语言
