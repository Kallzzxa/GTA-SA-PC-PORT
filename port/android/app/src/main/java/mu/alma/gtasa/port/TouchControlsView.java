package mu.alma.gtasa.port;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LightingColorFilter;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;

import org.libsdl.app.SDLActivity;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * GTA San Andreas Android (CTouchInterface / CWidget) touch overlay.
 *
 * Mirrors the widget set, sprite iconography, contextual visibility, and pad semantics
 * from Almamu/gtasa-android-matching:
 *  - Loads sprites from <gameDir>/touch/<name>.png if provided, falling back to
 *    built-in assets/touch/<name>.png (punch, shoot, hud_lockon, weapon-specific icons,
 *    vehicle-specific enter-car icons + rotating rim arrow, pedals, steer arrows, etc.).
 *  - Sends continuous held flags + analog stick values + monotonic sequence pulses
 *    directly to CPad/CTaskPlayer/CPlayerPed/CCutsceneMgr via JNI.
 */
public class TouchControlsView extends View implements Runnable {

    // Snapshot flags (must match port_android_touch.h)
    private static final int SNAP_IN_VEHICLE          = 1 << 0;
    private static final int SNAP_FRONTEND            = 1 << 1;
    private static final int SNAP_MAP_SCREEN          = 1 << 2;
    private static final int SNAP_CONVERSATION        = 1 << 3;
    private static final int SNAP_IN_GAME             = 1 << 4;
    private static final int SNAP_NEAR_VEHICLE        = 1 << 5;
    private static final int SNAP_CUTSCENE            = 1 << 6;
    private static final int SNAP_SWIMMING            = 1 << 7;
    private static final int SNAP_UNDERWATER          = 1 << 8;
    private static final int SNAP_JETPACK             = 1 << 9;
    private static final int SNAP_TARGETING           = 1 << 10;
    private static final int SNAP_USES_TARGET_BTN     = 1 << 11;
    private static final int SNAP_ZOOM_WEAPON         = 1 << 12;
    private static final int SNAP_CAN_DRIVEBY         = 1 << 13;
    private static final int SNAP_HAS_CAR_GUN         = 1 << 14;
    private static final int SNAP_HAS_AIR_GUN         = 1 << 15;
    private static final int SNAP_HAS_ROCKETS         = 1 << 16;
    private static final int SNAP_HAS_HYDRAULICS      = 1 << 17;
    private static final int SNAP_HAS_NITRO           = 1 << 18;
    private static final int SNAP_IS_BIKE_OR_BMX      = 1 << 19;
    private static final int SNAP_IS_AIRCRAFT_OR_BOAT = 1 << 20;
    private static final int SNAP_PARACHUTING         = 1 << 21;
    private static final int SNAP_CAN_HORN            = 1 << 22;
    private static final int SNAP_IS_DUCKING          = 1 << 23;
    private static final int SNAP_DISABLED            = 1 << 24;
    private static final int SNAP_VEHICLE_PASSENGER   = 1 << 25;

    // Held input bitmask (must match port_android_touch.h)
    private static final int INPUT_ATTACK              = 1 << 0;
    private static final int INPUT_TARGET              = 1 << 1;
    private static final int INPUT_VC_SHOOT            = 1 << 2;
    private static final int INPUT_SPRINT              = 1 << 3;
    private static final int INPUT_ACCELERATE          = 1 << 4;
    private static final int INPUT_BRAKE               = 1 << 5;
    private static final int INPUT_HANDBRAKE           = 1 << 6;
    private static final int INPUT_STEER_LEFT          = 1 << 7;
    private static final int INPUT_STEER_RIGHT         = 1 << 8;
    private static final int INPUT_HORN                = 1 << 9;
    private static final int INPUT_CAR_SHOOT           = 1 << 10;
    private static final int INPUT_AIR_GUN             = 1 << 11;
    private static final int INPUT_SHOOT_LEFT          = 1 << 12;
    private static final int INPUT_SHOOT_RIGHT         = 1 << 13;
    private static final int INPUT_ZOOM_IN             = 1 << 14;
    private static final int INPUT_ZOOM_OUT            = 1 << 15;
    private static final int INPUT_LOOK_BEHIND         = 1 << 16;
    private static final int INPUT_VITAL_STATS         = 1 << 17;
    private static final int INPUT_ENTER_CAR           = 1 << 18;
    private static final int INPUT_NITRO               = 1 << 19;
    private static final int INPUT_CROUCH              = 1 << 20;
    private static final int INPUT_PED_MOVE_ACTIVE     = 1 << 21;
    private static final int INPUT_STEER_ANALOG_ACTIVE = 1 << 22;
    private static final int INPUT_YES                 = 1 << 23;
    private static final int INPUT_NO                  = 1 << 24;
    private static final int INPUT_HYDRAULICS          = 1 << 25;
    private static final int INPUT_ROCKET              = 1 << 26;
    private static final int INPUT_ACTIVE              = 1 << 30;

    // Pulse event IDs (must match port_android_touch.h)
    private static final int PULSE_ATTACK_TAP          = 1;
    private static final int PULSE_ATTACK_DOUBLE_TAP   = 2;
    private static final int PULSE_PED_MOVE_DOUBLE_TAP = 3;
    private static final int PULSE_SPRINT_DOUBLE_TAP   = 4;
    private static final int PULSE_CROUCH_TAP          = 5;
    private static final int PULSE_DIVE_TAP            = 6;
    private static final int PULSE_ENTER_CAR_TAP       = 7;
    private static final int PULSE_ACCEL_DOUBLE_TAP    = 8;
    private static final int PULSE_BRAKE_DOUBLE_TAP    = 9;
    private static final int PULSE_TARGET_TAP          = 10;
    private static final int PULSE_VC_SHOOT_TAP        = 11;
    private static final int PULSE_CAM_TOGGLE_TAP      = 12;
    private static final int PULSE_SKIP_CUTSCENE_TAP   = 13;
    private static final int PULSE_SWAP_WEAPON_LEFT    = 14;
    private static final int PULSE_SWAP_WEAPON_RIGHT   = 15;
    private static final int PULSE_RADIO_NEXT          = 16;
    private static final int PULSE_RADIO_PREV          = 17;
    private static final int PULSE_SHIFT_TARGET_LEFT   = 18;
    private static final int PULSE_SHIFT_TARGET_RIGHT  = 19;
    private static final int PULSE_YES_TAP             = 20;
    private static final int PULSE_NO_TAP              = 21;
    private static final int PULSE_ROCKET_TAP          = 22;
    private static final int PULSE_HYDRAULICS_TAP      = 23;

    // Enter-car icon IDs
    private static final String[] ENTER_CAR_SPRITES = {
            "hud_car",
            "hud_bike",
            "hud_bicycle",
            "hud_chopper",
            "hud_plane",
            "hud_boat",
            "hud_monstertruck",
            "hud_train",
            "hydraulicCar",
            "hud_drop_jetpack",
    };

    // SDL virtual pad constants (used for menu navigation & physical-pad compatibility)
    private static final int PAD_B = 1;
    private static final int PAD_START = 6;
    private static final float STICK_DEAD = 0.22f;
    private static final float MENU_ON = 0.34f;
    private static final float MENU_OFF = 0.22f;
    private static final long DOUBLE_TAP_MS = 330L;

    private static final int FORWARD = 0, BACK = 1, LEFT = 2, RIGHT = 3;
    private static final int[][] MENU_KEYS = {
            {KeyEvent.KEYCODE_DPAD_UP},
            {KeyEvent.KEYCODE_DPAD_DOWN},
            {KeyEvent.KEYCODE_DPAD_LEFT},
            {KeyEvent.KEYCODE_DPAD_RIGHT},
    };

    private enum Role {
        ATTACK,
        ENTER_TARGETING,
        VC_SHOOT,
        SPRINT_SWIM,
        DIVE,
        CROUCH,
        ENTER_CAR,
        CAM_TOGGLE,
        ZOOM_IN,
        ZOOM_OUT,
        PLAYER_INFO,
        ACCELERATE,
        BRAKE,
        HANDBRAKE,
        STEER_LEFT,
        STEER_RIGHT,
        HORN,
        CAR_SHOOT,
        AIR_GUN,
        ROCKET,
        NITRO,
        HYDRAULICS,
        SHOOT_LEFT,
        SHOOT_RIGHT,
        SKIP_CUTSCENE,
        YES,
        NO,
        MENU_OK,
        MENU_BACK,
        MENU_UP,
        MENU_RIGHT,
        MENU_DOWN,
        MENU_LEFT,
        PAUSE,
        CHEATS
    }

    private static final class WidgetButton {
        final Role role;
        final String label;
        final int inputBit;
        final int tapPulse;
        final int doubleTapPulse;
        final int menuKey;
        final float nx, ny, nr;
        final boolean pill;
        final boolean slidingTouch;
        final boolean invisible;
        String spriteName;

        float x, y, r;
        int pointerId = -1;
        boolean pressed;
        long lastDownMs;
        float downX, downY;

        WidgetButton(Role role, String label, String spriteName, int inputBit, int tapPulse, int doubleTapPulse,
                     int menuKey, float nx, float ny, float nr, boolean pill, boolean slidingTouch, boolean invisible) {
            this.role = role;
            this.label = label;
            this.spriteName = spriteName;
            this.inputBit = inputBit;
            this.tapPulse = tapPulse;
            this.doubleTapPulse = doubleTapPulse;
            this.menuKey = menuKey;
            this.nx = nx;
            this.ny = ny;
            this.nr = nr;
            this.pill = pill;
            this.slidingTouch = slidingTouch;
            this.invisible = invisible;
        }
    }

    private final float scale;
    private final float opacity;
    private final float lookSensitivity;
    private final boolean invertLookX;
    private final boolean invertLookY;
    private final float hudScale;
    private final File customTouchDir;
    private final boolean steerAnalogPref;
    private final boolean freeAimPref;
    private final boolean showCrouchButton;

    private final List<WidgetButton> widgets = new ArrayList<WidgetButton>();
    private final Map<String, Bitmap> spriteCache = new HashMap<String, Bitmap>();
    private final Paint spritePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint pressedPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF drawRect = new RectF();
    private final RectF clipRect = new RectF();

    private WidgetButton startWidget;
    private WidgetButton attackWidget;
    private WidgetButton targetWidget;
    private WidgetButton vcShootWidget;
    private WidgetButton sprintWidget;
    private WidgetButton enterCarWidget;
    private WidgetButton playerInfoWidget;

    // Analog stick (left move / analog vehicle steer)
    private float stickX, stickY, stickRadius, knobX, knobY;
    private float stickHomeX, stickHomeY, stickOriginX, stickOriginY;
    private int stickPointer = -1;
    private int stickAxisX, stickAxisY;
    private long lastStickDownMs;
    private final boolean[] directionHeld = new boolean[4];

    // Look region (right half drag + hold-to-look-behind + tap-to-target + swipe-target)
    private float lookLastX, lookLastY, lookAccX, lookAccY;
    private float lookDownX, lookDownY;
    private long lookDownTime;
    private float mouseRemX, mouseRemY;
    private int lookPointer = -1;
    private boolean lookTicking;
    private boolean lookBehindLatched;
    private boolean lookMovedPastSlop;

    // Radio swipe region (top-center in vehicle)
    private int radioPointer = -1;
    private float radioDownX, radioDownY;
    private boolean radioSwiped;

    // Radar tap (top-bottom-left minimap)
    private int tapPointer = -1;
    private float tapDownX, tapDownY;
    private long tapDownTime;

    // Live game snapshot from native
    private final int[] snapInts = new int[4];
    private final float[] snapFloats = new float[3];
    private int snapFlags;
    private int weaponType;
    private int enterCarIcon;
    private boolean enterCarHasArrow;
    private float enterCarAngle;
    private float sprintEnergy = 1.0f;

    // Local targeting latch (for sniper/rocket/camera and Free Aim mode)
    private boolean targetingLatch;

    // Cached state sent to native
    private int lastSentHeld = -1;
    private int lastSentMoveX, lastSentMoveY, lastSentSteerX, lastSentSteerY;
    private long lastAnimRefreshMs;

    private static final String BUILD_TAG = "ANDROID WIDGETS 1.2.0";

    public TouchControlsView(Context context, float scale, float opacity, float lookSensitivity,
                             boolean invertLookX, boolean invertLookY, float hudScale,
                             String gameDir, boolean steerAnalogPref, boolean freeAimPref,
                             boolean showCrouchButton) {
        super(context);
        this.scale = scale;
        this.opacity = opacity;
        this.lookSensitivity = lookSensitivity;
        this.invertLookX = invertLookX;
        this.invertLookY = invertLookY;
        this.hudScale = hudScale > 0f ? hudScale : 1.30f;
        this.customTouchDir = (gameDir != null && !gameDir.isEmpty()) ? new File(gameDir, "touch") : null;
        this.steerAnalogPref = steerAnalogPref;
        this.freeAimPref = freeAimPref;
        this.showCrouchButton = showCrouchButton;

        setClickable(true);
        setFocusable(false);

        // Pale green press tint matching CWidgetButton (153, 204, 153)
        pressedPaint.setColorFilter(new LightingColorFilter(Color.rgb(153, 204, 153), 0));
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

        buildWidgets();
        syncNativeInput();
    }

    private void buildWidgets() {
        // ---- On-foot cluster (matches TouchDefaultPhoneWidescreen proportions) ----
        attackWidget = addWidget(Role.ATTACK, "ATTACK", "punch", INPUT_ATTACK,
                PULSE_ATTACK_TAP, PULSE_ATTACK_DOUBLE_TAP, 0,
                0.910f, 0.785f, 0.088f, false, false, false);
        targetWidget = addWidget(Role.ENTER_TARGETING, "AIM", "hud_lockon", INPUT_TARGET,
                PULSE_TARGET_TAP, 0, 0,
                0.910f, 0.785f, 0.088f, false, false, false);
        vcShootWidget = addWidget(Role.VC_SHOOT, "FIRE", "shoot", INPUT_VC_SHOOT,
                PULSE_VC_SHOOT_TAP, 0, 0,
                0.910f, 0.555f, 0.076f, false, false, false);
        sprintWidget = addWidget(Role.SPRINT_SWIM, "SPRINT", "sprint", INPUT_SPRINT,
                0, PULSE_SPRINT_DOUBLE_TAP, 0,
                0.790f, 0.695f, 0.072f, false, true, false);
        addWidget(Role.DIVE, "DIVE", "hud_dive", 0,
                PULSE_DIVE_TAP, 0, 0,
                0.910f, 0.555f, 0.070f, false, true, false);
        addWidget(Role.CROUCH, "CROUCH", "hud_crouch", INPUT_CROUCH,
                PULSE_CROUCH_TAP, 0, 0,
                0.790f, 0.495f, 0.054f, false, false, false);
        enterCarWidget = addWidget(Role.ENTER_CAR, "ENTER", "hud_car", INPUT_ENTER_CAR,
                PULSE_ENTER_CAR_TAP, 0, 0,
                0.790f, 0.875f, 0.064f, false, false, false);
        addWidget(Role.CAM_TOGGLE, "CAMERA", "cam-toggle", 0,
                PULSE_CAM_TOGGLE_TAP, 0, 0,
                0.950f, 0.415f, 0.048f, false, false, false);
        addWidget(Role.ZOOM_IN, "ZOOM+", "hud_plus", INPUT_ZOOM_IN,
                0, 0, 0,
                0.085f, 0.720f, 0.056f, false, false, false);
        addWidget(Role.ZOOM_OUT, "ZOOM-", "hud_minus", INPUT_ZOOM_OUT,
                0, 0, 0,
                0.195f, 0.720f, 0.056f, false, false, false);
        playerInfoWidget = addWidget(Role.PLAYER_INFO, "WEAPON", null, 0,
                0, 0, 0,
                0.815f, 0.115f, 0.085f, false, false, true);

        // ---- In-vehicle controls ----
        addWidget(Role.ACCELERATE, "GAS", "accelerate", INPUT_ACCELERATE,
                0, PULSE_ACCEL_DOUBLE_TAP, 0,
                0.915f, 0.780f, 0.084f, false, true, false);
        addWidget(Role.BRAKE, "BRAKE", "brake", INPUT_BRAKE,
                0, PULSE_BRAKE_DOUBLE_TAP, 0,
                0.810f, 0.865f, 0.068f, false, true, false);
        addWidget(Role.HANDBRAKE, "HBRAKE", "handbrake", INPUT_HANDBRAKE,
                0, 0, 0,
                0.810f, 0.640f, 0.060f, false, true, false);
        addWidget(Role.STEER_LEFT, "LEFT", "hud_left", INPUT_STEER_LEFT,
                0, 0, 0,
                0.090f, 0.805f, 0.072f, false, true, false);
        addWidget(Role.STEER_RIGHT, "RIGHT", "hud_right", INPUT_STEER_RIGHT,
                0, 0, 0,
                0.220f, 0.805f, 0.072f, false, true, false);
        addWidget(Role.HORN, "HORN", "horn", INPUT_HORN,
                0, 0, 0,
                0.715f, 0.610f, 0.052f, false, false, false);
        addWidget(Role.CAR_SHOOT, "CFIRE", "shoot", INPUT_CAR_SHOOT,
                0, 0, 0,
                0.920f, 0.560f, 0.062f, false, false, false);
        addWidget(Role.AIR_GUN, "AFIRE", "shoot", INPUT_AIR_GUN,
                0, 0, 0,
                0.920f, 0.560f, 0.062f, false, false, false);
        addWidget(Role.ROCKET, "ROCKET", "hud_rockets", INPUT_ROCKET,
                PULSE_ROCKET_TAP, 0, 0,
                0.815f, 0.485f, 0.058f, false, false, false);
        addWidget(Role.NITRO, "NITRO", "hud_nitro", INPUT_NITRO,
                0, 0, 0,
                0.920f, 0.560f, 0.058f, false, false, false);
        addWidget(Role.HYDRAULICS, "HYDR", "hydraulicCar", INPUT_HYDRAULICS,
                PULSE_HYDRAULICS_TAP, 0, 0,
                0.815f, 0.485f, 0.054f, false, false, false);
        addWidget(Role.SHOOT_LEFT, "DB_L", "leftshoot", INPUT_SHOOT_LEFT,
                0, 0, 0,
                0.085f, 0.575f, 0.056f, false, false, false);
        addWidget(Role.SHOOT_RIGHT, "DB_R", "shoot", INPUT_SHOOT_RIGHT,
                0, 0, 0,
                0.215f, 0.575f, 0.056f, false, false, false);

        // ---- Cutscene skip ----
        addWidget(Role.SKIP_CUTSCENE, "SKIP", "hud_right", 0,
                PULSE_SKIP_CUTSCENE_TAP, 0, 0,
                0.925f, 0.870f, 0.058f, false, false, false);

        // ---- Conversation yes/no ----
        addWidget(Role.YES, "YES", "Yes", INPUT_YES,
                PULSE_YES_TAP, 0, 0,
                0.600f, 0.850f, 0.058f, false, false, false);
        addWidget(Role.NO, "NO", "No", INPUT_NO,
                PULSE_NO_TAP, 0, 0,
                0.485f, 0.850f, 0.058f, false, false, false);

        // ---- Menus ----
        addWidget(Role.MENU_OK, "OK", "hud_check", 0, 0, 0, KeyEvent.KEYCODE_ENTER,
                0.925f, 0.800f, 0.070f, false, false, false);
        addWidget(Role.MENU_BACK, "BACK", "menu_back", 0, 0, 0, KeyEvent.KEYCODE_ESCAPE,
                0.820f, 0.865f, 0.060f, false, false, false);
        addWidget(Role.MENU_UP, "UP", "menu_up", 0, 0, 0, KeyEvent.KEYCODE_DPAD_UP,
                0.360f, 0.755f, 0.050f, false, false, false);
        addWidget(Role.MENU_RIGHT, "RIGHT", "hud_right", 0, 0, 0, KeyEvent.KEYCODE_DPAD_RIGHT,
                0.394f, 0.830f, 0.050f, false, false, false);
        addWidget(Role.MENU_DOWN, "DOWN", "menu_down", 0, 0, 0, KeyEvent.KEYCODE_DPAD_DOWN,
                0.360f, 0.905f, 0.050f, false, false, false);
        addWidget(Role.MENU_LEFT, "LEFT", "hud_left", 0, 0, 0, KeyEvent.KEYCODE_DPAD_LEFT,
                0.326f, 0.830f, 0.050f, false, false, false);

        startWidget = addWidget(Role.PAUSE, "PAUSE", null, 0, 0, 0, KeyEvent.KEYCODE_ESCAPE,
                0.500f, 0.065f, 0.032f, true, false, true);
        addWidget(Role.CHEATS, "CHEATS", null, 0, 0, 0, 0,
                0.500f, 0.145f, 0.028f, true, false, false);
    }

    private WidgetButton addWidget(Role role, String label, String sprite, int inputBit,
                                   int tapPulse, int doubleTapPulse, int menuKey,
                                   float nx, float ny, float nr, boolean pill,
                                   boolean slidingTouch, boolean invisible) {
        WidgetButton w = new WidgetButton(role, label, sprite, inputBit, tapPulse, doubleTapPulse,
                menuKey, nx, ny, nr, pill, slidingTouch, invisible);
        widgets.add(w);
        return w;
    }

    private boolean isVisible(WidgetButton w) {
        boolean inVehicle = (snapFlags & SNAP_IN_VEHICLE) != 0;
        boolean frontend = (snapFlags & SNAP_FRONTEND) != 0;
        boolean conversation = (snapFlags & SNAP_CONVERSATION) != 0;
        boolean inGame = (snapFlags & SNAP_IN_GAME) != 0;
        boolean nearVehicle = (snapFlags & SNAP_NEAR_VEHICLE) != 0;
        boolean cutscene = (snapFlags & SNAP_CUTSCENE) != 0;
        boolean swimming = (snapFlags & SNAP_SWIMMING) != 0;
        boolean underwater = (snapFlags & SNAP_UNDERWATER) != 0;
        boolean jetpack = (snapFlags & SNAP_JETPACK) != 0;
        boolean usesTargetBtn = (snapFlags & SNAP_USES_TARGET_BTN) != 0;
        boolean zoomWeapon = (snapFlags & SNAP_ZOOM_WEAPON) != 0;
        boolean canDriveBy = (snapFlags & SNAP_CAN_DRIVEBY) != 0;
        boolean hasCarGun = (snapFlags & SNAP_HAS_CAR_GUN) != 0;
        boolean hasAirGun = (snapFlags & SNAP_HAS_AIR_GUN) != 0;
        boolean hasRockets = (snapFlags & SNAP_HAS_ROCKETS) != 0;
        boolean hasHydraulics = (snapFlags & SNAP_HAS_HYDRAULICS) != 0;
        boolean hasNitro = (snapFlags & SNAP_HAS_NITRO) != 0;
        boolean isBike = (snapFlags & SNAP_IS_BIKE_OR_BMX) != 0;
        boolean isAirOrBoat = (snapFlags & SNAP_IS_AIRCRAFT_OR_BOAT) != 0;
        boolean parachuting = (snapFlags & SNAP_PARACHUTING) != 0;
        boolean canHorn = (snapFlags & SNAP_CAN_HORN) != 0;
        boolean disabled = (snapFlags & SNAP_DISABLED) != 0;
        boolean passenger = (snapFlags & SNAP_VEHICLE_PASSENGER) != 0;

        if (frontend) {
            return w.role == Role.MENU_OK || w.role == Role.MENU_BACK ||
                    w.role == Role.MENU_UP || w.role == Role.MENU_RIGHT ||
                    w.role == Role.MENU_DOWN || w.role == Role.MENU_LEFT;
        }
        if (cutscene) {
            return w.role == Role.SKIP_CUTSCENE;
        }
        if (!inGame || disabled)
            return false;

        if (w.role == Role.YES || w.role == Role.NO)
            return conversation;

        boolean isGun = isGunWeapon(weaponType);
        boolean freeAimGun = freeAimPref && isGun;
        boolean showTargetingSlot = usesTargetBtn || freeAimGun;
        boolean aimingNow = targetingLatch || ((snapFlags & SNAP_TARGETING) != 0 && showTargetingSlot);

        if (!inVehicle) {
            switch (w.role) {
                case ATTACK:
                    return !swimming && !showTargetingSlot;
                case ENTER_TARGETING:
                    return !swimming && showTargetingSlot;
                case VC_SHOOT:
                    return !swimming && showTargetingSlot && aimingNow;
                case SPRINT_SWIM:
                    return !aimingNow && !parachuting;
                case DIVE:
                    return swimming && !underwater;
                case CROUCH:
                    return showCrouchButton && !swimming && !aimingNow && !jetpack && !parachuting;
                case ENTER_CAR:
                    return nearVehicle || jetpack;
                case CAM_TOGGLE:
                    return !aimingNow;
                case ZOOM_IN:
                case ZOOM_OUT:
                    return aimingNow && zoomWeapon;
                case PLAYER_INFO:
                    return true;
                default:
                    return false;
            }
        } else {
            boolean digitalSteer = !steerAnalogPref && !isBike && !isAirOrBoat;
            switch (w.role) {
                case ACCELERATE:
                case BRAKE:
                    return !passenger;
                case HANDBRAKE:
                    return !passenger && !isAirOrBoat;
                case STEER_LEFT:
                case STEER_RIGHT:
                    return !passenger && digitalSteer;
                case ENTER_CAR:
                    return true;
                case HORN:
                    return canHorn;
                case CAR_SHOOT:
                    return hasCarGun;
                case AIR_GUN:
                    return hasAirGun;
                case ROCKET:
                    return hasRockets;
                case NITRO:
                    return !passenger && hasNitro && !hasCarGun && !hasAirGun;
                case HYDRAULICS:
                    return !passenger && hasHydraulics && !hasCarGun;
                case SHOOT_LEFT:
                case SHOOT_RIGHT:
                    return canDriveBy;
                case CAM_TOGGLE:
                    return true;
                case PLAYER_INFO:
                    return true;
                default:
                    return false;
            }
        }
    }

    private boolean useAnalogStickInCurrentContext() {
        boolean frontend = (snapFlags & SNAP_FRONTEND) != 0;
        boolean inGame = (snapFlags & SNAP_IN_GAME) != 0;
        boolean inVehicle = (snapFlags & SNAP_IN_VEHICLE) != 0;
        boolean disabled = (snapFlags & SNAP_DISABLED) != 0;
        if (frontend)
            return true;
        if (!inGame || disabled)
            return false;
        if (!inVehicle)
            return true;
        boolean isBike = (snapFlags & SNAP_IS_BIKE_OR_BMX) != 0;
        boolean isAirOrBoat = (snapFlags & SNAP_IS_AIRCRAFT_OR_BOAT) != 0;
        return steerAnalogPref || isBike || isAirOrBoat;
    }

    private static boolean isGunWeapon(int wt) {
        return (wt >= 22 && wt <= 34) || wt == 38;
    }

    /** Exact weapon -> mobile texture mapping from CWidgetButtonAttack::GetTextureName(). */
    private static String attackTextureForWeapon(int wt) {
        switch (wt) {
            case 1:  return "brassknuckle";
            case 2:  return "hud_golfclub";
            case 3:  return "hud_nightstick";
            case 4:  return "hud_knife";
            case 5:  return "hud_bat";
            case 6:  return "shovel";
            case 7:  return "hud_poolcue";
            case 8:  return "hud_katana";
            case 9:  return "hud_chainsaw";
            case 10:
            case 11: return "hud_dildo1";
            case 12:
            case 13: return "hud_dildo2";
            case 14: return "hud_flowers";
            case 15: return "hud_cane";
            case 16:
            case 18:
            case 39: return "hud_throw";
            case 17: return "hud_teargas";
            case 37: return "flamethrower";
            case 40: return "hud_detonator";
            case 41: return "hud_spraycan";
            case 42: return "hud_extinguisher";
            case 44:
            case 45: return "goggles";
            case 0:
            case 46: return "punch";
            default: return "shoot";
        }
    }

    private Bitmap getSprite(String name) {
        if (name == null)
            return null;
        Bitmap cached = spriteCache.get(name);
        if (cached != null)
            return cached;
        Bitmap bmp = null;
        if (customTouchDir != null) {
            File ext = new File(customTouchDir, name + ".png");
            if (ext.isFile()) {
                try (InputStream in = new FileInputStream(ext)) {
                    bmp = BitmapFactory.decodeStream(in);
                } catch (Exception ignored) {
                }
            }
        }
        if (bmp == null) {
            try (InputStream in = getContext().getAssets().open("touch/" + name + ".png")) {
                bmp = BitmapFactory.decodeStream(in);
            } catch (Exception ignored) {
            }
        }
        if (bmp != null)
            spriteCache.put(name, bmp);
        return bmp;
    }

    // ---- Snapshot & native input sync ------------------------------------

    public void refreshFromGameSnapshot() {
        nativeGetTouchSnapshot(snapInts, snapFloats);
        int newFlags = snapInts[0];
        boolean prevMenu = (snapFlags & SNAP_FRONTEND) != 0;
        boolean newMenu = (newFlags & SNAP_FRONTEND) != 0;
        if (newMenu != prevMenu && newMenu)
            releaseAll();

        snapFlags = newFlags;
        weaponType = snapInts[1];
        enterCarIcon = snapInts[2];
        enterCarHasArrow = snapInts[3] != 0;
        enterCarAngle = snapFloats[0];
        sprintEnergy = snapFloats[1];

        // Update contextual sprite names matching gtasa-android-matching
        if (attackWidget != null)
            attackWidget.spriteName = attackTextureForWeapon(weaponType);
        if (vcShootWidget != null)
            vcShootWidget.spriteName = (weaponType == 43 /* CAMERA */) ? "hud_camera" : "shoot";
        if (sprintWidget != null)
            sprintWidget.spriteName = (snapFlags & SNAP_SWIMMING) != 0 ? "hud_swim" : "sprint";
        if (enterCarWidget != null && enterCarIcon >= 0 && enterCarIcon < ENTER_CAR_SPRITES.length)
            enterCarWidget.spriteName = ENTER_CAR_SPRITES[enterCarIcon];

        boolean inVehicle = (snapFlags & SNAP_IN_VEHICLE) != 0;
        boolean inGame = (snapFlags & SNAP_IN_GAME) != 0;
        boolean usesTargetBtn = (snapFlags & SNAP_USES_TARGET_BTN) != 0;
        boolean showTargetSlot = usesTargetBtn || (freeAimPref && isGunWeapon(weaponType));
        if (targetingLatch && (!inGame || inVehicle || newMenu || !showTargetSlot))
            setTargetingLatch(false);

        for (WidgetButton w : widgets) {
            if (w.pressed && !isVisible(w)) {
                releaseWidget(w);
                w.pointerId = -1;
            }
        }
        if (!inGame && !newMenu) {
            releaseStick();
            releaseLook();
        }
        syncNativeInput();
        invalidate();
    }

    private void setTargetingLatch(boolean on) {
        if (targetingLatch == on)
            return;
        targetingLatch = on;
        if (targetWidget != null)
            targetWidget.pressed = on;
        if (!on && vcShootWidget != null && vcShootWidget.pressed) {
            releaseWidget(vcShootWidget);
            vcShootWidget.pointerId = -1;
        }
        syncNativeInput();
    }

    private void syncNativeInput() {
        boolean inVehicle = (snapFlags & SNAP_IN_VEHICLE) != 0;
        boolean frontend = (snapFlags & SNAP_FRONTEND) != 0;
        boolean inGame = (snapFlags & SNAP_IN_GAME) != 0;

        int held = INPUT_ACTIVE;
        for (WidgetButton w : widgets) {
            if (w.pressed && w.inputBit != 0)
                held |= w.inputBit;
        }
        if (targetingLatch)
            held |= INPUT_TARGET;
        if (lookBehindLatched)
            held |= INPUT_LOOK_BEHIND;
        if (playerInfoWidget != null && playerInfoWidget.pressed &&
                SystemClock.uptimeMillis() - playerInfoWidget.lastDownMs > 550L)
            held |= INPUT_VITAL_STATS;

        int moveX = 0, moveY = 0, steerX = 0, steerY = 0;
        if (stickPointer != -1 && inGame && !frontend) {
            if (!inVehicle) {
                held |= INPUT_PED_MOVE_ACTIVE;
                moveX = stickAxisX;
                moveY = stickAxisY;
            } else if (useAnalogStickInCurrentContext()) {
                held |= INPUT_STEER_ANALOG_ACTIVE;
                steerX = stickAxisX;
                steerY = stickAxisY;
            }
        }

        int aimMode = freeAimPref ? 1 : 0;
        int steerMode = steerAnalogPref ? 1 : 0;
        if (held != lastSentHeld || moveX != lastSentMoveX || moveY != lastSentMoveY ||
                steerX != lastSentSteerX || steerY != lastSentSteerY) {
            lastSentHeld = held;
            lastSentMoveX = moveX;
            lastSentMoveY = moveY;
            lastSentSteerX = steerX;
            lastSentSteerY = steerY;
            nativeSetTouchState(held, moveX, moveY, steerX, steerY, aimMode, steerMode);
        }
    }

    // ---- Layout & radar bounds -------------------------------------------

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float unit = Math.min(w, h);

        stickRadius = unit * 0.145f * scale;
        stickHomeX = w * 0.165f;
        stickHomeY = h * 0.725f;
        if (stickPointer == -1) {
            stickX = stickHomeX;
            stickY = stickHomeY;
            knobX = stickX;
            knobY = stickY;
        }

        for (WidgetButton b : widgets) {
            b.x = w * b.nx;
            b.y = h * b.ny;
            b.r = unit * b.nr * scale;
        }
    }

    private boolean onRadar(float x, float y) {
        float factor = hudScale / 1.30f;
        float multX = getWidth() / 640f * factor;
        float multY = getHeight() / 448f * factor;
        float cx = (40f + 47f) * multX;
        float cy = getHeight() - (104f - 38f) * multY;
        float dx = (x - cx) / (47f * multX);
        float dy = (y - cy) / (38f * multY);
        return dx * dx + dy * dy <= 1f;
    }

    private void tapStart() {
        if (startWidget == null || startWidget.pressed)
            return;
        pressWidget(startWidget);
        postDelayed(new Runnable() {
            @Override
            public void run() {
                if (startWidget.pointerId == -1)
                    releaseWidget(startWidget);
            }
        }, 150);
    }

    @Override
    protected void onDetachedFromWindow() {
        releaseAll();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        if (visibility != VISIBLE)
            releaseAll();
        super.onWindowVisibilityChanged(visibility);
    }

    // ---- Drawing ---------------------------------------------------------

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        // Pull latest snapshot for smooth sprint bar / vehicle arrow updates
        boolean inGame = (snapFlags & SNAP_IN_GAME) != 0;
        if (inGame) {
            nativeGetTouchSnapshot(snapInts, snapFloats);
            snapFlags = snapInts[0];
            weaponType = snapInts[1];
            enterCarIcon = snapInts[2];
            enterCarHasArrow = snapInts[3] != 0;
            enterCarAngle = snapFloats[0];
            sprintEnergy = snapFloats[1];
            if (attackWidget != null)
                attackWidget.spriteName = attackTextureForWeapon(weaponType);
            if (sprintWidget != null)
                sprintWidget.spriteName = (snapFlags & SNAP_SWIMMING) != 0 ? "hud_swim" : "sprint";
            if (enterCarWidget != null && enterCarIcon >= 0 && enterCarIcon < ENTER_CAR_SPRITES.length)
                enterCarWidget.spriteName = ENTER_CAR_SPRITES[enterCarIcon];
        }

        int a = (int) (Math.max(opacity, 0.80f) * 255f);
        boolean frontend = (snapFlags & SNAP_FRONTEND) != 0;
        boolean mapScreen = (snapFlags & SNAP_MAP_SCREEN) != 0;

        // Analog stick (CWidgetRegionMove / CWidgetRegionSteer: visible only while touched)
        if (stickPointer != -1 && useAnalogStickInCurrentContext())
            drawAnalogStick(canvas, a);

        // Hold-to-look-behind ring (CHoldEffect)
        if (lookPointer != -1 && inGame && !frontend && !lookMovedPastSlop) {
            long heldMs = SystemClock.uptimeMillis() - lookDownTime;
            if (heldMs > 125L && !lookBehindLatched) {
                float progress = Math.min(1f, (heldMs - 125L) / 375f);
                Bitmap ticks = getSprite("hud_ticks");
                float rr = Math.min(getWidth(), getHeight()) * 0.055f;
                drawRect.set(lookDownX - rr, lookDownY - rr, lookDownX + rr, lookDownY + rr);
                if (ticks != null) {
                    spritePaint.setAlpha((int) (a * (0.25f + 0.65f * progress)));
                    canvas.drawBitmap(ticks, null, drawRect, spritePaint);
                }
            }
        }

        for (WidgetButton w : widgets) {
            if (w.invisible || !isVisible(w))
                continue;

            if (w.role == Role.SPRINT_SWIM) {
                drawSprintWidget(canvas, w, a);
                continue;
            }

            if (frontend && mapScreen && w.role == Role.MENU_BACK) {
                drawPillButton(canvas, w, "MARK", a);
                continue;
            }

            Bitmap bmp = getSprite(w.spriteName);
            if (bmp != null) {
                Paint p = w.pressed ? pressedPaint : spritePaint;
                p.setAlpha(a);
                drawRect.set(w.x - w.r, w.y - w.r, w.x + w.r, w.y + w.r);
                canvas.drawBitmap(bmp, null, drawRect, p);
            } else {
                drawPillButton(canvas, w, w.label, a);
            }

            // CWidgetButtonEnterCar rim arrow pointing toward nearest car door
            if (w.role == Role.ENTER_CAR && (snapFlags & SNAP_IN_VEHICLE) == 0 && enterCarHasArrow) {
                Bitmap arrow = getSprite("hud_arrow");
                if (arrow != null) {
                    float dist = w.r * 1.02f;
                    float ax = w.x + (float) Math.cos(enterCarAngle) * dist;
                    float ay = w.y + (float) Math.sin(enterCarAngle) * dist;
                    float ar = w.r * 0.24f;
                    canvas.save();
                    canvas.translate(ax, ay);
                    canvas.rotate((float) Math.toDegrees(enterCarAngle));
                    drawRect.set(-ar, -ar, ar, ar);
                    spritePaint.setAlpha(a);
                    canvas.drawBitmap(arrow, null, drawRect, spritePaint);
                    canvas.restore();
                }
            }
        }

        if (inGame && !frontend) {
            labelPaint.setTextAlign(Paint.Align.LEFT);
            labelPaint.setTextSize(Math.max(15f, getWidth() * 0.018f));
            labelPaint.setColor(Color.argb((int) (a * 0.55f), 156, 204, 101));
            canvas.drawText(BUILD_TAG, getWidth() * 0.022f, getHeight() * 0.985f, labelPaint);
            labelPaint.setTextAlign(Paint.Align.CENTER);

            // Keep animating smoothly while sprint stamina recovers or near a vehicle
            long now = SystemClock.uptimeMillis();
            if ((sprintEnergy < 0.999f || (snapFlags & SNAP_NEAR_VEHICLE) != 0) && now - lastAnimRefreshMs >= 50L) {
                lastAnimRefreshMs = now;
                postInvalidateDelayed(50L);
            }
        }
    }

    private void drawAnalogStick(Canvas canvas, int a) {
        Bitmap base = getSprite("hud_circle");
        Bitmap nub = getSprite("hud_analognub");
        float bgR = stickRadius;
        float nubR = stickRadius * 0.36f;
        if (base != null) {
            spritePaint.setAlpha((int) (a * 0.85f));
            drawRect.set(stickX - bgR, stickY - bgR, stickX + bgR, stickY + bgR);
            canvas.drawBitmap(base, null, drawRect, spritePaint);
        } else {
            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(Color.argb((int) (a * 0.26f), 10, 12, 14));
            canvas.drawCircle(stickX, stickY, bgR, fillPaint);
            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setStrokeWidth(Math.max(2f, bgR * 0.045f));
            borderPaint.setColor(Color.argb((int) (a * 0.65f), 235, 238, 240));
            canvas.drawCircle(stickX, stickY, bgR, borderPaint);
        }
        if (nub != null) {
            spritePaint.setAlpha((int) (a * 0.92f));
            drawRect.set(knobX - nubR, knobY - nubR, knobX + nubR, knobY + nubR);
            canvas.drawBitmap(nub, null, drawRect, spritePaint);
        } else {
            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(Color.argb((int) (a * 0.72f), 240, 243, 245));
            canvas.drawCircle(knobX, knobY, nubR, fillPaint);
        }
    }

    /** CWidgetButtonSprint / CWidgetButtonSwim: hud_circle backing + sprint/swim stamina split gauge. */
    private void drawSprintWidget(Canvas canvas, WidgetButton w, int a) {
        Bitmap base = getSprite("hud_circle");
        drawRect.set(w.x - w.r, w.y - w.r, w.x + w.r, w.y + w.r);
        if (base != null) {
            Paint bp = w.pressed ? pressedPaint : spritePaint;
            bp.setAlpha(a);
            canvas.drawBitmap(base, null, drawRect, bp);
        }
        Bitmap icon = getSprite(w.spriteName);
        if (icon != null) {
            float ir = w.r * 0.76f;
            clipRect.set(w.x - ir, w.y - ir, w.x + ir, w.y + ir);
            float level = Math.max(0f, Math.min(1f, sprintEnergy));
            float splitY = clipRect.bottom - clipRect.height() * level;

            // Remaining stamina (bottom) in pale green when active, full white when full
            canvas.save();
            canvas.clipRect(clipRect.left, clipRect.top, clipRect.right, splitY);
            spritePaint.setAlpha(a);
            canvas.drawBitmap(icon, null, clipRect, spritePaint);
            canvas.restore();

            canvas.save();
            canvas.clipRect(clipRect.left, splitY, clipRect.right, clipRect.bottom);
            Paint fillP = (w.pressed || level < 0.99f) ? pressedPaint : spritePaint;
            fillP.setAlpha(a);
            canvas.drawBitmap(icon, null, clipRect, fillP);
            canvas.restore();
        }
    }

    private void drawPillButton(Canvas canvas, WidgetButton w, String text, int a) {
        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(Color.argb((int) (a * (w.pressed ? 0.78f : 0.52f)), 12, 14, 16));
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(Math.max(3f, w.r * 0.075f));
        borderPaint.setColor(Color.argb(w.pressed ? a : (int) (a * 0.80f), 243, 245, 246));
        if (w.pill) {
            float hw = w.r * 1.45f;
            drawRect.set(w.x - hw, w.y - w.r, w.x + hw, w.y + w.r);
            canvas.drawRoundRect(drawRect, w.r, w.r, fillPaint);
            canvas.drawRoundRect(drawRect, w.r, w.r, borderPaint);
        } else {
            canvas.drawCircle(w.x, w.y, w.r, fillPaint);
            canvas.drawCircle(w.x, w.y, w.r, borderPaint);
        }
        float maxW = w.pill ? w.r * 2.55f : w.r * 1.55f;
        float textSize = Math.min(w.r * 0.95f, maxW / (0.60f * Math.max(1, text.length())));
        textSize = Math.max(w.r * 0.40f, textSize);
        labelPaint.setTextSize(textSize);
        labelPaint.setColor(Color.argb(a, 245, 247, 248));
        Paint.FontMetrics fm = labelPaint.getFontMetrics();
        canvas.drawText(text, w.x, w.y - (fm.ascent + fm.descent) * 0.5f, labelPaint);
    }

    // ---- Touch handling --------------------------------------------------

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                releaseAll();
                pointerDown(event, event.getActionIndex());
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                pointerDown(event, event.getActionIndex());
                break;
            case MotionEvent.ACTION_MOVE:
                pointerMove(event);
                releaseLostPointers(event);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                pointerUp(event, event.getActionIndex());
                break;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_OUTSIDE:
                releaseAll();
                break;
            default:
                break;
        }
        syncNativeInput();
        invalidate();
        return true;
    }

    private WidgetButton hitTestWidget(float x, float y) {
        WidgetButton bestW = null;
        float bestDist = Float.MAX_VALUE;
        for (WidgetButton w : widgets) {
            if (!isVisible(w))
                continue;
            float d = hitDistance(w, x, y);
            if (d <= 1.15f && d < bestDist) {
                bestW = w;
                bestDist = d;
            }
        }
        return bestW;
    }

    private void pointerDown(MotionEvent event, int index) {
        int id = event.getPointerId(index);
        float x = event.getX(index);
        float y = event.getY(index);

        WidgetButton hit = hitTestWidget(x, y);
        if (hit != null) {
            if (hit.pointerId == -1) {
                hit.downX = x;
                hit.downY = y;
                pressWidget(hit);
                hit.pointerId = id;
            }
            return;
        }

        boolean frontend = (snapFlags & SNAP_FRONTEND) != 0;
        boolean inGame = (snapFlags & SNAP_IN_GAME) != 0;
        boolean inVehicle = (snapFlags & SNAP_IN_VEHICLE) != 0;

        // Top-center radio swipe zone in vehicle (WIDGET_SWIPE_RADIO)
        if (inGame && !frontend && inVehicle && radioPointer == -1 &&
                x >= getWidth() * 0.28f && x <= getWidth() * 0.72f && y <= getHeight() * 0.24f) {
            radioPointer = id;
            radioDownX = x;
            radioDownY = y;
            radioSwiped = false;
            return;
        }

        // Left side: analog stick + radar tap
        if ((inGame || frontend) && x < getWidth() * 0.45f) {
            if (inGame && !frontend && onRadar(x, y)) {
                tapPointer = id;
                tapDownX = x;
                tapDownY = y;
                tapDownTime = event.getEventTime();
            }
            if (stickPointer == -1 && useAnalogStickInCurrentContext()) {
                long now = SystemClock.uptimeMillis();
                if (inGame && !frontend && !inVehicle && lastStickDownMs != 0 &&
                        now - lastStickDownMs <= DOUBLE_TAP_MS) {
                    lastStickDownMs = 0L;
                    nativeTouchPulse(PULSE_PED_MOVE_DOUBLE_TAP);
                } else {
                    lastStickDownMs = now;
                }
                stickPointer = id;
                stickX = Math.max(stickRadius * 0.7f,
                        Math.min(x, getWidth() * 0.45f - stickRadius * 0.3f));
                stickY = Math.max(stickRadius * 0.7f,
                        Math.min(y, getHeight() - stickRadius * 0.7f));
                stickOriginX = stickX;
                stickOriginY = stickY;
                knobX = stickX;
                knobY = stickY;
                for (int d = 0; d < 4; d++)
                    setMenuDirection(d, false);
            }
            return;
        }

        // Right side: look region (camera drag, hold look-behind, tap-to-target, swipe-target)
        if (inGame && !frontend && lookPointer == -1) {
            lookPointer = id;
            beginLook(x, y, event.getEventTime());
        }
    }

    private float tapSlop() {
        return Math.min(getWidth(), getHeight()) * 0.035f;
    }

    private float swipeSlop() {
        return getWidth() * 0.035f;
    }

    private static float hitDistance(WidgetButton w, float x, float y) {
        float dx = x - w.x;
        float dy = y - w.y;
        if (w.pill) {
            float halfW = w.r * 1.45f;
            return Math.max(Math.abs(dx) / halfW, Math.abs(dy) / w.r);
        }
        return (float) Math.hypot(dx, dy) / w.r;
    }

    private void pointerMove(MotionEvent event) {
        for (int i = 0; i < event.getPointerCount(); i++) {
            int id = event.getPointerId(i);
            float x = event.getX(i);
            float y = event.getY(i);

            if (id == stickPointer) {
                updateStick(x, y);
                if (id == tapPointer && Math.hypot(x - tapDownX, y - tapDownY) > tapSlop())
                    tapPointer = -1;
                continue;
            }
            if (id == lookPointer) {
                updateLook(x, y);
                continue;
            }
            if (id == radioPointer) {
                float dx = x - radioDownX;
                if (!radioSwiped && Math.abs(dx) > swipeSlop()) {
                    radioSwiped = true;
                    nativeTouchPulse(dx > 0f ? PULSE_RADIO_NEXT : PULSE_RADIO_PREV);
                }
                continue;
            }

            // Sliding touch transfer (WIDGET_FLAG_ALLLOW_SLIDING_TOUCH: gas/brake/handbrake, steer L/R)
            WidgetButton current = null;
            for (WidgetButton w : widgets) {
                if (w.pointerId == id) {
                    current = w;
                    break;
                }
            }
            if (current != null && current.slidingTouch) {
                if (hitDistance(current, x, y) > 1.25f) {
                    WidgetButton next = hitTestWidget(x, y);
                    if (next != null && next != current && next.slidingTouch && next.pointerId == -1) {
                        releaseWidget(current);
                        current.pointerId = -1;
                        next.downX = x;
                        next.downY = y;
                        pressWidget(next);
                        next.pointerId = id;
                    }
                }
            }
        }
    }

    private void pointerUp(MotionEvent event, int index) {
        int id = event.getPointerId(index);
        float x = event.getX(index);
        float y = event.getY(index);

        for (WidgetButton w : widgets) {
            if (w.pointerId == id) {
                if (w.role == Role.PLAYER_INFO) {
                    long heldMs = SystemClock.uptimeMillis() - w.lastDownMs;
                    if (heldMs < 550L) {
                        float dx = x - w.downX;
                        if (Math.abs(dx) > swipeSlop() * 0.6f)
                            nativeTouchPulse(dx < 0f ? PULSE_SWAP_WEAPON_LEFT : PULSE_SWAP_WEAPON_RIGHT);
                        else
                            nativeTouchPulse(PULSE_SWAP_WEAPON_RIGHT);
                    }
                }
                releaseWidget(w);
                w.pointerId = -1;
            }
        }

        if (id == tapPointer) {
            tapPointer = -1;
            boolean inGame = (snapFlags & SNAP_IN_GAME) != 0;
            boolean frontend = (snapFlags & SNAP_FRONTEND) != 0;
            if (event.getEventTime() - tapDownTime < 350 &&
                    Math.hypot(x - tapDownX, y - tapDownY) <= tapSlop() &&
                    inGame && !frontend && onRadar(x, y)) {
                tapStart();
            }
        }
        if (id == radioPointer)
            radioPointer = -1;
        if (id == stickPointer)
            releaseStick();
        if (id == lookPointer)
            releaseLookOnUp(x, y, event.getEventTime());
    }

    private void releaseLostPointers(MotionEvent event) {
        for (WidgetButton w : widgets) {
            if (w.pointerId != -1 && event.findPointerIndex(w.pointerId) == -1) {
                releaseWidget(w);
                w.pointerId = -1;
            }
        }
        if (radioPointer != -1 && event.findPointerIndex(radioPointer) == -1)
            radioPointer = -1;
        if (stickPointer != -1 && event.findPointerIndex(stickPointer) == -1)
            releaseStick();
        if (lookPointer != -1 && event.findPointerIndex(lookPointer) == -1)
            releaseLook();
    }

    private void pressWidget(WidgetButton w) {
        if (w.role == Role.ENTER_TARGETING) {
            setTargetingLatch(!targetingLatch);
            nativeTouchPulse(PULSE_TARGET_TAP);
            return;
        }
        w.pressed = true;
        long now = SystemClock.uptimeMillis();
        boolean isDoubleTap = (w.lastDownMs != 0L && now - w.lastDownMs <= DOUBLE_TAP_MS);
        w.lastDownMs = isDoubleTap ? 0L : now;

        if (isDoubleTap && w.doubleTapPulse != 0)
            nativeTouchPulse(w.doubleTapPulse);
        if (w.tapPulse != 0)
            nativeTouchPulse(w.tapPulse);

        boolean frontend = (snapFlags & SNAP_FRONTEND) != 0;
        boolean mapScreen = (snapFlags & SNAP_MAP_SCREEN) != 0;
        if (w.role == Role.CHEATS) {
            showCheats();
        } else if (w.role == Role.PAUSE) {
            SDLActivity.onNativeKeyDown(KeyEvent.KEYCODE_ESCAPE);
        } else if (frontend) {
            if (mapScreen && w.role == Role.MENU_BACK)
                nativePadButton(PAD_B, true);
            else if (w.menuKey != 0)
                SDLActivity.onNativeKeyDown(w.menuKey);
        }
    }

    private void releaseWidget(WidgetButton w) {
        if (w.role == Role.ENTER_TARGETING && targetingLatch)
            return;
        if (!w.pressed)
            return;
        boolean frontend = (snapFlags & SNAP_FRONTEND) != 0;
        boolean mapScreen = (snapFlags & SNAP_MAP_SCREEN) != 0;
        if (w.role == Role.PAUSE) {
            SDLActivity.onNativeKeyUp(KeyEvent.KEYCODE_ESCAPE);
        } else if (frontend) {
            if (mapScreen && w.role == Role.MENU_BACK)
                nativePadButton(PAD_B, false);
            else if (w.menuKey != 0)
                SDLActivity.onNativeKeyUp(w.menuKey);
        }
        w.pressed = false;
    }

    private void releaseStick() {
        stickPointer = -1;
        stickX = stickHomeX;
        stickY = stickHomeY;
        knobX = stickX;
        knobY = stickY;
        stickAxisX = 0;
        stickAxisY = 0;
        for (int d = 0; d < 4; d++)
            setMenuDirection(d, false);
    }

    private void updateStick(float x, float y) {
        float dx = (x - stickOriginX) / stickRadius;
        float dy = (y - stickOriginY) / stickRadius;
        float length = (float) Math.hypot(dx, dy);

        float shownX = dx, shownY = dy;
        if (length > 1f) {
            shownX /= length;
            shownY /= length;
            length = 1f;
        }
        knobX = stickX + shownX * stickRadius * 0.62f;
        knobY = stickY + shownY * stickRadius * 0.62f;

        if ((snapFlags & SNAP_FRONTEND) != 0) {
            updateMenuDirection(FORWARD, -dy);
            updateMenuDirection(BACK, dy);
            updateMenuDirection(LEFT, -dx);
            updateMenuDirection(RIGHT, dx);
            return;
        }

        if (length < STICK_DEAD) {
            stickAxisX = 0;
            stickAxisY = 0;
            return;
        }
        stickAxisX = Math.max(-128, Math.min(128, Math.round(shownX * 128f)));
        stickAxisY = Math.max(-128, Math.min(128, Math.round(shownY * 128f)));
    }

    private void beginLook(float x, float y, long eventTime) {
        lookLastX = x;
        lookLastY = y;
        lookDownX = x;
        lookDownY = y;
        lookDownTime = eventTime;
        lookAccX = lookAccY = 0f;
        mouseRemX = mouseRemY = 0f;
        lookBehindLatched = false;
        lookMovedPastSlop = false;
        if (!lookTicking) {
            lookTicking = true;
            postOnAnimation(this);
        }
    }

    private void updateLook(float x, float y) {
        float dx = x - lookLastX;
        float dy = y - lookLastY;
        lookLastX = x;
        lookLastY = y;
        if (!lookMovedPastSlop && Math.hypot(x - lookDownX, y - lookDownY) > tapSlop())
            lookMovedPastSlop = true;
        if (invertLookX)
            dx = -dx;
        if (invertLookY)
            dy = -dy;
        if (!lookBehindLatched) {
            lookAccX += dx;
            lookAccY += dy;
        }
    }

    private void releaseLookOnUp(float x, float y, long eventTime) {
        boolean inGame = (snapFlags & SNAP_IN_GAME) != 0;
        boolean frontend = (snapFlags & SNAP_FRONTEND) != 0;
        boolean inVehicle = (snapFlags & SNAP_IN_VEHICLE) != 0;
        boolean targeting = (snapFlags & SNAP_TARGETING) != 0;

        if (inGame && !frontend && !inVehicle) {
            float dx = x - lookDownX;
            float dy = y - lookDownY;
            long dt = eventTime - lookDownTime;
            if (!lookMovedPastSlop && dt < 300L && isGunWeapon(weaponType)) {
                nativeTouchTapToTarget(x / Math.max(1f, getWidth()), y / Math.max(1f, getHeight()));
            } else if (targeting && dt < 350L && Math.abs(dx) > swipeSlop() && Math.abs(dx) > Math.abs(dy) * 1.5f) {
                nativeTouchPulse(dx < 0f ? PULSE_SHIFT_TARGET_LEFT : PULSE_SHIFT_TARGET_RIGHT);
            }
        }
        releaseLook();
    }

    private void releaseLook() {
        lookBehindLatched = false;
        if (lookPointer == -1 && lookAccX == 0f && lookAccY == 0f)
            return;
        lookPointer = -1;
        lookTicking = false;
        removeCallbacks(this);
        if (lookAccX != 0f || lookAccY != 0f)
            sendLookMouse(lookAccX, lookAccY);
        lookAccX = lookAccY = 0f;
    }

    @Override
    public void run() {
        if (lookPointer == -1) {
            lookTicking = false;
            return;
        }
        // Hold still > 500ms activates look-behind (CWidgetRegionLook)
        if (!lookMovedPastSlop && !lookBehindLatched &&
                (snapFlags & SNAP_IN_GAME) != 0 && (snapFlags & SNAP_FRONTEND) == 0 &&
                (snapFlags & SNAP_TARGETING) == 0 &&
                SystemClock.uptimeMillis() - lookDownTime >= 500L) {
            lookBehindLatched = true;
            syncNativeInput();
            invalidate();
        }
        sendLookMouse(lookAccX, lookAccY);
        lookAccX = lookAccY = 0f;
        postOnAnimation(this);
    }

    private void sendLookMouse(float dx, float dy) {
        dy = -dy;
        dx *= lookSensitivity;
        dy *= lookSensitivity;
        dx += mouseRemX;
        dy += mouseRemY;
        int ix = (int) dx;
        int iy = (int) dy;
        mouseRemX = dx - ix;
        mouseRemY = dy - iy;
        if (ix != 0 || iy != 0)
            SDLActivity.onNativeMouse(0, 2 /* ACTION_MOVE */, ix, iy, true);
    }

    private void updateMenuDirection(int direction, float amount) {
        float threshold = directionHeld[direction] ? MENU_OFF : MENU_ON;
        setMenuDirection(direction, amount > threshold);
    }

    private void setMenuDirection(int direction, boolean on) {
        if (directionHeld[direction] == on)
            return;
        directionHeld[direction] = on;
        for (int key : MENU_KEYS[direction]) {
            if (on)
                SDLActivity.onNativeKeyDown(key);
            else
                SDLActivity.onNativeKeyUp(key);
        }
    }

    public void releaseAll() {
        if (targetingLatch)
            setTargetingLatch(false);
        for (WidgetButton w : widgets) {
            if (w.pointerId != -1 || w.pressed) {
                releaseWidget(w);
                w.pointerId = -1;
            }
        }
        releaseStick();
        releaseLook();
        radioPointer = -1;
        tapPointer = -1;
        for (int d = 0; d < 4; d++)
            setMenuDirection(d, false);
        syncNativeInput();
        invalidate();
    }

    // ---- Cheats dialog ---------------------------------------------------

    private static final String[] CHEAT_GROUPS = {
            "Vehicles", "Weapons & health", "Money, stats & wanted",
            "Player", "World & weather", "People & cars",
    };

    private static final String[][] CHEATS = {
            {"Rhino tank", "TIMETOKICKASS", "0"},
            {"Hotring Racer", "OLDSPEEDDEMON", "0"},
            {"Bloodring Banger", "NOTFORPUBLICROADS", "0"},
            {"Rancher", "JUSTTRYANDSTOPME", "0"},
            {"Hearse", "WHERESTHEFUNERAL", "0"},
            {"Lovefist limo", "CELEBRITYSTATUS", "0"},
            {"Trashmaster", "TRUEGRIME", "0"},
            {"Golf cart", "18HOLES", "0"},
            {"Hydra", "JUMPJET", "0"},
            {"Vortex", "IWANTTOHOVER", "0"},
            {"Hunter", "OHDUDE", "0"},
            {"Quad", "FOURWHEELFUN", "0"},
            {"Tanker", "HITTHEROADJACK", "0"},
            {"Dozer", "ITSALLBULL", "0"},
            {"Stunt plane", "FLYINGTOSTUNT", "0"},
            {"Monster truck", "MONSTERMASH", "0"},
            {"Weapons set 1", "THUGSARMOURY", "1"},
            {"Weapons set 2", "PROFESSIONALSKIT", "1"},
            {"Weapons set 3", "NUTTERSTOYS", "1"},
            {"Suicide", "GOODBYECRUELWORLD", "1"},
            {"Bulletproof CJ", "NOONECANHURTME", "1"},
            {"Super punch", "STINGLIKEABEE", "1"},
            {"Adrenaline", "TAKEACHILLPILL", "1"},
            {"Infinite ammo", "FULLCLIP", "1"},
            {"Money, health & armour", "INEEDSOMEHELP", "2"},
            {"Raise wanted level", "TURNUPTHEHEAT", "2"},
            {"Lower wanted level", "TURNDOWNTHEHEAT", "2"},
            {"Make CJ fat", "WHOATEALLTHEPIES", "2"},
            {"Max muscle", "BUFFMEUP", "2"},
            {"Min muscle & fat", "LEANANDMEAN", "2"},
            {"No wanted level", "IDOASIPLEASE", "2"},
            {"Six-star wanted level", "BRINGITON", "2"},
            {"No hunger", "IAMNEVERHUNGRY", "2"},
            {"Max respect", "WORSHIPME", "2"},
            {"Max sex appeal", "HELLOLADIES", "2"},
            {"Max stamina", "ICANGOALLNIGHT", "2"},
            {"Max weapon skills", "PROFESSIONALKILLER", "2"},
            {"Max vehicle skills", "NATURALTALENT", "2"},
            {"Mega jump", "CJPHONEHOME", "3"},
            {"High jump", "KANGAROO", "3"},
            {"Infinite lung capacity", "MANFROMATLANTIS", "3"},
            {"Parachute", "LETSGOBASEJUMPING", "3"},
            {"Jetpack", "ROCKETMAN", "3"},
            {"Drive-by anywhere", "IWANNADRIVEBY", "3"},
            {"Sunny weather", "PLEASANTLYWARM", "4"},
            {"Extra sunny weather", "TOODAMNHOT", "4"},
            {"Cloudy weather", "DULLDULLDAY", "4"},
            {"Rainy weather", "STAYINANDWATCHTV", "4"},
            {"Foggy weather", "CANTSEEWHEREIMGOING", "4"},
            {"Fast weather cycle", "TIMEJUSTFLIESBY", "4"},
            {"Fast time", "SPEEDITUP", "4"},
            {"Slow time", "SLOWITDOWN", "4"},
            {"Chaos mode", "ROUGHNEIGHBOURHOOD", "4"},
            {"Everyone attacks you", "STOPPICKINGONME", "4"},
            {"Everyone armed", "SURROUNDEDBYNUTTERS", "4"},
            {"Green lights everywhere", "DONTTRYANDSTOPME", "4"},
            {"Always midnight", "NIGHTPROWLER", "4"},
            {"Dusk", "DONTBRINGONTHENIGHT", "4"},
            {"Storm", "SCOTTISHSUMMER", "4"},
            {"Sandstorm", "SANDINMYEARS", "4"},
            {"Riot", "STATEOFEMERGENCY", "4"},
            {"Funhouse peds", "CRAZYTOWN", "4"},
            {"Empty streets", "GHOSTTOWN", "4"},
            {"Cars explode", "ALLCARSGOBOOM", "5"},
            {"Invisible cars", "WHEELSONLYPLEASE", "5"},
            {"Perfect handling", "STICKLIKEGLUE", "5"},
            {"Aggressive drivers", "ALLDRIVERSARECRIMINALS", "5"},
            {"Pink cars", "PINKISTHENEWCOOL", "5"},
            {"Black cars", "SOLONGASITSBLACK", "5"},
            {"Flying boats", "FLYINGFISH", "5"},
            {"Elvis everywhere", "BLUESUEDESHOES", "5"},
            {"Clown peds", "ATTACKOFTHEVILLAGEPEOPLE", "5"},
            {"Beach party", "LIFESABEACH", "5"},
            {"Gang members everywhere", "ONLYHOMIESALLOWED", "5"},
            {"Rival gangs everywhere", "BETTERSTAYINDOORS", "5"},
            {"Ninja peds", "NINJATOWN", "5"},
            {"Love conquers all", "LOVECONQUERSALL", "5"},
            {"Cheap cars", "EVERYONEISPOOR", "5"},
            {"Fast cars", "EVERYONEISRICH", "5"},
            {"Flying cars", "CHITTYCHITTYBANGBANG", "5"},
            {"Cars die on touch", "TOUCHMYCARYOUDIE", "5"},
            {"Nitro", "SPEEDFREAK", "5"},
            {"Bouncy cars", "BUBBLECARS", "5"},
            {"Countryside invasion", "HICKSVILLE", "5"},
            {"Recruit anyone (pistol)", "WANNABEINMYGANG", "5"},
            {"Recruit anyone (AK47)", "NOONECANSTOPUS", "5"},
            {"Recruit anyone (rockets)", "ROCKETMAYHEM", "5"},
    };

    private static int cheatCount(int group) {
        int count = 0;
        for (String[] cheat : CHEATS) {
            if (Integer.parseInt(cheat[2]) == group)
                count++;
        }
        return count;
    }

    private void showCheats() {
        String[] labels = new String[CHEAT_GROUPS.length];
        for (int i = 0; i < CHEAT_GROUPS.length; i++)
            labels[i] = CHEAT_GROUPS[i] + " (" + cheatCount(i) + ")";
        new AlertDialog.Builder(getContext())
                .setTitle("Cheats")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        showCheatGroup(which);
                    }
                })
                .setNeutralButton("Type a code", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        showCheatCodeEntry();
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void showCheatGroup(final int group) {
        final List<String[]> items = new ArrayList<String[]>();
        final List<String> labels = new ArrayList<String>();
        for (String[] cheat : CHEATS) {
            if (Integer.parseInt(cheat[2]) == group) {
                items.add(cheat);
                labels.add(cheat[0] + "  \u2014  " + cheat[1]);
            }
        }
        new AlertDialog.Builder(getContext())
                .setTitle(CHEAT_GROUPS[group])
                .setItems(labels.toArray(new String[labels.size()]),
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                nativeCheat(items.get(which)[1]);
                            }
                        })
                .setNeutralButton("Back", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        showCheats();
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void showCheatCodeEntry() {
        final EditText input = new EditText(getContext());
        input.setSingleLine(true);
        input.setHint("INEEDSOMEHELP");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        new AlertDialog.Builder(getContext())
                .setTitle("Cheat code")
                .setMessage("Type a PC San Andreas cheat code, for example INEEDSOMEHELP.")
                .setView(input)
                .setPositiveButton("Enter", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        nativeCheat(input.getText().toString());
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ---- Native bindings -------------------------------------------------

    private static native void nativePadAxis(int axis, int value);

    private static native void nativePadButton(int button, boolean down);

    private static native void nativeCheat(String code);

    private static native void nativeSetTouchState(int heldMask, int pedMoveX, int pedMoveY,
                                                   int steerX, int steerY, int aimMode, int steerMode);

    private static native void nativeTouchPulse(int eventId);

    private static native void nativeTouchTapToTarget(float normX, float normY);

    private static native void nativeGetTouchSnapshot(int[] outInts, float[] outFloats);
}
