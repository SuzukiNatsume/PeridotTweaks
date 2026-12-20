# LeicaCameraHook

一个面向小米澎湃 OS（HyperOS 4）原厂相机的 **LSPosed（libxposed API 102）** 运行时 Hook 模块，无需替换系统 `MiuiCamera.apk`，即可在非徕卡机型上解锁并修复内置的徕卡视觉体验、水印、快门声、滤镜、街拍模式、录像滤镜 4K/60fps 限制及隐藏实验室功能。

> **验证环境**：Redmi Turbo 3 / POCO F6（`peridot`） · HyperOS `OS4.0.3.0.XNPCNXM` · 小米相机 `com.android.camera` `v6.7.000620.4` · LSPosed (libxposed API 102)

---

## 功能列表

所有功能均在模块设置页提供独立开关，按稳定性分组展示：

### 徕卡视觉与核心体验（稳定可用）
- **徕卡水印**：解锁经典 / 百年纪念 / 限量徕卡水印
- **徕卡红主题与图标资源**：伪造 `ro.theme_customize=LCC`，启用徕卡红强调色与 `Bl.n` 徕卡资源类
- **徕卡快门声 & 双画质核心**：解锁徕卡机械/经典快门声与 `CvType` 支持
- **顶栏显示 `Leica STD` 入口**：补齐 HAL 能力判断，在拍照/人像顶栏显示徕卡画质入口
- **徕卡滤镜（拍照 / 人像 / Fastshot）**：解锁全部内置本地徕卡滤镜

### 录像滤镜增强（稳定可用）
- **解除录像滤镜 1080p30 限制**：绕过 `ComponentConfigVideoQuality` 的分辨率/帧率上限，解锁 1080p60 / 4K 滤镜录制
- **自动隐藏黑屏的录像滤镜**：保留可用的经典徕卡录像滤镜（`Vivid / Natural / B&W / B&W HC / Sepia`），自动隐藏 `peridot` 底层 Video HAL 缺失的 7 项（`Chrome / Classic / Contemporary / Eternal / Brass / Teal / IA`）

### 拍摄玩法与隐藏入口（稳定可用）
- **Fastshot 街拍模式（含色彩修复）**：解锁街拍模式，内置 `cameraId -1 -> 0` 回退与 `0xe1 -> 0xa3` 过饱和修复
- **隐藏「实验室 / 高级设置」页**：无需 root 改属性即可在相机设置页显示实验功能 Tab（`camera.lab.options`）
- **普通拍照手动对焦**：在普通拍照对焦框中支持手动对焦调节
- **自定义 LUT 调试模式**：支持从 `/sdcard/` 加载自定义 LUT（`camera.debug.lut`）

### 实验性 / 当前机型不兼容（默认关闭）
以下模式依赖旗舰机型底层 ODM 算法库、硬件外设或已废弃布局，默认关闭，仅保留开关供研究测试：
- 徕卡传奇模式（`Leica Essential`，缺失 M3/M9/M10-R ODM 算法库）
- 拍立得模式（`Polaroid`，MIX Flip 随身拍打印机专属）
- 魔法分身（`Clone`，缺失 `FenShenCam` 原生 `.so` 库）
- 电影模式（`Cinematic`，缺失旗舰 CamX 虚化管线）
- 导演模式（`Cinemaster`，官方已废弃旧布局）
- 10-bit 预览调试

---

## 安装与使用

1. 从 [Releases](../../releases) 下载最新 APK 并安装；
2. 打开 **LSPosed 管理器 → 模块 → 启用 LeicaCameraHook → 勾选作用域「相机 (`com.android.camera`)」**；
3. 本模块默认**隐藏桌面图标**，需要调整开关时直接从 **LSPosed 管理器 → LeicaCameraHook → 设置图标** 进入；
4. 每次修改开关后，请**强行停止**相机 App 使配置生效。

---

## 本地编译

需要 JDK 17 与 Android SDK（`compileSdk = 37.2`）：

```bash
./gradlew assembleDebug
```

输出 APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。

---

## 免责声明

本模块面向特定版本小米相机（`v6.7.000620.4`）的混淆符号编写，相机升级后部分 Hook 点可能需要重新适配；每个 Hook 均已做异常兜底，不会导致宿主崩溃。
