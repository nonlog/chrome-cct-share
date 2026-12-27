# Chrome CCT Share

[English](README.md) | **简体中文**

面向 Android 版 Chrome 的 LSPosed 模块（包名 `com.log.chromecctshare`），在所有 **Chrome Custom Tabs（应用内自定义标签页）** 中启用与完整版 Chrome 标签页一致的原生分享面板动作——包括 **发送到你的设备（Send to your devices）**、**长截图**、**打印** 以及带网站图标的链接卡片预览，无需命令行参数文件，也不会触发底部安全警告弹窗。

## 背景原理

1. **已过期的 Chromium 实验开关（`ShareCustomActionsInCCT`）**  
   Chromium 原生具备在 Custom Tabs 中挂载 `ShareDelegate` 自定义动作的能力，但受限于默认关闭的 `kShareCustomActionsInCCT`（`FEATURE_DISABLED_BY_DEFAULT`）。由于该开关在 `flag-metadata.json` 中的过期里程碑为 M135，新版 Chrome 已将其从 `chrome://flags` 隐藏，且写入 `Local State` 也会在启动校验时被自动清除。
2. **第三方应用自定义顶栏分享按钮（`ButtonType.OTHER`）**  
   **Telegram**、**Nagram XF** 等应用在拉起 Custom Tab 时会通过 `CustomTabsIntent.Builder.setActionButton(..., ShareBroadcastReceiver)` 注入自定义顶栏分享按钮。Chrome 会将其归类为 `ButtonType.OTHER`（`0`）而非默认的 `ButtonType.CCT_SHARE_BUTTON`（`1`），导致点击时跳过 Chrome 原生 `ShareDelegate`，仅触发裸 `Intent.ACTION_SEND` 系统分享。
3. **Isolated Split 分包架构（`split_chrome.apk`）**  
   新版 Chrome 将 `FeatureMap` 放在 `base.apk`，而将 `CustomTabActivity` 与 `CustomButtonParamsImpl` 隔离在独立的 `split_chrome.apk` 类加载器中。

## 核心特性

- **无命令行文件、零警告条**：直接在内存中接管 `FeatureMap.isEnabledInNative(String)` 开启 `ShareCustomActionsInCCT`，无需 `/data/local/tmp/chrome-command-line`，彻底告别 `bad_flags_prompt` 底部警告。
- **自动接管第三方自定义分享按钮**：监听 `org.chromium.base.BundleUtils` 与 `Instrumentation.newActivity` 捕获 `split_chrome` 类加载器，在构造器及 `Parcelable` 状态恢复阶段将顶栏分享按钮由 `ButtonType.OTHER` 升级为 `ButtonType.CCT_SHARE_BUTTON`。
- **DexKit 动态解析与双 APK 指纹缓存**：基于支持 16 KB 页对齐的 [DexKit](https://github.com/LuckyPray/DexKit)（`2.3.1`）动态定位混淆符号，并结合 `base.apk` 与 `split_chrome.apk` 指纹缓存至 `code_cache/chrome_cct_share_hooks.json`。
- **Material 3 原生设置界面**：采用 Jetpack Compose Material 3 与沉浸式边到边布局，支持 Material You 动态取色、自适应与单色主题图标，并按系统语言独立适配纯英文与纯简体中文界面。
- **完整 16 KB 页大小兼容**：默认构建非调试版签名 Release APK，并在 CI 中强校验 ELF `LOAD` 段与 APK 16 KB 对齐，原生兼容 Android 15–17+。

## 支持的浏览器作用域

- `com.android.chrome`（Chrome 正式版）
- `com.chrome.beta`（Chrome Beta）
- `com.chrome.dev`（Chrome Dev）
- `com.chrome.canary`（Chrome Canary）

## 安装与启用

1. 安装签名版 Release APK。
2. 在 LSPosed 管理器中启用 **Chrome CCT Share**，并勾选对应 Chrome 浏览器作用域。
3. 强行停止 Chrome 一次，随后在任意应用中打开 Chrome Custom Tab 点击分享即可使用。

## 开源协议

MIT
