# Firefox Tab Menu (LSPosed)

An LSPosed module for Firefox for Android builds with a tab strip (tablets). Long-press a tab to get a context menu, like in Chrome.

- New tab to the right
- Duplicate (keeps the back history)
- Mute / unmute tab
- Send to your device (Firefox's share sheet)
- Close · Close other tabs · Close tabs to the left · Close tabs to the right

A long press opens the menu. If you move your finger, the menu closes and you can drag the tab as usual. While a tab is playing sound, its title starts with 🔊, and a muted tab shows 🔇.

The menu labels are in Russian.

## Compatibility

Works with browsers based on modern Firefox for Android (Fenix) that have the tab strip. Tested on Firefox Nightly 164, Iceraven 2.55 and Waterfox 1.2.13. The module only hooks Fenix classes whose names survive minification and the public GeckoView API, and finds everything else by reflection. If a build is not compatible, the menu simply does not appear.

In Waterfox the tab strip is off by default: Settings → Customize → Show tab bar.

## Installation

1. Install the APK from [Releases](../../releases).
2. Enable the module in LSPosed and select the browsers you want.
3. Force-stop the browser in Android app settings and open it again.

## Building

Requires JDK 17+ and Python 3. No Android SDK is needed: the code is compiled against API stubs in `dev/stubs`, and apktool, r8 and uber-apk-signer are downloaded into `tools/`.

```
python build.py
```

Output: `out/FirefoxTabMenu-LSPosed.apk`, signed with the key in `keystore/` (created on the first build).
