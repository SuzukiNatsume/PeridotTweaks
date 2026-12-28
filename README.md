# Peridot Tweaks 3.0.2

面向小米 HyperOS 的 LSPosed 与 SukiSU 综合模块，包含双卡信号堆叠、应用启动模糊与字体动画、原生电池详情、录屏 120 fps 和徕卡相机功能。

## 安装

在 SukiSU 中安装 `Peridot-Tweaks-3.0.2.zip`，重启后在 LSPosed 中启用 Peridot Tweaks，并选择系统界面、设置、手机管家、相机和屏幕录制。模块设置页提供总开关及各功能的独立开关。

## 实机验证环境

目前仅在 Redmi Turbo 3（peridot）上完成实机测试。其他小米手机可以试用，但系统内部实现和硬件能力可能不同，实际可用功能以设备表现为准。

- 设备：Redmi Turbo 3（peridot，HyperOS `OS4.0.3.0.XNPCNXM` / 小米相机 `6.7.000620.4`）、`myron`（HyperOS `OS4.0.8.0.XPMCNXM` / 小米相机 `6.7.000500.0`）
- 徕卡相机：基于 DEX 字节码锚点动态解析混淆符号并按 APK 指纹缓存，自动适配不同版本小米相机与多摄机型主摄 ID
- 手机管家：`13.8.1-261023.0.1`
- 录屏：已验证 120 fps 高帧率录制，实际有效帧率会受设备负载影响

## 构建

需要 JDK 21 和 Android SDK。Release 签名密钥默认从 `~/.android/peridottweaks-release/` 读取。

```bash
./gradlew bundlePeridotTweaks
```

产物位于 `build/outputs/Peridot-Tweaks-3.0.2.zip`。
