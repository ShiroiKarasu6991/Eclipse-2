<div align="center">
  <img src="docs/images/hero.png" alt="Eclipse 2 Home and Features screens" width="86%" />
  <p>
    <a href="https://github.com/somilkhan/Eclipse-2/releases/latest"><img alt="Release" src="https://img.shields.io/github/v/release/somilkhan/Eclipse-2?style=for-the-badge&logo=github&color=1a1a2e&labelColor=0d0d0d"/></a>
    <a href="LICENSE"><img alt="License: GPL-3.0" src="https://img.shields.io/badge/License-GPL--3.0-5856D6?style=for-the-badge&labelColor=0d0d0d"/></a>
    <a href="https://t.me/Eclipse2discussion"><img alt="Telegram" src="https://img.shields.io/badge/Telegram-Community-26A5E4?style=for-the-badge&logo=telegram&labelColor=0d0d0d"/></a>
  </p>
</div>

# Eclipse 2

An Xposed module for Instagram (Android 9+) on libxposed API 102, covering privacy switches, downloads, a cleaner feed and custom themes. You control it from a menu inside Instagram (long-press the Explore tab). A companion app handles status, logs, backups, themes and updates.

Eclipse 2 looks up what it needs inside Instagram at runtime with [DexKit](https://github.com/LuckyPray/DexKit), so most features keep working after Instagram updates without a new module release.

**[Download](https://github.com/somilkhan/Eclipse-2/releases/latest)** · [Telegram](https://t.me/Eclipse2discussion) · [Features](#features) · [Install](#installation)

> Continues [InstaEclipse](https://github.com/Xposed-Modules-Repo/ps.reso.instaeclipse) by [ReSo7200](https://github.com/ReSo7200) (called InstaEclipse 2 until 0.8.4). It has its own package name, so it installs beside the original and settings don't carry over. See [NOTICE](NOTICE).

## Screenshots

<table>
  <tr>
    <td align="center"><img src="docs/images/home-dark.png" width="210" alt="Home"/><br/><sub>Home</sub></td>
    <td align="center"><img src="docs/images/features-dark.png" width="210" alt="Features"/><br/><sub>Features</sub></td>
    <td align="center"><img src="docs/images/theme-dark.png" width="210" alt="Themes"/><br/><sub>Themes</sub></td>
    <td align="center"><img src="docs/images/logs-dark.png" width="210" alt="Logs"/><br/><sub>Logs</sub></td>
  </tr>
</table>

## Features

- **Ghost Mode**: hidden seen/typing/story views, screenshot bypass, view-once unlock, last-seen spoof
- **Messages**: chat export, jump to first message, unsent log, edit history, voice downloads
- **Stories & Reels**: story info and results, full downloads, quality/speed/seek controls
- **Downloads**: posts, reels, stories, profile pictures/profiles, audio-only, max upload quality — [full list](docs/features/REGISTRY_REPORT.md)
- **Feed**: following-only, hide suggestions and promos, exact dates, no autoplay
- **Profiles**: confirm follow/like, comment search & export, profile spoofing, followers history
- **Privacy**: app/DM locks, block ads & tracking, remove Meta AI, location & device spoofing
- **Looks & focus**: custom themes/fonts/emoji, hide tabs, Focus Lock / Extreme mode

<details>
<summary><b>All feature groups</b></summary>

Ghost Mode · Messages · Stories · Reels · Downloads & media · Feed · Likes/comments/profiles · Navigation (tabs) · Privacy & security · Appearance · Distraction Free · Tools & developer options · Companion app (status, search, updater, logs, in-app patcher, 18 languages). Every feature is a switch in the menu; keys and tests are in the [feature registry](docs/features/REGISTRY_REPORT.md).

</details>

## Compatibility

| | |
|---|---|
| **Instagram** | `459.0.0.47.68` stable — checked offline (hook-verify), not device-tested in code (`IgCompat.DEVICE_TESTED` is empty) · `458.0.0.0.67` alpha and `457.0.0.55.73` also checked offline. The in-app recommendation is channel-aware (`IgCompat.recommendedFor`): alpha users are offered the checked alpha build, everyone else the checked stable build. Use an [APKMirror](https://www.apkmirror.com/apk/instagram/instagram-instagram/instagram-459-0-0-47-68-release/) build, not Play Store. [Matrix](docs/COMPATIBILITY_MATRIX.md) |
| **Android / framework** | Android 9+ · libxposed API 102 only: [Vector](https://github.com/JingMatrix/Vector/releases/latest) 2.2+, LSPosed 2.1+, or [LSPatch](https://github.com/JingMatrix/LSPatch/releases/latest) 1.0+. Older frameworks: 1.0.0 logs unsupported and installs nothing |
| **Tests** | 764 unit tests in CI — 762 passed, 0 failed, 2 skipped |

<details>
<summary><b>Known issues in 1.0.1</b></summary>

- **In-app patcher:** patching works. Installing the patched build over the official Instagram needs the official app uninstalled first, because the patched build carries a different signature.
- A few edge shapes (some thread types, some feed layouts, some Instagram builds) can behave differently. Jump to first message and Hide suggestions both have safety fallbacks.
- A "not found" right after an Instagram update usually goes away after you clear the DexKit cache (Features → Root → Clear DexKit cache).

**Something broken?** Please [open an issue](https://github.com/somilkhan/Eclipse-2/issues/new) or report it in the [Telegram group](https://t.me/Eclipse2discussion). Your Instagram version, framework name + version, and a screenshot or logs help a lot.

</details>

## Installation

Download from [**Releases**](https://github.com/somilkhan/Eclipse-2/releases/latest), then:

**Rooted (Vector / LSPosed):** install Eclipse 2 → enable the module + tick Instagram in the manager → force-stop Instagram → long-press the Explore tab.

**No root (in-app patcher):** install Eclipse 2 → open it → **Help → LSPatch** → pick a clean Instagram APK (checked builds above) → Patch → install the result, log in. Patching with standalone LSPatch 1.0+ also works. ⚠️ The patched build uses the patcher's own signature, so uninstall the official Instagram first.

> Don't hide Eclipse 2 from Instagram with Hide My Applist: the in-app menu reads its text from this app and will break without it.

**Updates:** companion app → Help → About → Check for updates. The companion app checks the checksum and signature before Android shows the install prompt. Nothing installs until you tap.

## FAQ

<details>
<summary><b>A feature does nothing</b></summary>

Toggle the module off/on in Vector/LSPosed/LSPatch, force-stop Instagram, reopen. Features → Run patch diagnostics shows what attached.
</details>

<details>
<summary><b>Module missing or "unsupported"</b></summary>

1.0.1 needs libxposed API 102 (Vector 2.2+ / LSPosed 2.1+ / LSPatch 1.0+). Older frameworks get one unsupported log line and no hooks.
</details>

<details>
<summary><b>Menu text missing / features blocked by Instagram config</b></summary>

Menu text missing → remove Eclipse 2 from Hide My Applist. Features blocked → Developer Options → Restore Default Config. Developer Options labels as numbers on Stable → use a Beta/Alpha build.
</details>

<details>
<summary><b>Still stuck?</b></summary>

Ask in the [Telegram group](https://t.me/Eclipse2discussion) and include your Instagram version and framework.
</details>

<details>
<summary><b>Build from source</b></summary>

Needs JDK 21 + Android SDK.

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
python3 tools/registry/generate.py --check --strict
```

CI also checks the parity matrix, menu index, legacy-reference scan and 16 KB alignment. See [CONTRIBUTING.md](CONTRIBUTING.md) for the rules. Per-hook checks run via `tools/hook-verify/run.sh`.
</details>

## Credits & license

Created by [ReSo7200](https://github.com/ReSo7200); maintained by [somilkhan](https://github.com/somilkhan), with [contributors](https://github.com/somilkhan/Eclipse-2/graphs/contributors) and translators. Built with [libxposed](https://github.com/libxposed/api), [Vector](https://github.com/JingMatrix/Vector), [LSPatch](https://github.com/JingMatrix/LSPatch) and [DexKit](https://github.com/LuckyPray/DexKit).

Free software under [GPL-3.0](LICENSE). Modified builds must publish their source. It includes GPL-3.0 code from HushGram and Apache-2.0 InstaEclipse code (notices in [NOTICE](NOTICE) / [LICENSES/Apache-2.0.txt](LICENSES/Apache-2.0.txt)). It is not affiliated with Meta or Instagram. See [Disclaimer](DISCLAIMER.md).
