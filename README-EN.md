# Romaster Launcher

[![Apache License 2.0](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.x-blue.svg)](https://kotlinlang.org)
[![Android](https://img.shields.io/badge/Android-Launcher-green.svg)](https://developer.android.com)

**Custom Android launcher** focused on deep personalization: free-form desktop, modular widgets, assemblies, animated reactions, shared globals with [Romaster LiveWall Engine](https://github.com/Romaster1985/Romaster-Live-Wallpaper-Engine), smart app drawer, and Nova/ADW-style icon packs.

Documented version: **1.9.279**

<p align="center">
  <img src="Screenshots/romaster-launcher-banner.png" alt="Romaster Launcher" width="420"/>
</p>

<p align="center">
  <img src="Screenshots/01-home-desktop.png" alt="Romaster Launcher — home screen" width="280"/>
</p>

> Versión en español: [README.md](README.md)

---

## Table of contents

- [Screenshots](#screenshots)
- [Home screen](#home-screen)
- [Dock](#dock)
- [Folders](#folders)
- [App drawer](#app-drawer)
- [Icons and appearance](#icons-and-appearance)
- [Romaster widgets](#romaster-widgets)
- [System widgets](#system-widgets)
- [Animated reactions](#animated-reactions)
- [Shared globals (Launcher ↔ LiveWall)](#shared-globals-launcher--livewall)
- [Settings](#settings)
- [Backup and persistence](#backup-and-persistence)
- [Build](#build)
- [Notes](#notes)
- [License](#-license)

---

## Screenshots

| Home | Drawer | Romaster widgets |
|:---:|:---:|:---:|
| ![](Screenshots/01-home-desktop.png) | ![](Screenshots/04-app-drawer-smart-folders.png) | ![](Screenshots/09-widget-picker-romaster.png) |

| Modular widget | Assembly | Widget stack |
|:---:|:---:|:---:|
| ![](Screenshots/44-modular-desktop-gradient.png) | ![](Screenshots/22-assemble-modules-picker.png) | ![](Screenshots/28-stack-widget-menu.png) |

| Modular editor | Reactions | Wallpaper / Settings |
|:---:|:---:|:---:|
| ![](Screenshots/39-modular-editor-formula.png) | ![](Screenshots/08-reaction-launch-clock.png) | ![](Screenshots/34-empty-longpress-wallpaper-settings.png) |

| Shared globals | Cover formula | LiveWall toggle |
|:---:|:---:|:---:|
| ![](Screenshots/release/20270101_145534.jpg) | ![](Screenshots/release/20270101_165740.jpg) | ![](Screenshots/release/20270101_143100.jpg) |

> Screenshots live under [`Screenshots/`](Screenshots/). Reaction/menu icons under [`Screenshots/icons/`](Screenshots/icons/). Release shots under [`Screenshots/release/`](Screenshots/release/).

---

## Home screen

- **System wallpaper** (static and live).
- **Multi-page** desktop with page indicator.
- **Configurable grid** (e.g. 5×6), icon scale, desktop–dock spacing.
- **Parallax** wallpaper on page change.
- **Page transitions**: None, Simple, Cube, Hinge, Swing, Rotate, Flip, Vertical flip, Accordion, Zoom fade, Zoom fade + translate, Crystal.
- **Unlock animations** (icons vs widgets).
- **Empty long-press**: Wallpaper picker and Settings.
- App icons from the drawer; context menu: Remove, App info, Uninstall.
- **Notification badges** (dot or number, position, colors).
- Widget **resize handles**.
- Desktop **view pooling** (less flicker when refreshing widgets or icon packs).

### Drawer shortcut

**1×1** drawer icon on home or dock. Menu: Change icon, Animation, Remove.

### Wallpapers

System picker (static apps + live wallpapers). Crop align: Left / Center / Right / Stretch.

---

## Dock

- Toggle on/off; independent icon size and spacing.
- Optional **glass** edge.
- Apps, drawer shortcut, and common shortcuts.

---

## Folders

- **Paged** mode (horizontal swipe + dots) and other modes.
- Folder grid (e.g. 4×4); unread badges; drag apps in/out.

---

## App drawer

- Live search; **Smart Folders** by category; A–Z sections.
- Icon size, custom groups, **hidden apps**; open via icon or swipe.
- Long-press: Add to folder, Hide, App info, Uninstall.
- Precise install/uninstall updates (no ghost icons restored on the desktop).

---

## Icons and appearance

### Icon packs

**Nova / ADW** compatible (`appfilter.xml`). Installed packs + system defaults.

### Icon animations

| Style | Effect |
|--------|--------|
| None | No feedback |
| Bounce tap | Press-in + soft bounce |
| Zoom toward user | Scale up |
| Elastic squash | Elastic compress |
| Spin and fade | Rotate + fade |

### Unread badges

Dot or number; size; four corners; colors. Requires notification access.

---

## Romaster widgets

Dedicated **Romaster Widgets** section in the widget picker.

### Widget stack

Multi-page host for system widgets (typical 4×2).

- **Manage widgets**: previous order is kept; new items append at the end.
- Stack order, V/H swipe, transition animations, **Retry / refresh**.
- Coexists with Romaster and system widgets on the same page.

### Images & animated GIFs

- Load PNG/GIF; aspect: fill, fit, stretch, crop.
- **Load from formula** (cover art / media fields).
- Reactions, assemble with modules, resize, grid/free, z-order.

#### Load from formula (music cover)

Long-press → **Load from formula**:

| Formula | Use |
|---------|-----|
| `$mi(cover)$` | Now-playing album art |
| `$mi(title)$` / `$mi(artist)$` | Track metadata |
| `$mi(playing)$` | `1` while playing, `0` otherwise |

Requires **notification access**. Updates on track change (not every progress tick).

<p align="center">
  <img src="Screenshots/release/20270101_165740.jpg" width="480" alt="Load from formula and assemble modules"/>
</p>

After **assembling** a cover with a frame or other modules, formulas **stay active**. Disassemble to edit individual members.

### Romaster clock

Built-in clock/date (~5×2). Supports reactions.

### Modular widget

<img src="Screenshots/icons/ic_modular_widget_sq.png" width="72" alt="Modular widget"/>

Dynamic text with formulas (default **4×2**).

| Control | Description |
|---------|-------------|
| **Formula** | `$df(hh:mm)$`, `$df(EEEE)$`, `$df(dd/MMM/yyyy)$`, etc. |
| **Font** | System or custom TTF/OTF |
| **Text size** | Slider up to large values |
| **Alignment** | **3×3** grid (9 points) |
| **Colors** | **Simple** or **Blend** (C1→C2) |
| **Blend orientation** | Horizontal / Vertical |
| **Blend strength** | 0% → 100% |
| **Blend center** | 0–100% (default 50%) |

Editor preview is sticky and 1:1 with the real widget size.

### Assembled widgets

1. Long-press → **Assemble modules**.
2. Thumbnails + checkboxes.
3. Save → name → composite preview.
4. Reusable from the Romaster picker.

| Action | Description |
|--------|-------------|
| **Assemble** | Previews → name → save |
| **Disassemble** | Split pieces, relative positions kept |
| **Reactions** | On the **whole** host (child reactions overridden) |
| Resize | Scales from the **center** of the group |

#### RWidgets persistence

`Documents/Romaster Launcher/RWidgets/`

| Path | Use |
|------|-----|
| `config.json` | Assembly definition |
| `preview.png` | Picker thumbnail |
| `media/` | Embedded PNG/GIF |
| `fonts/` | Modular fonts |
| `index.json` | Assembly index |

Template assets are **immutable** when disassembling. They are deleted only when the assembly is removed from the widget drawer.

---

## System widgets

Per-app list, search, previews. Menu: resize, placement, Retry/refresh, z-order, remove.

---

## Animated reactions

Node-based recipes for IMG/GIF, modular, clock, and **assembled** widgets.

| Section | Role |
|---------|------|
| **Trigger** | What starts the chain |
| **Connect** | AND / OR / DO |
| **Globals** | Boolean variables |
| **Anims** | Translate, Rotate, Scale, Fade, Hue roll, Reset |
| **Actions** | Open app / shortcut |

### Triggers

- Tap / Double tap, Swipe (4 directions)
- **Trigger Global bool**
- **Trigger functions** (rising edge 0→1):
  - `$mi(playing)$` — music active
  - `$if(mi(playing)==0, 1, 0)$` — real pause
  - `$si(locked)$`, `$si(darkmode)$`, `$bi(charging)$`, etc.

**Playback gate:** buffering/skip still count as playing; pause is confirmed after a short stable delay so infinite effects (Hue roll) survive track changes.

```
$mi(playing)$  →  Hue roll ∞
$if(mi(playing)==0, 1, 0)$  →  Reset transform
```

On an **assembly**, the reaction targets the **full host**.

---

## Shared globals (Launcher ↔ LiveWall)

The same boolean variables are shared between Romaster Launcher and [Romaster LiveWall Engine](https://github.com/Romaster1985/Romaster-Live-Wallpaper-Engine) through a **signature-protected ContentProvider** (no shared JSON files under Documents).

| | |
|---|---|
| **Authority** | `com.romaster.launcher.sharedglobals` |
| **URI** | `content://com.romaster.launcher.sharedglobals/bools` |
| **Permission** | `com.romaster.permission.SHARED_GLOBALS` |

1. Create a global in either app (e.g. `Wallpaper SW`).
2. It appears instantly in the other app.
3. Either side can read or write; updates are real-time.

| Formula | Meaning |
|---------|---------|
| `$gv(Wallpaper SW)$` | Read (`0` / `1`) |
| `$gv(Wallpaper SW)<-1$` | Assign true |
| `$gv(Wallpaper SW)<-0$` | Assign false |

<p align="center">
  <img src="Screenshots/release/20270101_145534.jpg" width="420" alt="Shared globals"/>
</p>

Launcher widgets can act as **switches** for the wallpaper: reactions flip the global; LiveWall drives its own animations from that value.

<p align="center">
  <img src="Screenshots/release/20270101_143100.jpg" width="420" alt="Wallpaper Anim ON/OFF"/>
</p>

**Install order:** Launcher first (defines permission + provider), then LiveWall Engine.

---

## Settings

Desktop, wallpaper, dock, folders, drawer, appearance, system (backup, restore, restart, factory reset, About).

---

## Backup and persistence

Layout, preferences, assemblies (RWidgets), modular fonts. Disassemble does not delete template assets.

---

## Build

- Android Studio / JDK 17+

```bash
./gradlew assembleDebug
```

- UI: `com.romaster.launcher.ui`
- Data: `AssembledModuleStore`, `MediaNowPlayingStore`, `BackupManager`
- Globals: `SharedGlobalsProvider`, `ReactionGlobalsStore`
- Formulas: `FormulaEngine` · Reactions: `ReactionEngine`

---

## Notes

- Active development (**1.9.x**).
- UI language: **Spanish** (English labels in the reaction editor).
- Nova-inspired UX with composable widgets, formulas, and reactions.

### Companion app

**Romaster LiveWall Engine** — live wallpaper using the same globals and formulas:

https://github.com/Romaster1985/Romaster-Live-Wallpaper-Engine

---

<p align="center">
  <b>Romaster Launcher</b> — make the home screen yours.
</p>

---

## 📄 License

[![Apache License 2.0](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)

Copyright 2025–2026 Román Ignacio Romero (Romaster)

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.

### Developer

**Román Ignacio Romero (Romaster)** 🇦🇷  
GitHub: [Romaster1985](https://github.com/Romaster1985)

- 💙 [Patreon — Romaster Android Tuning](https://www.patreon.com/romasterdroidtuning)
- ☕ [Buy me a coffee](https://buymeacoffee.com/romaster)

⭐ If you like the project, star it on GitHub!
