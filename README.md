# X 视频下载器（Android）

原生 Android Studio 项目。支持从 X 分享菜单接收推文链接、粘贴多条链接并顺序下载公开推文视频。

## 功能
- Android 分享接收（ACTION_SEND / text/plain）
- 多链接批量队列
- yt-dlp Android runtime + FFmpeg
- 优先 MP4 视频/音频并合并为 MP4
- 输出到公共目录 `Download/XVideos`
- 不要求 Termux、Shizuku、root 或 X 登录 Cookie

## 构建
1. 安装 Android Studio（建议最新版）和 Android SDK Platform 35。
2. 打开本项目根目录 `XVideoDownloader`。
3. 等待 Gradle Sync 完成（需要联网下载依赖）。
4. 选择 Build > Build Bundle(s) / APK(s) > Build APK(s)。
5. APK 输出在 `app/build/outputs/apk/debug/app-debug.apk`。

命令行构建：

```bash
gradle assembleDebug
```

## 使用
1. 安装 APK。
2. 在 X 中打开一条公开推文，点分享，选择“X 视频下载器”；或者复制多个推文链接后粘贴进输入框，每行一条。
3. 点“开始批量下载”。
4. 文件保存在手机 `Download/XVideos`。

## 说明
- 项目依赖 `io.github.junkfood02.youtubedl-android` 0.18.1；它将 yt-dlp 与 Python runtime 打包进 Android 库。FFmpeg 模块用于合并音视频。
- X 的页面和视频提取机制可能变化；遇到提取失败时，可更新该库/yt-dlp 版本后重新构建。
- 仅下载你有权保存的内容；不要用于绕过访问控制、私密内容或版权限制。
- 第三方下载引擎采用 GPL-3.0，发布/分发 APK 时请遵守其许可证及依赖许可证要求。

## 不在电脑上安装 Android Studio？
项目内含 GitHub Actions 工作流 `.github/workflows/build-apk.yml`。将项目上传到自己的 GitHub 仓库后，在仓库 Actions 页面运行 **Build Android APK**，完成后从工作流的 Artifacts 下载 `XVideoDownloader-debug-apk`，解压即可得到 `app-debug.apk`。这是未发布签名的 debug APK，Android 安装时需允许该来源安装应用。
