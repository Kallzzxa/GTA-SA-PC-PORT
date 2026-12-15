# GTA SA PC Port 1.0.8 — HUD size setting

1.0.7 made the HUD keep its proportions on wide panels, which un-stretched the
radar but shrank every element beside the old stretched look: on a 2400x1080
panel the width scale fell from 2400/640 = 3.75 to the height's 1080/448 =
2.41, so the weapon icon, clock, health bar, money and help text all came out
about two thirds of their old width.

The launcher gains a **HUD size** setting — **130% (default)**, 100%, 115%,
150% — that grows both HUD axes together, so the HUD gets its old presence
back without stretching: the radar stays round and text keeps its shape.
130% puts the weapon icon at 147x182 on a 2400x1080 panel, against 176x140
stretched in 1.0.6 and 113x140 in 1.0.7. Left-anchored elements still
measure from the left edge, the top-right cluster from the right, the radar
from the bottom; nothing clips at any of the four sizes.

Fullscreen, the frame limit setting and everything else are 1.0.7's.

Version `1.0.8` (versionCode **26**). The application id is
`com.kallzzxa.gtasapcport`, so this installs over 1.0.7 and beside the
upstream port; point it at the same game folder and the saves in
`<game folder>/user` are shared. The APK contains **no game assets**: supply
your own PC GTA San Andreas 1.0 folder, as before.

Upstream: Yexclsv25/gtasa-pc-matching (itself a fork of Almamu's
byte-matching decompilation). Credits and licence are upstream's.
