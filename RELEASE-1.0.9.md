# GTA SA PC Port 1.0.9 — centred script text

The intro caption ("Francis INTL. Airport, Liberty City, 1992.") sat right of
centre on wide panels. Script text coordinates are written for the 640x448
design screen, and DrawScriptText measured x back from the right edge —
`screenWidth - (640 - x) * HUD_MULT_X` — which only centres when HUD_MULT_X
is screenWidth / 640, the old stretched scale. At the proportional scale on
a 2400x1080 panel with HUD size 130% (HUD_MULT_X = 3.13), the caption's
x = 320 landed at 2400 - 320 * 3.13 = 1397, 58% across the screen.

Script design coordinates now centre the design canvas on the screen
(HUD_DESIGN_X in dma.h): the canvas is 640 * HUD_MULT_X pixels wide and its
left edge sits at (screenWidth - that) / 2, so x = 320 lands on
screenWidth / 2 at every HUD size and aspect. The same mapping applies to
SET_MESSAGE_FORMATTING's message centre, which scaled from the left edge
alone and fell short of centre the other way. Big messages (mission
passed/failed, wasted/busted), cutscene subtitles, garage and radio text
already centred on screenWidth / 2 and are unchanged; right-anchored zone
names and left-anchored help text keep their anchors.

Fullscreen, the frame limit and HUD size settings are 1.0.7/1.0.8's.

Version `1.0.9` (versionCode **27**). The application id is
`com.kallzzxa.gtasapcport`, so this installs over 1.0.8 and beside the
upstream port; point it at the same game folder and the saves in
`<game folder>/user` are shared. The APK contains **no game assets**: supply
your own PC GTA San Andreas 1.0 folder, as before.

Upstream: Yexclsv25/gtasa-pc-matching (itself a fork of Almamu's
byte-matching decompilation). Credits and licence are upstream's.
