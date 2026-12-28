# BetterCast VR

Android receiver for [BetterCast](https://github.com/StephenLovino/BetterCast), adapted for **Meta Quest 2 Touch controllers** inside a 2D **Horizon OS** panel.

## Features

- **Adaptive Horizon OS 2D Panel**: Detects Meta Quest / Horizon OS devices and avoids rigid portrait locks so the 2D panel resizes naturally.
- **Laser Hover Tracking**: Keeps the normalized host pointer coordinates synchronized during `ACTION_HOVER_MOVE`, touch, and trackpad input relative to the active video rect (`Fit` or `Fill`).
- **Dual Controller Modes**:
  - **Desktop Mode** (default): Right thumbstick (`AXIS_Z` / `AXIS_RZ`) emits smooth continuous 60 Hz scrolling with configurable speed, deadzone, and natural Y inversion.
  - **Gamepad Mode**: Left thumbstick (`AXIS_X` / `AXIS_Y`) emulates `W / A / S / D` keyboard input (`keyDown` / `keyUp` with macOS virtual key codes), and right thumbstick (`AXIS_Z` / `AXIS_RZ`) moves the pointer continuously at 60 Hz.
- **Touch Button Mapping** (intercepted in `dispatchKeyEvent` before OS `KEYCODE_BACK`):
  - **B / X**: Right mouse button down/up at the current cursor position.
  - **Grip (L1 / R1)**: Hold to drag with the left mouse button (with automatic release on pause, focus loss, or disconnect).
  - **Y**: Toggle the Android/Horizon OS virtual soft keyboard and forward mapped keys to the host.
- **Live In-Stream Control Panel**: Floating glass popover accessible from the top-right gear button with Desktop/Gamepad toggle, scroll/pointer speed sliders, deadzone slider, natural scroll switch, keyboard trigger, and active HUD badges for Grip drag and pressed WASD keys.
- **Localized**: English and Italian UI for the new Quest 2 controls alongside the existing receiver translations.
- **Full Receiver Capabilities Preserved**: TCP/UDP streaming on port `51820`, hardware H.264 decoding, AAC audio playback, mDNS discovery & invite, local-only hotspot QR pairing, sender mode, Picture-in-Picture, and light/dark/system themes.

## Build & Sideload

1. Build the debug APK:
   ```bash
   gradle :app:assembleDebug
   ```
2. Install onto a Meta Quest 2 connected via USB:
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

## License

Licensed under the GNU General Public License v3.0 (GPLv3). See `LICENSE` and `ACKNOWLEDGMENTS.md`.
