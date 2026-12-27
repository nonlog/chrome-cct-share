# Chrome CCT Share

**English** | [简体中文](README.zh-CN.md)

An LSPosed module (`com.log.chromecctshare`) for Chrome on Android that brings Chrome's full native share sheet actions—**Send to your devices**, **Long screenshot**, **Print**, and rich Favicon link previews—into **all Chrome Custom Tabs (CCT)**, without command-line flags or startup warning banners.

## Background

1. **Expired Chromium Feature Flag (`ShareCustomActionsInCCT`)**  
   Chromium natively supports `ShareDelegate` custom share actions inside Custom Tabs behind `kShareCustomActionsInCCT` (`FEATURE_DISABLED_BY_DEFAULT`). Because its `flag-metadata.json` milestone expired in M135, the option is hidden from `chrome://flags` and automatically stripped from `Local State`.
2. **Third-Party Custom Toolbar Share Buttons (`ButtonType.OTHER`)**  
   Apps such as **Telegram** and **Nagram XF** attach their own toolbar share icon via `CustomTabsIntent.Builder.setActionButton(..., ShareBroadcastReceiver)`. Chrome classifies these buttons as `ButtonType.OTHER` (`0`) instead of `ButtonType.CCT_SHARE_BUTTON` (`1`), bypassing `ShareDelegate` and firing a bare `Intent.ACTION_SEND` without Chrome's custom actions.
3. **Isolated Split Architecture (`split_chrome.apk`)**  
   Modern Chrome packages `FeatureMap` in `base.apk` while isolating `CustomTabActivity` and `CustomButtonParamsImpl` inside `split_chrome.apk`.

## Features

- **Zero Command-Line Flags or Warning Banners**: Enables `ShareCustomActionsInCCT` directly in memory via `FeatureMap.isEnabledInNative(String)`—no `/data/local/tmp/chrome-command-line` file and no `bad_flags_prompt` snackbar.
- **Third-Party Share Button Interception**: Watches isolated split `ClassLoader` creation (`org.chromium.base.BundleUtils` + `Instrumentation.newActivity`) and upgrades custom toolbar share buttons (`ButtonType.OTHER` -> `ButtonType.CCT_SHARE_BUTTON`), including across `Parcelable` saved-state restoration.
- **DexKit Dynamic Resolution with Fingerprint Cache**: Resolves obfuscated Chromium symbols via [DexKit](https://github.com/LuckyPray/DexKit) (`2.3.1`, 16 KB page-size aligned) and caches results in `code_cache/chrome_cct_share_hooks.json` keyed by both `base.apk` and `split_chrome.apk` fingerprints.
- **Material 3 Settings UI**: Edge-to-edge Jetpack Compose Material 3 settings screen with Material You dynamic colors, Adaptive & Monochrome icon support, and dedicated English and Simplified Chinese localization.
- **16 KB Page Size Ready**: Built as a signed release APK with verified 16 KB ELF `LOAD` segment and ZIP page alignment for Android 15–17+.

## Supported Browsers

- `com.android.chrome` (Chrome Stable)
- `com.chrome.beta` (Chrome Beta)
- `com.chrome.dev` (Chrome Dev)
- `com.chrome.canary` (Chrome Canary)

## Installation

1. Install the signed release APK.
2. Enable **Chrome CCT Share** in LSPosed Manager and select your Chrome browser(s) in the module scope.
3. Force-stop Chrome once and open any link in a Chrome Custom Tab.

## License

MIT
