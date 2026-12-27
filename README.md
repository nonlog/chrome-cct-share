# Chrome CCT Share

An LSPosed module for Chrome on Android that brings Chrome's full native share sheet actions—**Send to your devices**, **Long screenshot**, **Print**, and rich Favicon link previews—into **all Chrome Custom Tabs (CCT)**, without command-line flags or startup warning banners.

Chrome Android LSPosed 模块：在所有 **Chrome Custom Tabs（应用内自定义标签页）** 中启用与完整版 Chrome 标签页一致的原生分享动作（**发送到你的设备 `Send to your devices`**、**长截图**、**打印** 及网站图标预览），无需任何命令行文件，无底部安全警告弹窗。

## Why / 背景原理

1. **Expired Chromium Flag (`ShareCustomActionsInCCT`)**:
   Chromium has native support for `ShareDelegate` custom actions in Custom Tabs behind `kShareCustomActionsInCCT` (`FEATURE_DISABLED_BY_DEFAULT`), whose `chrome://flags` UI entry expired in M135 and gets stripped from `Local State`.
2. **Third-Party Custom Toolbar Share Buttons (`ButtonType.OTHER`)**:
   Apps like **Telegram / Nagram XF** attach their own toolbar share icon via `CustomTabsIntent.Builder.setActionButton(..., ShareBroadcastReceiver)`. Chrome classifies these as `ButtonType.OTHER` (`0`) rather than `ButtonType.CCT_SHARE_BUTTON` (`1`), bypassing `ShareDelegate` and firing a bare `Intent.ACTION_SEND` without Chrome's custom actions.
3. **Isolated Split Architecture (`split_chrome.apk`)**:
   Modern Chrome packages `FeatureMap` in `base.apk` while isolating `CustomTabActivity` and `CustomButtonParamsImpl` inside `split_chrome.apk`.

## How It Works / 实现机制

- **DexKit Dynamic Resolution + Cache**: Resolves `FeatureMap.isEnabledInNative(String)` in `base.apk` and `CustomButtonParamsImpl` in `split_chrome.apk` via [DexKit](https://github.com/LuckyPray/DexKit), caching targets in `code_cache/chrome_cct_share_hooks.json` keyed by APK size & mtime.
- **Native Feature Enablement**: Forces `ShareCustomActionsInCCT` to `true` in memory—no `/data/local/tmp/chrome-command-line` and no `bad_flags_prompt` snackbar.
- **Third-Party Share Button Upgrade**: Watches isolated split `ClassLoader` creation (`org.chromium.base.BundleUtils` + `Instrumentation.newActivity`) and upgrades custom toolbar share buttons (`ButtonType.OTHER` -> `ButtonType.CCT_SHARE_BUTTON`), including across `Parcelable` saved-state restoration.

## Supported Apps / 作用域

- `com.android.chrome` (Chrome Stable)
- `com.chrome.beta` (Chrome Beta)
- `com.chrome.dev` (Chrome Dev)
- `com.chrome.canary` (Chrome Canary)

## License

MIT
