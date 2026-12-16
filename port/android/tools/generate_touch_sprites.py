#!/usr/bin/env python3
"""
Generate high-resolution (256x256 RGBA) GTA SA Android-style touch widget sprites
matching CTouchInterface's sprite names in Almamu/gtasa-android-matching.

All sprites are rendered at 512x512 (2x supersampling) and downsampled with Lanczos
for crisp anti-aliased edges, using clean white/light-gray iconography inside
GTA SA Mobile's translucent dark circle + soft ring so pale-green press tinting
(RGB 153, 204, 153) works identically to CWidgetButton.
"""

import math
import os
from PIL import Image, ImageDraw, ImageFilter

SIZE = 512
OUT_SIZE = 256
C = SIZE // 2

WHITE = (245, 247, 250, 245)
LIGHT = (218, 224, 230, 235)
MID = (170, 178, 186, 220)
DARK_CUT = (24, 28, 32, 230)
RING_COL = (240, 243, 246, 220)
DISC_FILL = (14, 17, 20, 150)
DISC_INNER = (28, 33, 38, 130)


def new_canvas():
    return Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))


def make_button_base():
    """GTA SA Mobile style dark translucent circular disc with soft glow & outer ring."""
    img = new_canvas()
    # Soft outer drop shadow
    shadow = new_canvas()
    sd = ImageDraw.Draw(shadow)
    r_outer = 224
    sd.ellipse((C - r_outer - 6, C - r_outer - 6, C + r_outer + 6, C + r_outer + 6),
               fill=(0, 0, 0, 110))
    shadow = shadow.filter(ImageFilter.GaussianBlur(10))
    img = Image.alpha_composite(img, shadow)

    d = ImageDraw.Draw(img)
    r = 216
    d.ellipse((C - r, C - r, C + r, C + r), fill=DISC_FILL)
    # Subtle top-half inner sheen
    r_in = 198
    d.arc((C - r_in, C - r_in, C + r_in, C + r_in), 200, 340, fill=(255, 255, 255, 34), width=8)
    # Crisp outer ring
    d.ellipse((C - r, C - r, C + r, C + r), outline=RING_COL, width=10)
    return img


def save_sprite(name, img, out_dir):
    out = img.resize((OUT_SIZE, OUT_SIZE), Image.Resampling.LANCZOS)
    out.save(os.path.join(out_dir, f"{name}.png"), "PNG")


def pt(x, y):
    return (C + x, C + y)


def poly(d, pts, fill=WHITE, outline=None, width=1):
    d.polygon([pt(x, y) for x, y in pts], fill=fill, outline=outline)


def circle(d, x, y, r, fill=WHITE, outline=None, width=1):
    d.ellipse((C + x - r, C + y - r, C + x + r, C + y + r), fill=fill, outline=outline, width=width)


def round_rect(d, x1, y1, x2, y2, r, fill=WHITE, outline=None, width=1):
    d.rounded_rectangle((C + x1, C + y1, C + x2, C + y2), radius=r, fill=fill, outline=outline, width=width)


def line(d, x1, y1, x2, y2, fill=WHITE, width=14):
    d.line((C + x1, C + y1, C + x2, C + y2), fill=fill, width=width)


def capsule(d, x1, y1, x2, y2, w, fill=WHITE):
    line(d, x1, y1, x2, y2, fill=fill, width=w)
    r = w / 2.0
    circle(d, x1, y1, r, fill=fill)
    circle(d, x2, y2, r, fill=fill)


# ---- Icon painters (drawn on top of base or standalone) ----

def draw_punch(d):
    # Classic GTA SA Android clenched fist: four curled fingers + tucked thumb + palm + wrist
    # Wrist / lower palm
    poly(d, [(-52, 118), (-70, 42), (-78, -14), (78, -14), (86, 46), (54, 118)], fill=WHITE)
    round_rect(d, -42, 76, 44, 114, 12, fill=LIGHT, outline=DARK_CUT, width=4)
    # Four curled fingers across the top
    finger_xs = [-58, -19, 20, 58]
    for i, fx in enumerate(finger_xs):
        top_y = -98 + abs(i - 1.5) * 9
        bot_y = -8 + abs(i - 1.5) * 4
        round_rect(d, fx - 18, top_y, fx + 18, bot_y, 16, fill=WHITE, outline=DARK_CUT, width=6)
    # Thumb tucked horizontally across lower knuckles
    round_rect(d, -86, -24, 34, 24, 20, fill=WHITE, outline=DARK_CUT, width=6)


def draw_shoot(d):
    # GTA SA Android shoot icon: crosshair reticle + center bullet/muzzle impact
    d.ellipse((C - 102, C - 102, C + 102, C + 102), outline=WHITE, width=16)
    d.ellipse((C - 62, C - 62, C + 62, C + 62), outline=LIGHT, width=6)
    # Four heavy outer ticks
    for ang in (0, 90, 180, 270):
        rad = math.radians(ang)
        x1, y1 = math.cos(rad) * 66, math.sin(rad) * 66
        x2, y2 = math.cos(rad) * 132, math.sin(rad) * 132
        capsule(d, x1, y1, x2, y2, 18, fill=WHITE)
    # Center glowing dot
    circle(d, 0, 0, 24, fill=WHITE)


def draw_lockon(d):
    # GTA SA Android lock-on scope reticle (corner brackets + fine crosshair + center target)
    r = 104
    seg = 44
    w = 14
    for sx in (-1, 1):
        for sy in (-1, 1):
            x, y = sx * r, sy * r
            capsule(d, x, y, x - sx * seg, y, w, fill=WHITE)
            capsule(d, x, y, x, y - sy * seg, w, fill=WHITE)
    d.ellipse((C - 68, C - 68, C + 68, C + 68), outline=WHITE, width=10)
    capsule(d, -92, 0, -28, 0, 10, fill=WHITE)
    capsule(d, 28, 0, 92, 0, 10, fill=WHITE)
    capsule(d, 0, -92, 0, -28, 10, fill=WHITE)
    capsule(d, 0, 28, 0, 92, 10, fill=WHITE)
    circle(d, 0, 0, 12, fill=WHITE)


def draw_sprint_figure(d):
    # Clean GTA SA Android running man silhouette (used for sprint fill gauge)
    circle(d, 38, -108, 28, fill=WHITE)
    # Torso leaning forward
    capsule(d, 24, -68, -16, 12, 34, fill=WHITE)
    # Front arm bent forward
    capsule(d, 16, -54, 68, -28, 22, fill=WHITE)
    capsule(d, 68, -28, 92, -62, 20, fill=WHITE)
    # Back arm swung back
    capsule(d, 12, -52, -48, -68, 22, fill=WHITE)
    capsule(d, -48, -68, -80, -32, 20, fill=WHITE)
    # Front leg striding forward
    capsule(d, -10, 14, 54, 48, 26, fill=WHITE)
    capsule(d, 54, 48, 42, 112, 22, fill=WHITE)
    # Back leg kicking back
    capsule(d, -16, 14, -76, 56, 26, fill=WHITE)
    capsule(d, -76, 56, -112, 30, 22, fill=WHITE)


def draw_swim_figure(d):
    # Swimmer silhouette + waves
    circle(d, 48, -56, 24, fill=WHITE)
    capsule(d, -74, 8, 24, -26, 28, fill=WHITE)
    capsule(d, 24, -26, 86, -8, 20, fill=WHITE)
    # Wave lines beneath
    for wy in (54, 92):
        pts = []
        for i in range(9):
            wx = -110 + i * 27.5
            yy = wy + math.sin(i * 1.4) * 14
            pts.append(pt(wx, yy))
        d.line(pts, fill=WHITE, width=14, joint="curve")


def draw_crouch(d):
    circle(d, 32, -82, 26, fill=WHITE)
    capsule(d, 20, -48, -32, 16, 32, fill=WHITE)
    capsule(d, 4, -28, 66, 22, 20, fill=WHITE)
    capsule(d, -32, 16, 34, 48, 26, fill=WHITE)
    capsule(d, 34, 48, 34, 108, 22, fill=WHITE)
    capsule(d, -32, 16, -78, 56, 26, fill=WHITE)
    capsule(d, -78, 56, -78, 108, 22, fill=WHITE)


def draw_dive(d):
    # Downward diving silhouette with arrow
    circle(d, 42, 32, 22, fill=WHITE)
    capsule(d, -58, -74, 18, 6, 26, fill=WHITE)
    capsule(d, 18, 6, 68, 72, 18, fill=WHITE)
    capsule(d, -58, -74, -92, -104, 18, fill=WHITE)
    # Downward dive arrow
    capsule(d, -78, 20, -78, 92, 14, fill=LIGHT)
    poly(d, [(-104, 68), (-52, 68), (-78, 108)], fill=LIGHT)


def draw_car(d):
    # GTA SA Mobile sedan side-profile
    poly(d, [(-132, 46), (-124, -10), (-74, -22), (-42, -74), (48, -74), (86, -18), (132, 0), (132, 46)], fill=WHITE)
    # Windows cut out
    poly(d, [(-60, -20), (-36, -60), (2, -60), (2, -20)], fill=DARK_CUT)
    poly(d, [(12, -20), (12, -60), (42, -60), (70, -20)], fill=DARK_CUT)
    # Wheels
    for wx in (-74, 76):
        circle(d, wx, 52, 34, fill=DARK_CUT)
        circle(d, wx, 52, 26, fill=WHITE)
        circle(d, wx, 52, 12, fill=DARK_CUT)


def draw_bike(d):
    # Motorcycle silhouette
    for wx in (-78, 78):
        circle(d, wx, 52, 34, fill=WHITE)
        circle(d, wx, 52, 18, fill=DARK_CUT)
    capsule(d, -78, 52, -18, 18, 18, fill=WHITE)
    capsule(d, 78, 52, 36, -42, 18, fill=WHITE)
    capsule(d, 20, -48, 52, -48, 14, fill=WHITE)
    poly(d, [(-64, 6), (-18, -16), (40, -18), (16, 26), (-36, 26)], fill=WHITE)


def draw_bicycle(d):
    for wx in (-74, 74):
        circle(d, wx, 44, 36, fill=None)
        d.ellipse((C + wx - 36, C + 44 - 36, C + wx + 36, C + 44 + 36), outline=WHITE, width=12)
    capsule(d, -74, 44, -14, -14, 12, fill=WHITE)
    capsule(d, -14, -14, 52, -14, 12, fill=WHITE)
    capsule(d, 52, -14, 74, 44, 12, fill=WHITE)
    capsule(d, -14, -14, -4, 44, 12, fill=WHITE)
    capsule(d, -4, 44, 52, -14, 12, fill=WHITE)
    capsule(d, -74, 44, -4, 44, 12, fill=WHITE)
    capsule(d, -28, -30, 0, -30, 12, fill=WHITE)
    capsule(d, 38, -32, 62, -32, 12, fill=WHITE)


def draw_chopper(d):
    # Main rotor
    capsule(d, -126, -68, 126, -68, 12, fill=WHITE)
    capsule(d, 0, -68, 0, -36, 16, fill=WHITE)
    # Cabin
    poly(d, [(-54, -36), (34, -36), (66, 4), (44, 36), (-42, 36), (-64, 4)], fill=WHITE)
    poly(d, [(-38, -24), (24, -24), (46, 0), (-38, 0)], fill=DARK_CUT)
    # Tail boom
    capsule(d, -52, -6, -122, -14, 16, fill=WHITE)
    capsule(d, -122, -34, -122, 6, 10, fill=WHITE)
    # Skids
    capsule(d, -42, 36, -54, 62, 10, fill=WHITE)
    capsule(d, 34, 36, 46, 62, 10, fill=WHITE)
    capsule(d, -74, 62, 72, 62, 12, fill=WHITE)


def draw_plane(d):
    # Plane top-down silhouette
    poly(d, [(0, -118), (18, -68), (18, -18), (122, 34), (122, 56), (18, 28),
             (16, 78), (54, 106), (54, 122), (0, 106), (-54, 122), (-54, 106),
             (-16, 78), (-18, 28), (-122, 56), (-122, 34), (-18, -18), (-18, -68)], fill=WHITE)


def draw_boat(d):
    poly(d, [(-116, 10), (122, 10), (90, 56), (-92, 56)], fill=WHITE)
    poly(d, [(-64, 10), (-42, -36), (32, -36), (56, 10)], fill=WHITE)
    poly(d, [(-34, -24), (24, -24), (38, 2), (-46, 2)], fill=DARK_CUT)
    # Waves
    for wy in (78,):
        pts = [pt(-114 + i * 28, wy + math.sin(i * 1.4) * 10) for i in range(9)]
        d.line(pts, fill=LIGHT, width=10, joint="curve")


def draw_monstertruck(d):
    poly(d, [(-106, -4), (-92, -46), (-42, -46), (-22, -84), (48, -84), (64, -44), (112, -32), (112, -4)], fill=WHITE)
    poly(d, [(-16, -72), (38, -72), (50, -44), (-16, -44)], fill=DARK_CUT)
    for wx in (-68, 68):
        circle(d, wx, 46, 48, fill=DARK_CUT)
        circle(d, wx, 46, 42, fill=WHITE)
        circle(d, wx, 46, 18, fill=DARK_CUT)


def draw_train(d):
    round_rect(d, -86, -80, 86, 62, 24, fill=WHITE)
    round_rect(d, -64, -56, 64, -8, 12, fill=DARK_CUT)
    circle(d, -48, 26, 14, fill=DARK_CUT)
    circle(d, 48, 26, 14, fill=DARK_CUT)
    capsule(d, -68, 74, -92, 114, 14, fill=WHITE)
    capsule(d, 68, 74, 92, 114, 14, fill=WHITE)
    capsule(d, -80, 96, 80, 96, 10, fill=LIGHT)


def draw_hydraulics_car(d):
    draw_car(d)
    # Up/down bounce arrows above roof
    poly(d, [(-18, -112), (18, -112), (0, -138)], fill=LIGHT)
    capsule(d, 0, -112, 0, -86, 10, fill=LIGHT)


def draw_jetpack(d):
    # Jetpack twin thrusters + shoulder straps
    round_rect(d, -62, -74, -14, 54, 18, fill=WHITE)
    round_rect(d, 14, -74, 62, 54, 18, fill=WHITE)
    round_rect(d, -26, -42, 26, 26, 8, fill=LIGHT)
    # Flames below
    poly(d, [(-54, 58), (-22, 58), (-38, 114)], fill=LIGHT)
    poly(d, [(22, 58), (54, 58), (38, 114)], fill=LIGHT)


def draw_accelerate(d):
    # Tall gas pedal with horizontal grip ribs & subtle up indicator
    poly(d, [(-44, -108), (56, -108), (36, 108), (-64, 108)], fill=WHITE)
    for ry in (-62, -22, 18, 58):
        shift = -ry * 0.09
        capsule(d, -34 + shift, ry, 28 + shift, ry, 10, fill=DARK_CUT)
    poly(d, [(-18, -132), (18, -132), (0, -152)], fill=LIGHT)


def draw_brake(d):
    # Wide rectangular brake pedal with angled tread slots
    round_rect(d, -88, -76, 88, 76, 20, fill=WHITE)
    for rx in (-54, -18, 18, 54):
        capsule(d, rx, -48, rx, 48, 12, fill=DARK_CUT)
    poly(d, [(-18, 98), (18, 98), (0, 122)], fill=LIGHT)


def draw_handbrake(d):
    # Classic (P) brake symbol inside circle
    d.ellipse((C - 82, C - 82, C + 82, C + 82), outline=WHITE, width=16)
    d.arc((C - 114, C - 114, C + 114, C + 114), 130, 230, fill=WHITE, width=14)
    d.arc((C - 114, C - 114, C + 114, C + 114), -50, 50, fill=WHITE, width=14)
    # Bold P
    capsule(d, -22, -44, -22, 46, 20, fill=WHITE)
    d.arc((C - 26, C - 52, C + 36, C + 6), 270, 90, fill=WHITE, width=18)


def draw_steer_arrow(d, direction):
    # Crisp chunky GTA SA arrow left/right
    s = direction  # -1 left, +1 right
    poly(d, [(-s * 100, -26), (s * 8, -26), (s * 8, -72), (s * 108, 0),
             (s * 8, 72), (s * 8, 26), (-s * 100, 26)], fill=WHITE)


def draw_up_down_arrow(d, dy):
    poly(d, [(-26, -dy * 98), (-26, dy * 6), (-72, dy * 6), (0, dy * 106),
             (72, dy * 6), (26, dy * 6), (26, -dy * 98)], fill=WHITE)


def draw_horn(d):
    # Classic trumpet/speaker horn + sound arcs
    poly(d, [(-96, -24), (-40, -24), (24, -74), (24, 74), (-40, 24), (-96, 24)], fill=WHITE)
    d.arc((C + 10, C - 58, C + 88, C + 58), -55, 55, fill=WHITE, width=14)
    d.arc((C + 26, C - 92, C + 126, C + 92), -55, 55, fill=WHITE, width=14)


def draw_camera(d):
    # Film/photo camera silhouette
    round_rect(d, -104, -56, 104, 76, 24, fill=WHITE)
    round_rect(d, -44, -96, 44, -46, 14, fill=WHITE)
    circle(d, 0, 10, 44, fill=DARK_CUT)
    circle(d, 0, 10, 22, fill=WHITE)
    circle(d, 72, -30, 10, fill=DARK_CUT)


def draw_leftshoot(d):
    # Car door + SMG muzzle shooting out left
    poly(d, [(-18, -42), (76, -42), (96, 46), (-18, 46)], fill=WHITE)
    round_rect(d, -4, -30, 62, 8, 8, fill=DARK_CUT)
    # Gun barrel + muzzle flash to the left
    capsule(d, -18, -16, -84, -16, 16, fill=WHITE)
    poly(d, [(-86, -16), (-124, -44), (-108, -16), (-130, 0), (-108, 16), (-124, 44)], fill=LIGHT)


def draw_swapgun(d):
    capsule(d, -86, -38, 60, -38, 16, fill=WHITE)
    poly(d, [(32, -74), (96, -38), (32, -2)], fill=WHITE)
    capsule(d, 86, 38, -60, 38, 16, fill=WHITE)
    poly(d, [(-32, 2), (-96, 38), (-32, 74)], fill=WHITE)


def draw_plus(d):
    capsule(d, -82, 0, 82, 0, 28, fill=WHITE)
    capsule(d, 0, -82, 0, 82, 28, fill=WHITE)


def draw_minus(d):
    capsule(d, -82, 0, 82, 0, 28, fill=WHITE)


def draw_knife(d):
    poly(d, [(-96, 76), (-76, 96), (-28, 48), (-48, 28)], fill=LIGHT)
    poly(d, [(-44, 34), (-24, 14), (96, -96), (78, -28), (-14, 54)], fill=WHITE)
    capsule(d, -56, 18, -18, 56, 14, fill=WHITE)


def draw_bat(d):
    capsule(d, -86, 86, -36, 36, 16, fill=LIGHT)
    poly(d, [(-46, 26), (76, -104), (104, -76), (-26, 46)], fill=WHITE)
    circle(d, 90, -90, 20, fill=WHITE)


def draw_katana(d):
    capsule(d, -96, 96, -42, 42, 14, fill=LIGHT)
    capsule(d, -56, 28, -28, 56, 14, fill=WHITE)
    poly(d, [(-40, 36), (98, -106), (106, -96), (-32, 46)], fill=WHITE)


def draw_chainsaw(d):
    round_rect(d, -96, -32, -16, 48, 16, fill=WHITE)
    round_rect(d, -108, -54, -44, -26, 8, fill=LIGHT)
    poly(d, [(-22, -18), (94, -50), (112, -32), (102, -10), (-16, 24)], fill=WHITE)
    circle(d, -56, 8, 16, fill=DARK_CUT)


def draw_nightstick(d):
    capsule(d, -82, 82, 82, -82, 22, fill=WHITE)
    capsule(d, -26, 26, -62, -10, 16, fill=LIGHT)


def draw_golfclub(d):
    capsule(d, -72, -92, 34, 74, 14, fill=WHITE)
    poly(d, [(28, 68), (88, 56), (96, 86), (26, 92)], fill=WHITE)


def draw_poolcue(d):
    poly(d, [(-104, 92), (-92, 104), (104, -92), (96, -104)], fill=WHITE)


def draw_shovel(d):
    capsule(d, -92, 92, 18, -18, 16, fill=WHITE)
    poly(d, [(12, -32), (68, -96), (104, -76), (94, -22), (32, 12)], fill=WHITE)


def draw_brassknuckle(d):
    round_rect(d, -86, 12, 86, 62, 24, fill=WHITE)
    for bx in (-60, -20, 20, 60):
        circle(d, bx, -22, 24, fill=WHITE)
        circle(d, bx, -22, 12, fill=DARK_CUT)


def draw_throw(d):
    # Grenade silhouette
    round_rect(d, -28, -96, 28, -64, 8, fill=WHITE)
    capsule(d, 22, -82, 68, -54, 12, fill=LIGHT)
    round_rect(d, -56, -58, 56, 86, 44, fill=WHITE)
    capsule(d, -54, -10, 54, -10, 8, fill=DARK_CUT)
    capsule(d, -54, 34, 54, 34, 8, fill=DARK_CUT)
    capsule(d, 0, -56, 0, 84, 8, fill=DARK_CUT)


def draw_spraycan(d):
    round_rect(d, -42, -32, 42, 96, 16, fill=WHITE)
    poly(d, [(-42, -32), (-22, -62), (22, -62), (42, -32)], fill=LIGHT)
    round_rect(d, -14, -92, 14, -62, 6, fill=WHITE)
    # Spray mist
    for dx, dy in ((38, -86), (62, -102), (66, -74), (88, -88)):
        circle(d, dx, dy, 8, fill=LIGHT)


def draw_extinguisher(d):
    round_rect(d, -38, -42, 38, 96, 20, fill=WHITE)
    round_rect(d, -16, -76, 16, -42, 6, fill=WHITE)
    capsule(d, -32, -84, 36, -84, 12, fill=WHITE)
    poly(d, [(20, -60), (88, -82), (92, -36), (20, -48)], fill=LIGHT)


def draw_detonator(d):
    round_rect(d, -46, -48, 46, 94, 16, fill=WHITE)
    capsule(d, -24, -48, -24, -104, 12, fill=WHITE)
    circle(d, 16, -68, 18, fill=LIGHT)
    round_rect(d, -24, -16, 24, 32, 8, fill=DARK_CUT)


def draw_flamethrower(d):
    round_rect(d, -96, -12, 44, 34, 10, fill=WHITE)
    capsule(d, -44, 34, -44, 68, 16, fill=WHITE)
    capsule(d, 44, 6, 98, 6, 12, fill=WHITE)
    poly(d, [(96, 6), (132, -24), (118, 6), (134, 34)], fill=LIGHT)


def draw_goggles(d):
    round_rect(d, -98, -32, -14, 36, 24, fill=WHITE)
    round_rect(d, 14, -32, 98, 36, 24, fill=WHITE)
    capsule(d, -18, -10, 18, -10, 14, fill=WHITE)
    circle(d, -56, 2, 18, fill=DARK_CUT)
    circle(d, 56, 2, 18, fill=DARK_CUT)


def draw_flowers(d):
    capsule(d, -74, 88, 22, -16, 14, fill=LIGHT)
    for ang in range(0, 360, 60):
        rad = math.radians(ang)
        circle(d, 36 + math.cos(rad) * 32, -36 + math.sin(rad) * 32, 20, fill=WHITE)
    circle(d, 36, -36, 16, fill=DARK_CUT)


def draw_cane(d):
    capsule(d, -46, 94, 34, -46, 16, fill=WHITE)
    d.arc((C + 26, C - 96, C + 96, C - 26), 180, 30, fill=WHITE, width=16)


def draw_dildo(d):
    capsule(d, -68, 68, 62, -62, 30, fill=WHITE)
    circle(d, -66, 74, 20, fill=WHITE)
    circle(d, -48, 92, 20, fill=WHITE)


def draw_rockets(d):
    # Twin missile silhouettes
    for ox in (-36, 36):
        poly(d, [(ox, -96), (ox + 18, -56), (ox + 18, 64), (ox + 30, 88),
                 (ox, 74), (ox - 30, 88), (ox - 18, 64), (ox - 18, -56)], fill=WHITE)


def draw_nitro(d):
    # Nitrous bottle + flame boost
    round_rect(d, -38, -68, 38, 68, 22, fill=WHITE)
    round_rect(d, -16, -98, 16, -68, 6, fill=LIGHT)
    poly(d, [(-24, 72), (24, 72), (0, 126)], fill=LIGHT)
    round_rect(d, -22, -24, 22, 24, 6, fill=DARK_CUT)


def draw_parachute(d):
    d.pieslice((C - 102, C - 98, C + 102, C + 44), 180, 360, fill=WHITE)
    capsule(d, -94, -26, 0, 74, 8, fill=LIGHT)
    capsule(d, 94, -26, 0, 74, 8, fill=LIGHT)
    capsule(d, -34, -26, 0, 74, 8, fill=LIGHT)
    capsule(d, 34, -26, 0, 74, 8, fill=LIGHT)
    circle(d, 0, 84, 16, fill=WHITE)


def draw_check(d):
    capsule(d, -80, 12, -20, 72, 26, fill=WHITE)
    capsule(d, -20, 72, 86, -68, 26, fill=WHITE)


def draw_xmark(d):
    capsule(d, -68, -68, 68, 68, 26, fill=WHITE)
    capsule(d, 68, -68, -68, 68, 26, fill=WHITE)


def draw_back_arrow(d):
    draw_steer_arrow(d, -1)


def main():
    script_dir = os.path.dirname(os.path.abspath(__file__))
    out_dir = os.path.abspath(os.path.join(script_dir, "..", "app", "src", "main", "assets", "touch"))
    os.makedirs(out_dir, exist_ok=True)

    # 1. Special standalone sprites (no dark backing circle)
    circle_base = new_canvas()
    dc = ImageDraw.Draw(circle_base)
    dc.ellipse((C - 216, C - 216, C + 216, C + 216), fill=(12, 15, 18, 95), outline=(240, 243, 246, 200), width=10)
    save_sprite("hud_circle", circle_base, out_dir)

    nub = new_canvas()
    dn = ImageDraw.Draw(nub)
    dn.ellipse((C - 164, C - 164, C + 164, C + 164), fill=(242, 245, 248, 210), outline=(255, 255, 255, 245), width=8)
    dn.ellipse((C - 120, C - 120, C + 120, C + 120), outline=(200, 208, 216, 120), width=6)
    save_sprite("hud_analognub", nub, out_dir)

    sprint_icon = new_canvas()
    draw_sprint_figure(ImageDraw.Draw(sprint_icon))
    save_sprite("sprint", sprint_icon, out_dir)

    swim_icon = new_canvas()
    draw_swim_figure(ImageDraw.Draw(swim_icon))
    save_sprite("hud_swim", swim_icon, out_dir)

    arrow = new_canvas()
    da = ImageDraw.Draw(arrow)
    # Points right (0 radians), rotated in EnterCar widget
    poly(da, [(-60, -76), (116, 0), (-60, 76), (-18, 0)], fill=WHITE, outline=DARK_CUT, width=6)
    save_sprite("hud_arrow", arrow, out_dir)

    ticks = new_canvas()
    dt = ImageDraw.Draw(ticks)
    dt.ellipse((C - 190, C - 190, C + 190, C + 190), outline=(245, 247, 250, 210), width=16)
    save_sprite("hud_ticks", ticks, out_dir)

    # 2. Circular button sprites
    painters = {
        "punch": draw_punch,
        "shoot": draw_shoot,
        "hud_lockon": draw_lockon,
        "hud_crouch": draw_crouch,
        "hud_dive": draw_dive,
        "hud_car": draw_car,
        "hud_bike": draw_bike,
        "hud_bicycle": draw_bicycle,
        "hud_chopper": draw_chopper,
        "hud_plane": draw_plane,
        "hud_boat": draw_boat,
        "hud_monstertruck": draw_monstertruck,
        "hud_train": draw_train,
        "hydraulicCar": draw_hydraulics_car,
        "hud_drop_jetpack": draw_jetpack,
        "accelerate": draw_accelerate,
        "brake": draw_brake,
        "handbrake": draw_handbrake,
        "hud_left": lambda d: draw_steer_arrow(d, -1),
        "hud_right": lambda d: draw_steer_arrow(d, 1),
        "menu_up": lambda d: draw_up_down_arrow(d, -1),
        "menu_down": lambda d: draw_up_down_arrow(d, 1),
        "menu_back": draw_back_arrow,
        "horn": draw_horn,
        "cam-toggle": draw_camera,
        "hud_camera": draw_camera,
        "leftshoot": draw_leftshoot,
        "hud_swapgun": draw_swapgun,
        "hud_plus": draw_plus,
        "hud_minus": draw_minus,
        "hud_knife": draw_knife,
        "hud_bat": draw_bat,
        "hud_katana": draw_katana,
        "hud_chainsaw": draw_chainsaw,
        "hud_nightstick": draw_nightstick,
        "hud_golfclub": draw_golfclub,
        "hud_poolcue": draw_poolcue,
        "shovel": draw_shovel,
        "brassknuckle": draw_brassknuckle,
        "hud_throw": draw_throw,
        "hud_teargas": draw_throw,
        "hud_spraycan": draw_spraycan,
        "hud_extinguisher": draw_extinguisher,
        "hud_detonator": draw_detonator,
        "flamethrower": draw_flamethrower,
        "goggles": draw_goggles,
        "hud_flowers": draw_flowers,
        "hud_cane": draw_cane,
        "hud_dildo1": draw_dildo,
        "hud_dildo2": draw_dildo,
        "hud_rockets": draw_rockets,
        "hud_nitro": draw_nitro,
        "hud_parachute": draw_parachute,
        "Yes": draw_check,
        "hud_check": draw_check,
        "No": draw_xmark,
        "hud_x": draw_xmark,
    }

    for name, fn in painters.items():
        btn = make_button_base()
        fn(ImageDraw.Draw(btn))
        save_sprite(name, btn, out_dir)

    print(f"Generated {len(painters) + 6} touch sprites in {out_dir}")


if __name__ == "__main__":
    main()
