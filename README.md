# TypeMaster OTG

A 100% offline touch-typing tutor built natively with **Kotlin, Jetpack Compose, Material 3, Room, and DataStore**, designed for Android phones and tablets connected to physical keyboards via **USB OTG** (or Bluetooth).

## Features
- **Hardware Keyboard Capture:** Captures raw `KeyEvent` presses without popping up the soft keyboard, ignores auto-repeat holds, and displays a live **Connect keyboard via OTG** prompt after 5 seconds if no physical keyboard is detected (with an optional touch-key fallback).
- **Color-Coded Visual Keyboard Guide:** Full ANSI QWERTY guide showing the next key, required `Shift` key, and finger zone color hints.
- **42 Structured Lessons (7 Stages):** Progress from Home Row to Top Row, Bottom Row, Shift/Capitals, Numbers, Punctuation, and Symbols — plus a **Placement Test** to unlock ahead.
- **Rich Offline Content Library:**
  - 50 original practice paragraphs (`paragraphs-001.json` + `paragraphs-002.json`) across Easy, Medium, and Hard difficulties.
  - 40 original multi-page short stories (`stories-001.json` + `stories-002.json`) across Fable, Adventure, Mystery, Humor, and Moral categories.
  - Non-repeating random loader backed by Room.
- **Practice Modes:** Lessons, Paragraphs, Stories, 1/2/5-min Timed Tests, Custom Text, and Adaptive Error Drills generated from your weakest keys.
- **Progress Reports & Backups:** WPM & Accuracy trend line chart, most-missed keys bar chart, keyboard error-rate heatmap, 12 unlockable achievements, daily goal progress ring, and zero-permission JSON/CSV export & import.
- **Accessibility & Comfort:** Light/Dark/System themes, font family selector (including **Lexend** dyslexia-friendly option), font size slider, stop-on-error mode, backspace toggle, and synthesized click/error sound effects.

## Build an APK From Your Phone (GitHub Actions)
1. Push/connect this project to a GitHub repository using the **GitHub** button in AI Studio.
2. Open your repository in your mobile browser and tap the **Actions** tab.
3. Select **Build Android APK**, then tap **Run workflow** (it also runs automatically on pushes to `main`).
4. Once the build turns green, open the completed run and tap **TypeMaster-OTG-debug-apk** under **Artifacts** to download the ZIP containing `app-debug.apk`.
5. Unzip and install `app-debug.apk` on your Android phone (enable *Install unknown apps* for your browser/files app when prompted).

## Using a USB OTG Keyboard
1. Plug your USB keyboard into your phone or tablet using a USB-C / Micro-USB OTG adapter (some phones require turning on **OTG Connection** inside Android *Settings -> System/Additional settings*).
2. Open **TypeMaster OTG** — the top banner automatically switches to **OTG Ready** when detected.
3. Start any lesson or practice session and begin typing!
