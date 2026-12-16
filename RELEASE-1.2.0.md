# GTA-SA-PC-PORT 1.2.0

GTA San Andreas Android-style widgets and controls, modeled after `Almamu/gtasa-android-matching`:

- **Sprite-based GTA SA Android widgets** (`assets/touch/*.png`): replaced the homemade vector shapes with crisp 256x256 sprites for `punch`, `shoot`, `hud_lockon`, `hud_car`/`hud_bike`/`hud_bicycle`/`hud_chopper`/`hud_plane`/`hud_boat`/`hud_monstertruck`/`hud_train`/`hydraulicCar`/`hud_drop_jetpack` + rotating `hud_arrow`, weapon-specific melee/throw/spray/camera icons (`hud_knife`, `hud_bat`, `hud_katana`, `hud_chainsaw`, `hud_throw`, `hud_spraycan`, `hud_extinguisher`, `hud_detonator`, `flamethrower`, `goggles`, `hud_camera`), `hud_circle` + `hud_analognub`, `sprint` / `hud_swim` with live stamina fill gauge, `accelerate`/`brake`/`handbrake`, `hud_left`/`hud_right`, `horn`, `cam-toggle`, `leftshoot`, `hud_plus`/`hud_minus`, `hud_crouch`, `hud_dive`, `hud_rockets`, `hud_nitro`, `Yes`/`No`, and `hud_ticks`.
- **Custom PNG override support**: drop any `<name>.png` into `<game folder>/touch/` to override built-in sprites.
- **Authentic Android controls in C++ (`Pad.cpp`, `TaskPlayer.cpp`, `PlayerPed.cpp`, `CutsceneMgr.cpp`)**:
  - **Auto Lock-On & Fire**: holding `shoot` (`WIDGET_ATTACK`) with regular guns automatically locks on and fires (matching `gtasa-android-matching`), with optional **Free Aim** mode in the launcher.
  - **Scope / First-Person Targeting**: Sniper, RPG, Camera, and Goggles use `hud_lockon` (`WIDGET_ENTER_TARGETING` / `WIDGET_EXIT_TARGETING`) + `WIDGET_VC_SHOOT` + `hud_plus`/`hud_minus` zoom buttons.
  - **Tap-to-Target & Target Shift**: tap a ped on screen (`HandleTapToTarget`) or swipe left/right on the look area while locked on to switch targets.
  - **Double-Tap Gestures**: double-tap left stick to crouch (or dive in water), double-tap sprint to jump (or swim jump), double-tap melee punch for heavy attack, double-tap gas/brake on a bike for wheelie/stoppie (or BMX bunny hop).
  - **Look Behind**: hold the right look area (> 0.5 s) with the circular hold ring (`hud_ticks`) to look behind.
  - **Vehicle Controls**: digital left/right steering buttons for cars by default (plus Analog Stick option in launcher, and automatic analog steering on bikes/aircraft/boats), sliding touch across gas/brake/handbrake, handbrake burnout at standstill, contextual drive-by (`leftshoot` / `shoot`) auto-look+fire, horn, hydraulics, nitro, air-gun/rockets, radio swipe at top-center, and skip cutscene button.
  - **Weapon & Radar Gestures**: tap or swipe left/right on the top-right HUD weapon icon to swap weapons (hold for Vital Stats); tap the radar to open Pause.
