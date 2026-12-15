# GTA SA PC Port 1.0.7 — true fullscreen and a frame limit setting

This fork's first release, based on the upstream GTA SA Port 1.0.6. Two things
change; everything else is upstream's.

**Fullscreen that actually fills the panel.** On a 20:9 phone (2400x1080) the
game was stretched sideways — the radar came out an oval — with black bars at
the sides. Three causes, three fixes:

- The camera's aspect ratio was PC's fixed 16:9 (or 4:3 with the widescreen
  preference off, which is the default), whatever the panel's shape. It now
  takes the screen's own aspect, so the horizontal field of view widens
  instead of the picture stretching.
- The HUD scaled x by the width and y by the height from its 640x448 design
  screen, stretching every element sideways. Both axes now take the height's
  scale, so the radar is round and text keeps its proportions; left-anchored
  elements still measure from the left edge, right-anchored from the right.
- The window did not opt into the display cutout, so Android letterboxed it
  away from the punch-hole camera. It now lays out into the cutout's short
  edges and fills the panel.

**A Frame limit setting in the launcher.** The game's own limiter defaults to
30 FPS and there was no launcher setting to change it. The launcher now offers
**60 (default, stable)**, **Unlimited** and **30**, overriding the in-game
Display Setup limiter. Replay playback and beat-synced minigames keep their
30 cap, as upstream has them.

Version `1.0.7` (versionCode **25**). The application id is
`com.kallzzxa.gtasapcport`, so this installs **beside** the upstream port
rather than replacing it; point it at the same game folder and the saves in
`<game folder>/user` are shared. The APK contains **no game assets**: supply
your own PC GTA San Andreas 1.0 folder, as before.

Upstream: Yexclsv25/gtasa-pc-matching (itself a fork of Almamu's
byte-matching decompilation). Credits and licence are upstream's.
