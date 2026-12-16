package mu.alma.gtasa.port;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;

import org.libsdl.app.SDLActivity;

import java.util.ArrayList;
import java.util.List;

/**
 * GTA San Andreas Mobile-style touch widgets, drawn over SDL's surface.
 *
 * The port attaches a virtual SDL game controller at start ("Phone Controls"), so GTA San
 * Andreas runs in its console (joypad) mode even with no controller in the phone. This view
 * feeds that controller with the mobile widget set (the roles of Almamu/gtasa-android-
 * matching's TouchInterface widgets), drawn as clean vector icons in soft translucent
 * circles, as on mobile:
 *
 *  - the left analog stick is unchanged: it appears where the thumb lands and its value is
 *    scaled by the push, so a small push walks and a full push sprints,
 *  - on foot, right side: a big fist (attack/fire), a running man (sprint), jump, enter-car,
 *    a crosshair (aim), a camera (change camera) and a swap-weapons button on the right
 *    edge; tapping the HUD weapon icon top-right also swaps weapons, as on mobile; a small
 *    crouch button sits above aim,
 *  - in a vehicle: gas and brake pedals, handbrake, exit-car, horn, fire, camera and
 *    look-left/look-right on the edges,
 *  - tapping the radar opens the Start/pause menu, exactly the Start button's handler, as
 *    on mobile (a drag is still the stick; only a short still tap counts),
 *  - the camera is a drag anywhere in the right half of the screen,
 *  - menus keep arrows + OK/BACK + pause, restyled minimal; the CHEATS pill stays.
 *
 * Button semantics are the pad's, unchanged from the old PlayStation overlay (the game's
 * default joypad configuration): Cross (PAD_A) fires, Square (PAD_X) sprints/accelerates,
 * Triangle (PAD_Y) jumps/brakes, Circle (PAD_B) enters and exits, R1 (right shoulder)
 * aims/handbrakes, L2/R2 (triggers) cycle weapons and look left/right, Select (PAD_BACK)
 * changes the camera, Start pauses (Escape), L3 (left stick) ducks/honks. Only the labels,
 * icons and layout changed. A lost pointer, pausing, losing focus or being hidden releases
 * every button and centres every stick, so a missed ACTION_UP can't leave CJ walking.
 */
public class TouchControlsView extends View implements Runnable {

    // SDL_GameControllerAxis: the pads a game controller has
    private static final int AXIS_LEFT_X = 0, AXIS_LEFT_Y = 1, AXIS_RIGHT_X = 2, AXIS_RIGHT_Y = 3;
    private static final int AXIS_TRIGGER_LEFT = 4, AXIS_TRIGGER_RIGHT = 5;

    // SDL_GameControllerButton: the buttons a game controller has
    private static final int PAD_A = 0, PAD_B = 1, PAD_X = 2, PAD_Y = 3;
    private static final int PAD_BACK = 4, PAD_START = 6, PAD_LEFT_STICK = 7, PAD_RIGHT_STICK = 8;
    private static final int PAD_LEFT_SHOULDER = 9, PAD_RIGHT_SHOULDER = 10;
    private static final int PAD_DPAD_UP = 11, PAD_DPAD_RIGHT = 12, PAD_DPAD_DOWN = 13, PAD_DPAD_LEFT = 14;

    // SDL's virtual pad keeps a released trigger at the bottom of its travel (-32768); 0 is
    // the middle. The game treats the middle of the travel as a press, and both triggers
    // held at once mean "look behind" in a vehicle, so a release must go all the way down.
    private static final int TRIGGER_RELEASED = -32768;
    private static final int TRIGGER_PRESSED = 32767;

    // the mobile widget icons, drawn vectorially in drawIcon
    private static final int ICON_NONE = 0, ICON_FIST = 1, ICON_RUN = 2, ICON_JUMP = 3,
            ICON_CAR = 4, ICON_CAMERA = 5, ICON_AIM = 6, ICON_CROUCH = 7, ICON_SWAP = 8,
            ICON_GAS = 9, ICON_BRAKE = 10, ICON_HANDBRAKE = 11, ICON_HORN = 12,
            ICON_LOOK_LEFT = 13, ICON_LOOK_RIGHT = 14, ICON_PAUSE = 15, ICON_CHECK = 16,
            ICON_XMARK = 17, ICON_BACK = 18, ICON_UP = 19, ICON_RIGHT = 20, ICON_DOWN = 21,
            ICON_LEFT = 22, ICON_FIRE = 23;

    private static final float STICK_DEAD = 0.30f;   // the game's own pad dead zone
    private static final float MENU_ON = 0.34f;
    private static final float MENU_OFF = 0.22f;

    private static final int FORWARD = 0, BACK = 1, LEFT = 2, RIGHT = 3;
    private static final int[][] MENU_KEYS = {
            {KeyEvent.KEYCODE_DPAD_UP},
            {KeyEvent.KEYCODE_DPAD_DOWN},
            {KeyEvent.KEYCODE_DPAD_LEFT},
            {KeyEvent.KEYCODE_DPAD_RIGHT},
    };

    private static final class Control {
        final String label;
        final int padButton;       // -1 for a trigger axis
        final int triggerAxis;     // -1 for a button
        final int menuKey;         // 0: not used in the front-end
        final float nx, ny, nr;    // position and radius, as fractions of the screen
        final int icon;
        final boolean pill;        // pause and CHEATS are rounded bars

        boolean showInVehicle = true;
        boolean showOnFoot = true;
        boolean showInMenu = false;
        boolean conversationOnly = false;  // the yes/no buttons
        boolean enterCarOnly = false;      // on foot, beside an enterable vehicle
        boolean aimOnly = false;           // on foot, gun in hand (the scope)
        boolean attackOnly = false;        // on foot, no gun (fist/melee/throw)
        boolean fireOnly = false;          // on foot, only while aiming
        boolean invisible = false;         // the weapon-icon tap zone: hit, never drawn
        boolean alwaysKey = false;  // a front-end key in play too (the pause button)
        boolean opensCheats = false;  // the CHEATS pill: opens the cheat panel, presses nothing

        float x, y, r;
        int pointerId = -1;
        boolean pressed;

        Control(String label, int padButton, int triggerAxis, int menuKey, float nx, float ny, float nr,
                int icon, boolean pill) {
            this.label = label;
            this.padButton = padButton;
            this.triggerAxis = triggerAxis;
            this.menuKey = menuKey;
            this.nx = nx;
            this.ny = ny;
            this.nr = nr;
            this.icon = icon;
            this.pill = pill;
        }

        boolean visible(boolean inVehicle, boolean frontend, boolean conversation,
                        boolean inGame, boolean nearVehicle, boolean armedGun, boolean aiming) {
            if (conversationOnly)
                return conversation && inGame && !frontend;
            if (frontend)
                return showInMenu;
            // gameplay widgets exist only after spawn: never over loading,
            // menus, or a cutscene
            if (!inGame)
                return false;
            if (enterCarOnly)
                return !inVehicle && nearVehicle;
            if (fireOnly)
                return !inVehicle && aiming;
            if (aimOnly)
                return !inVehicle && armedGun;
            if (attackOnly)
                return !inVehicle && !armedGun;
            return inVehicle ? showInVehicle : showOnFoot;
        }
    }

    private final float scale;
    private final float opacity;
    private final float lookSensitivity;
    private final boolean invertLookX;
    private final boolean invertLookY;
    private final float hudScale;   // the launcher's HUD size, for the radar tap bounds

    private final List<Control> controls = new ArrayList<Control>();
    private Control startControl;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path iconPath = new Path();
    private final RectF pillRect = new RectF();

    // the left stick: it appears where the thumb lands, inside the screen
    private float stickX, stickY, stickRadius, knobX, knobY;
    private float stickHomeX, stickHomeY;
    private float stickOriginX, stickOriginY;
    private int stickPointer = -1;
    private int leftAxisX, leftAxisY;
    private final boolean[] directionHeld = new boolean[4];

    // the camera: a drag anywhere in the look half of the screen, with nothing drawn
    // over the view. The distance dragged each frame is sent to the game as relative
    // mouse motion, the way the PC's mouse turns the third-person camera.
    private float lookLastX, lookLastY, lookAccX, lookAccY;
    private float mouseRemX, mouseRemY;
    private int lookPointer = -1;
    private int rightAxisX, rightAxisY;
    private boolean lookTicking;

    private int leftTrigger = TRIGGER_RELEASED, rightTrigger = TRIGGER_RELEASED;

    private boolean inVehicle;
    private boolean frontend;
    private boolean mapScreen;
    private boolean conversation;
    private boolean inGame;       // spawned and controllable (native bit 16)
    private boolean nearVehicle;  // beside an enterable vehicle (native bit 32)
    private boolean armedGun;     // gun in hand (native bit 64)
    private boolean aiming;       // scope latched on: the fire widget shows
    private Control sprintControl;
    private Control aimControl;
    private long lastSprintPress; // for double-tap run = jump

    // a tap that may be the radar's: where it landed and when
    private int tapPointer = -1;
    private float tapDownX, tapDownY;
    private long tapDownTime;

    /** Drawn on the overlay so a screenshot tells this build from an older one. */
    private static final String BUILD_TAG = "MOBILE PAD 1.1.1";

    public TouchControlsView(Context context, float scale, float opacity, float lookSensitivity,
                             boolean invertLookX, boolean invertLookY, float hudScale) {
        super(context);
        this.scale = scale;
        this.opacity = opacity;
        this.lookSensitivity = lookSensitivity;
        this.invertLookX = invertLookX;
        this.invertLookY = invertLookY;
        this.hudScale = hudScale > 0f ? hudScale : 1.30f;

        setClickable(true);
        setFocusable(false);

        // ---- on foot, the mobile cluster on the right (contextual, as mobile) ----
        // attack and targeting share the big slot (Almamu's
        // WIDGET_POSITION_TARGETING_AND_ATTACK): fist with no gun, scope with
        // a gun; the fire widget appears above it only while aiming
        Control attack = foot(add("ATTACK", PAD_A, -1, 0, 0.918f, 0.805f, 0.082f, ICON_FIST, false));
        attack.attackOnly = true;
        aimControl = foot(add("AIM", PAD_RIGHT_SHOULDER, -1, 0, 0.918f, 0.805f, 0.082f, ICON_AIM, false));
        aimControl.aimOnly = true;
        Control fire = foot(add("FIRE", PAD_A, -1, 0, 0.918f, 0.595f, 0.075f, ICON_FIRE, false));
        fire.fireOnly = true;
        sprintControl = foot(add("SPRINT", PAD_X, -1, 0, 0.805f, 0.700f, 0.068f, ICON_RUN, false));
        Control enter = foot(add("ENTER", PAD_B, -1, 0, 0.805f, 0.880f, 0.062f, ICON_CAR, false));
        enter.enterCarOnly = true;
        foot(add("CROUCH", PAD_LEFT_STICK, -1, 0, 0.700f, 0.805f, 0.045f, ICON_CROUCH, false));
        foot(add("CAMERA", PAD_BACK, -1, 0, 0.955f, 0.430f, 0.048f, ICON_CAMERA, false));
        // swap weapons: a small button by the camera, and the HUD weapon icon itself is a
        // tap zone (invisible, top-right), as on mobile
        foot(add("SWAP", -1, AXIS_TRIGGER_RIGHT, 0, 0.865f, 0.430f, 0.042f, ICON_SWAP, false));
        Control weaponTap = foot(add("WEAPON", -1, AXIS_TRIGGER_RIGHT, 0, 0.813f, 0.110f,
                0.080f, ICON_NONE, false));
        weaponTap.invisible = true;

        // ---- in a vehicle, the mobile driving set ----
        vehicle(add("GAS", PAD_X, -1, 0, 0.918f, 0.790f, 0.082f, ICON_GAS, false));
        vehicle(add("BRAKE", PAD_Y, -1, 0, 0.820f, 0.865f, 0.068f, ICON_BRAKE, false));
        vehicle(add("HANDBRAKE", PAD_RIGHT_SHOULDER, -1, 0, 0.820f, 0.645f, 0.060f,
                ICON_HANDBRAKE, false));
        vehicle(add("EXIT", PAD_B, -1, 0, 0.730f, 0.800f, 0.058f, ICON_CAR, false));
        vehicle(add("HORN", PAD_LEFT_STICK, -1, 0, 0.730f, 0.625f, 0.050f, ICON_HORN, false));
        vehicle(add("FIRE", PAD_A, -1, 0, 0.925f, 0.575f, 0.052f, ICON_AIM, false));
        vehicle(add("CAMERA", PAD_BACK, -1, 0, 0.955f, 0.430f, 0.048f, ICON_CAMERA, false));
        vehicle(add("LOOKL", -1, AXIS_TRIGGER_LEFT, 0, 0.048f, 0.500f, 0.045f,
                ICON_LOOK_LEFT, false));
        vehicle(add("LOOKR", -1, AXIS_TRIGGER_RIGHT, 0, 0.865f, 0.430f, 0.042f,
                ICON_LOOK_RIGHT, false));

        // ---- conversation yes/no (the pad's D-pad right/left), only while asked ----
        Control yes = add("YES", PAD_DPAD_RIGHT, -1, 0, 0.600f, 0.850f, 0.055f, ICON_CHECK, false);
        yes.conversationOnly = true;
        yes.showOnFoot = yes.showInVehicle = false;
        Control no = add("NO", PAD_DPAD_LEFT, -1, 0, 0.485f, 0.850f, 0.055f, ICON_XMARK, false);
        no.conversationOnly = true;
        no.showOnFoot = no.showInVehicle = false;

        // ---- menus: arrows, OK, BACK (MARK on the map), pause ----
        menu(add("OK", PAD_A, -1, KeyEvent.KEYCODE_ENTER, 0.925f, 0.800f, 0.070f, ICON_CHECK, false));
        menu(add("BACK", PAD_B, -1, KeyEvent.KEYCODE_ESCAPE, 0.820f, 0.865f, 0.060f, ICON_BACK, false));
        menu(add("UP", PAD_DPAD_UP, -1, KeyEvent.KEYCODE_DPAD_UP, 0.360f, 0.755f, 0.050f, ICON_UP, false));
        menu(add("RIGHT", PAD_DPAD_RIGHT, -1, KeyEvent.KEYCODE_DPAD_RIGHT, 0.394f, 0.830f, 0.050f, ICON_RIGHT, false));
        menu(add("DOWN", PAD_DPAD_DOWN, -1, KeyEvent.KEYCODE_DPAD_DOWN, 0.360f, 0.905f, 0.050f, ICON_DOWN, false));
        menu(add("LEFT", PAD_DPAD_LEFT, -1, KeyEvent.KEYCODE_DPAD_LEFT, 0.326f, 0.830f, 0.050f, ICON_LEFT, false));

        // pause (Start) and the cheat panel, small at the top centre
        startControl = add("PAUSE", PAD_START, -1, KeyEvent.KEYCODE_ESCAPE, 0.500f, 0.065f,
                0.032f, ICON_PAUSE, true);
        startControl.showInMenu = false; // in-game only, like every widget
        startControl.alwaysKey = true;
        Control cheats = add("CHEATS", -1, -1, 0, 0.500f, 0.145f, 0.028f, ICON_NONE, true);
        cheats.opensCheats = true;
        cheats.showInMenu = false;

        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
    }

    private Control add(String label, int padButton, int triggerAxis, int menuKey, float nx, float ny, float nr,
                        int icon, boolean pill) {
        Control control = new Control(label, padButton, triggerAxis, menuKey, nx, ny, nr, icon, pill);
        controls.add(control);
        return control;
    }

    private Control foot(Control c) {
        c.showInVehicle = false;
        return c;
    }

    private Control vehicle(Control c) {
        c.showOnFoot = false;
        return c;
    }

    private Control menu(Control c) {
        c.showOnFoot = c.showInVehicle = false;
        c.showInMenu = true;
        return c;
    }

    // ---- cheats ----------------------------------------------------------

    /* PC's cheat codes, grouped for the panel: the texts tools/cheat-keys.py hashes
     * (src/Game/Control/CheatKeys.h). The native side types the code into the game's own
     * cheat string, so the game shows its usual "cheat activated" message and counts the
     * stat, exactly as if the letters had come from a keyboard. */
    private static final String[] CHEAT_GROUPS = {
            "Vehicles", "Weapons & health", "Money, stats & wanted",
            "Player", "World & weather", "People & cars",
    };

    private static final String[][] CHEATS = {
            // Vehicles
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
            // Weapons & health
            {"Weapons set 1", "THUGSARMOURY", "1"},
            {"Weapons set 2", "PROFESSIONALSKIT", "1"},
            {"Weapons set 3", "NUTTERSTOYS", "1"},
            {"Suicide", "GOODBYECRUELWORLD", "1"},
            {"Bulletproof CJ", "NOONECANHURTME", "1"},
            {"Super punch", "STINGLIKEABEE", "1"},
            {"Adrenaline", "TAKEACHILLPILL", "1"},
            {"Infinite ammo", "FULLCLIP", "1"},
            // Money, stats & wanted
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
            // Player
            {"Mega jump", "CJPHONEHOME", "3"},
            {"High jump", "KANGAROO", "3"},
            {"Infinite lung capacity", "MANFROMATLANTIS", "3"},
            {"Parachute", "LETSGOBASEJUMPING", "3"},
            {"Jetpack", "ROCKETMAN", "3"},
            {"Drive-by anywhere", "IWANNADRIVEBY", "3"},
            // World & weather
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
            // People & cars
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
                .setMessage("Type a PC San Andreas cheat code, for example INEEDSOMEHELP. "
                        + "The game types it for you and shows its usual message.")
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

    private static native void nativePadAxis(int axis, int value);

    private static native void nativePadButton(int button, boolean down);

    /** A cheat code, typed into the game as if it came from the keyboard. */
    private static native void nativeCheat(String code);

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float unit = Math.min(w, h);

        stickRadius = unit * 0.140f * scale;
        stickHomeX = w * 0.165f;
        stickHomeY = h * 0.725f;
        if (stickPointer == -1) {
            stickX = stickHomeX;
            stickY = stickHomeY;
            knobX = stickX;
            knobY = stickY;
        }

        for (Control c : controls) {
            c.x = w * c.nx;
            c.y = h * c.ny;
            c.r = unit * c.nr * scale;
        }
    }

    // The radar oval, mirroring the native HUD (Radar.h: left 40, top-from-bottom 104,
    // 94x76 design units; x scales by width, y by height, HUD size around its 1.30 default).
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

    /** A radar tap is the Start button: same press/release handler, held briefly. */
    private void tapStart() {
        if (startControl == null || startControl.pressed)
            return;
        press(startControl);
        postDelayed(new Runnable() {
            @Override
            public void run() {
                if (startControl.pointerId == -1)
                    release(startControl);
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

    // ---- drawing ---------------------------------------------------------

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        // icons must read over bright streets: the opacity slider may dim the
        // discs, but never below a clearly visible floor (v1.1.0's 55% default
        // times a 0.34 fill made near-invisible widgets)
        int a = (int) (Math.max(opacity, 0.85f) * 255f);

        // the stick is drawn only while a thumb is on it, so its idle ring
        // never covers the radar (mobile behaviour)
        if (stickPointer != -1 && (inGame || frontend))
            drawStick(canvas, stickX, stickY, stickRadius, knobX, knobY, 0.42f, a);

        for (Control c : controls) {
            if (c.invisible || !c.visible(inVehicle, frontend, conversation, inGame, nearVehicle, armedGun, aiming))
                continue;
            // mobile style: a soft dark disc, a thin white ring, a white icon;
            // pressed fills brighter
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(Color.argb((int) (a * (c.pressed ? 0.78f : 0.52f)), 12, 14, 16));
            drawShape(canvas, c, fill);

            border.setStyle(Paint.Style.STROKE);
            border.setStrokeWidth(Math.max(3f, c.r * 0.075f));
            border.setColor(Color.argb(c.pressed ? a : (int) (a * 0.80f), 243, 245, 246));
            drawShape(canvas, c, border);

            if (c.icon != ICON_NONE && !(frontend && mapScreen && c.padButton == PAD_B))
                drawIcon(canvas, c, a);
            else
                drawLabel(canvas, c, frontend && mapScreen && c.padButton == PAD_B ? "MARK" : c.label, a);
        }

        if (!inGame)
            return;
        labelPaint.setTextAlign(Paint.Align.LEFT);
        labelPaint.setTextSize(Math.max(16f, getWidth() * 0.020f));
        labelPaint.setColor(Color.argb((int) (a * 0.62f), 156, 204, 101));
        canvas.drawText(BUILD_TAG, getWidth() * 0.022f, getHeight() * 0.985f, labelPaint);
        labelPaint.setTextAlign(Paint.Align.CENTER);
    }

    private void drawStick(Canvas canvas, float cx, float cy, float radius, float kx, float ky,
                           float knobScale, int a) {
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(Color.argb((int) (a * 0.26f), 10, 12, 14));
        canvas.drawCircle(cx, cy, radius, fill);
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(Math.max(2f, radius * 0.045f));
        border.setColor(Color.argb((int) (a * 0.52f), 235, 238, 240));
        canvas.drawCircle(cx, cy, radius, border);
        fill.setColor(Color.argb((int) (a * 0.62f), 240, 243, 245));
        canvas.drawCircle(kx, ky, radius * knobScale, fill);
    }

    private void drawShape(Canvas canvas, Control c, Paint paint) {
        if (c.pill) {
            float halfW = c.r * 1.45f;
            pillRect.set(c.x - halfW, c.y - c.r, c.x + halfW, c.y + c.r);
            canvas.drawRoundRect(pillRect, c.r, c.r, paint);
        } else {
            canvas.drawCircle(c.x, c.y, c.r, paint);
        }
    }

    private void drawLabel(Canvas canvas, Control c, String label, int a) {
        float maxWidth = c.pill ? c.r * 2.55f : c.r * 1.55f;
        float textSize = Math.min(c.r * 1.05f, maxWidth / (0.60f * Math.max(1, label.length())));
        textSize = Math.max(c.r * 0.42f, textSize);
        labelPaint.setTextSize(textSize);
        labelPaint.setColor(Color.argb(a, 245, 247, 248));
        Paint.FontMetrics f = labelPaint.getFontMetrics();
        canvas.drawText(label, c.x, c.y - (f.ascent + f.descent) * 0.5f, labelPaint);
    }

    /** The mobile widget icons: white line/fill pictograms, sized to the button. */
    private void drawIcon(Canvas canvas, Control c, int a) {
        float x = c.x, y = c.y, s = c.r * 0.68f;
        iconPaint.setColor(Color.argb(a, 245, 247, 248));
        iconPaint.setStrokeCap(Paint.Cap.ROUND);
        iconPaint.setStrokeJoin(Paint.Join.ROUND);
        iconPaint.setStrokeWidth(Math.max(3.5f, c.r * 0.15f));
        iconPaint.setStyle(Paint.Style.STROKE);
        switch (c.icon) {
            case ICON_FIST: {
                // a filled fist: four knuckles, palm block, thumb across
                iconPaint.setStyle(Paint.Style.FILL);
                for (int i = 0; i < 4; i++)
                    canvas.drawCircle(x - s * 0.54f + i * s * 0.36f, y - s * 0.52f, s * 0.21f, iconPaint);
                pillRect.set(x - s * 0.72f, y - s * 0.55f, x + s * 0.72f, y + s * 0.45f);
                canvas.drawRoundRect(pillRect, s * 0.30f, s * 0.30f, iconPaint);
                pillRect.set(x - s * 0.55f, y + s * 0.25f, x + s * 0.55f, y + s * 0.92f);
                canvas.drawRoundRect(pillRect, s * 0.24f, s * 0.24f, iconPaint);
                iconPaint.setColor(Color.argb(a, 40, 44, 48));
                iconPaint.setStyle(Paint.Style.STROKE);
                iconPaint.setStrokeWidth(Math.max(2f, c.r * 0.06f));
                for (int i = 0; i < 3; i++)
                    canvas.drawLine(x - s * 0.36f + i * s * 0.36f, y - s * 0.62f,
                            x - s * 0.36f + i * s * 0.36f, y - s * 0.18f, iconPaint);
                canvas.drawLine(x - s * 0.55f, y + s * 0.28f, x + s * 0.40f, y + s * 0.05f, iconPaint);
                break;
            }
            case ICON_RUN: {
                // a filled running-man silhouette: thick round-capped limbs
                iconPaint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(x + s * 0.42f, y - s * 0.80f, s * 0.27f, iconPaint);
                iconPaint.setStyle(Paint.Style.STROKE);
                iconPaint.setStrokeWidth(c.r * 0.30f);
                line(canvas, x + s * 0.32f, y - s * 0.48f, x - s * 0.08f, y + s * 0.18f); // torso
                line(canvas, x + s * 0.20f, y - s * 0.32f, x + s * 0.78f, y - s * 0.02f); // front arm
                line(canvas, x + s * 0.20f, y - s * 0.32f, x - s * 0.52f, y - s * 0.58f); // back arm
                line(canvas, x - s * 0.08f, y + s * 0.18f, x + s * 0.58f, y + s * 0.52f); // front thigh
                line(canvas, x + s * 0.58f, y + s * 0.52f, x + s * 0.52f, y + s * 0.98f); // front shin
                line(canvas, x - s * 0.08f, y + s * 0.18f, x - s * 0.70f, y + s * 0.48f); // back thigh
                line(canvas, x - s * 0.70f, y + s * 0.48f, x - s * 1.00f, y + s * 0.28f); // back shin
                break;
            }
            case ICON_JUMP: {
                iconPaint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(x, y - s * 0.72f, s * 0.26f, iconPaint);
                iconPaint.setStyle(Paint.Style.STROKE);
                line(canvas, x, y - s * 0.40f, x, y + s * 0.25f);
                line(canvas, x, y - s * 0.25f, x - s * 0.62f, y - s * 0.62f);
                line(canvas, x, y - s * 0.25f, x + s * 0.62f, y - s * 0.62f);
                line(canvas, x, y + s * 0.25f, x - s * 0.55f, y + s * 0.80f);
                line(canvas, x, y + s * 0.25f, x + s * 0.55f, y + s * 0.80f);
                break;
            }
            case ICON_CROUCH: {
                // a filled crouching silhouette
                iconPaint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(x + s * 0.38f, y - s * 0.62f, s * 0.27f, iconPaint);
                iconPaint.setStyle(Paint.Style.STROKE);
                iconPaint.setStrokeWidth(c.r * 0.30f);
                line(canvas, x + s * 0.28f, y - s * 0.32f, x - s * 0.30f, y + s * 0.22f);
                line(canvas, x + s * 0.05f, y - s * 0.15f, x + s * 0.62f, y + s * 0.38f);
                line(canvas, x - s * 0.30f, y + s * 0.22f, x + s * 0.38f, y + s * 0.55f);
                line(canvas, x + s * 0.38f, y + s * 0.55f, x + s * 0.38f, y + s * 0.95f);
                line(canvas, x - s * 0.30f, y + s * 0.22f, x - s * 0.72f, y + s * 0.58f);
                line(canvas, x - s * 0.72f, y + s * 0.58f, x - s * 0.72f, y + s * 0.95f);
                break;
            }
            case ICON_CAR: {
                // a filled car side-on, dark windows and wheel hubs cut out
                iconPath.reset();
                iconPath.moveTo(x - s * 0.98f, y + s * 0.48f);
                iconPath.lineTo(x - s * 0.92f, y - s * 0.02f);
                iconPath.lineTo(x - s * 0.48f, y - s * 0.10f);
                iconPath.lineTo(x - s * 0.28f, y - s * 0.58f);
                iconPath.lineTo(x + s * 0.34f, y - s * 0.58f);
                iconPath.lineTo(x + s * 0.64f, y - s * 0.08f);
                iconPath.lineTo(x + s * 0.98f, y + s * 0.08f);
                iconPath.lineTo(x + s * 0.98f, y + s * 0.48f);
                iconPath.close();
                iconPaint.setStyle(Paint.Style.FILL);
                canvas.drawPath(iconPath, iconPaint);
                canvas.drawCircle(x - s * 0.56f, y + s * 0.52f, s * 0.27f, iconPaint);
                canvas.drawCircle(x + s * 0.58f, y + s * 0.52f, s * 0.27f, iconPaint);
                iconPaint.setColor(Color.argb(a, 40, 44, 48));
                pillRect.set(x - s * 0.20f, y - s * 0.48f, x + s * 0.28f, y - s * 0.14f);
                canvas.drawRoundRect(pillRect, s * 0.08f, s * 0.08f, iconPaint);
                canvas.drawCircle(x - s * 0.56f, y + s * 0.52f, s * 0.12f, iconPaint);
                canvas.drawCircle(x + s * 0.58f, y + s * 0.52f, s * 0.12f, iconPaint);
                break;
            }
            case ICON_CAMERA: {
                // a filled camera body with a dark lens
                iconPaint.setStyle(Paint.Style.FILL);
                pillRect.set(x - s * 0.88f, y - s * 0.48f, x + s * 0.88f, y + s * 0.68f);
                canvas.drawRoundRect(pillRect, s * 0.24f, s * 0.24f, iconPaint);
                pillRect.set(x - s * 0.34f, y - s * 0.84f, x + s * 0.34f, y - s * 0.42f);
                canvas.drawRoundRect(pillRect, s * 0.14f, s * 0.14f, iconPaint);
                iconPaint.setColor(Color.argb(a, 40, 44, 48));
                canvas.drawCircle(x, y + s * 0.10f, s * 0.36f, iconPaint);
                iconPaint.setColor(Color.argb(a, 245, 247, 248));
                canvas.drawCircle(x, y + s * 0.10f, s * 0.16f, iconPaint);
                canvas.drawCircle(x + s * 0.62f, y - s * 0.24f, s * 0.09f, iconPaint);
                break;
            }
            case ICON_AIM: {
                canvas.drawCircle(x, y, s * 0.62f, iconPaint);
                line(canvas, x, y - s * 0.95f, x, y - s * 0.35f);
                line(canvas, x, y + s * 0.35f, x, y + s * 0.95f);
                line(canvas, x - s * 0.95f, y, x - s * 0.35f, y);
                line(canvas, x + s * 0.35f, y, x + s * 0.95f, y);
                iconPaint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(x, y, s * 0.12f, iconPaint);
                break;
            }
            case ICON_FIRE: {
                // a filled target with a bullet hole: shoot, while aiming
                canvas.drawCircle(x, y, s * 0.78f, iconPaint);
                canvas.drawCircle(x, y, s * 0.48f, iconPaint);
                iconPaint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(x, y, s * 0.20f, iconPaint);
                break;
            }
            case ICON_SWAP: {
                line(canvas, x - s * 0.80f, y - s * 0.35f, x + s * 0.55f, y - s * 0.35f);
                line(canvas, x + s * 0.25f, y - s * 0.68f, x + s * 0.62f, y - s * 0.35f);
                line(canvas, x + s * 0.25f, y - s * 0.02f, x + s * 0.62f, y - s * 0.35f);
                line(canvas, x + s * 0.80f, y + s * 0.35f, x - s * 0.55f, y + s * 0.35f);
                line(canvas, x - s * 0.25f, y + s * 0.02f, x - s * 0.62f, y + s * 0.35f);
                line(canvas, x - s * 0.25f, y + s * 0.68f, x - s * 0.62f, y + s * 0.35f);
                break;
            }
            case ICON_GAS:
            case ICON_BRAKE: {
                // a pedal, slanted, with grip lines and a direction chevron
                iconPath.reset();
                iconPath.moveTo(x - s * 0.30f, y - s * 0.85f);
                iconPath.lineTo(x + s * 0.55f, y - s * 0.85f);
                iconPath.lineTo(x + s * 0.30f, y + s * 0.85f);
                iconPath.lineTo(x - s * 0.55f, y + s * 0.85f);
                iconPath.close();
                canvas.drawPath(iconPath, iconPaint);
                for (int i = 0; i < 3; i++) {
                    float yy = y - s * 0.45f + i * s * 0.45f;
                    line(canvas, x - s * 0.32f + i * s * 0.07f, yy, x + s * 0.34f - i * s * 0.07f, yy);
                }
                break;
            }
            case ICON_HANDBRAKE: {
                line(canvas, x - s * 0.75f, y + s * 0.75f, x + s * 0.45f, y - s * 0.45f);
                iconPaint.setStyle(Paint.Style.FILL);
                pillRect.set(x + s * 0.30f, y - s * 0.85f, x + s * 0.90f, y - s * 0.35f);
                canvas.drawRoundRect(pillRect, s * 0.25f, s * 0.25f, iconPaint);
                iconPaint.setStyle(Paint.Style.STROKE);
                line(canvas, x - s * 0.95f, y + s * 0.85f, x + s * 0.15f, y + s * 0.85f);
                break;
            }
            case ICON_HORN: {
                iconPath.reset();
                iconPath.moveTo(x - s * 0.85f, y - s * 0.25f);
                iconPath.lineTo(x - s * 0.35f, y - s * 0.25f);
                iconPath.lineTo(x + s * 0.25f, y - s * 0.75f);
                iconPath.lineTo(x + s * 0.25f, y + s * 0.75f);
                iconPath.lineTo(x - s * 0.35f, y + s * 0.25f);
                iconPath.lineTo(x - s * 0.85f, y + s * 0.25f);
                iconPath.close();
                iconPaint.setStyle(Paint.Style.FILL);
                canvas.drawPath(iconPath, iconPaint);
                iconPaint.setStyle(Paint.Style.STROKE);
                pillRect.set(x + s * 0.30f, y - s * 0.55f, x + s * 1.05f, y + s * 0.55f);
                canvas.drawArc(pillRect, -55f, 110f, false, iconPaint);
                pillRect.set(x + s * 0.45f, y - s * 0.85f, x + s * 1.30f, y + s * 0.85f);
                canvas.drawArc(pillRect, -55f, 110f, false, iconPaint);
                break;
            }
            case ICON_LOOK_LEFT:
            case ICON_LOOK_RIGHT: {
                float d = c.icon == ICON_LOOK_LEFT ? -1f : 1f;
                // an eye with a look arrow
                iconPath.reset();
                iconPath.moveTo(x - s * 0.90f, y);
                iconPath.quadTo(x, y - s * 0.85f, x + s * 0.90f, y);
                iconPath.quadTo(x, y + s * 0.85f, x - s * 0.90f, y);
                canvas.drawPath(iconPath, iconPaint);
                iconPaint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(x + d * s * 0.30f, y, s * 0.24f, iconPaint);
                break;
            }
            case ICON_PAUSE: {
                iconPaint.setStyle(Paint.Style.FILL);
                canvas.drawRect(x - s * 0.55f, y - s * 0.70f, x - s * 0.12f, y + s * 0.70f, iconPaint);
                canvas.drawRect(x + s * 0.12f, y - s * 0.70f, x + s * 0.55f, y + s * 0.70f, iconPaint);
                break;
            }
            case ICON_CHECK: {
                line(canvas, x - s * 0.75f, y + s * 0.05f, x - s * 0.20f, y + s * 0.65f);
                line(canvas, x - s * 0.20f, y + s * 0.65f, x + s * 0.80f, y - s * 0.65f);
                break;
            }
            case ICON_XMARK: {
                line(canvas, x - s * 0.60f, y - s * 0.60f, x + s * 0.60f, y + s * 0.60f);
                line(canvas, x + s * 0.60f, y - s * 0.60f, x - s * 0.60f, y + s * 0.60f);
                break;
            }
            case ICON_BACK: {
                line(canvas, x + s * 0.70f, y, x - s * 0.55f, y);
                line(canvas, x - s * 0.10f, y - s * 0.55f, x - s * 0.62f, y);
                line(canvas, x - s * 0.10f, y + s * 0.55f, x - s * 0.62f, y);
                break;
            }
            case ICON_UP:
            case ICON_DOWN:
            case ICON_LEFT:
            case ICON_RIGHT: {
                float dx = c.icon == ICON_LEFT ? -1f : c.icon == ICON_RIGHT ? 1f : 0f;
                float dy = c.icon == ICON_UP ? -1f : c.icon == ICON_DOWN ? 1f : 0f;
                float px = dy, py = dx;
                line(canvas, x - dx * s * 0.35f - px * s * 0.65f, y - dy * s * 0.35f - py * s * 0.65f,
                        x + dx * s * 0.55f, y + dy * s * 0.55f);
                line(canvas, x - dx * s * 0.35f + px * s * 0.65f, y - dy * s * 0.35f + py * s * 0.65f,
                        x + dx * s * 0.55f, y + dy * s * 0.55f);
                break;
            }
            default:
                break;
        }
    }

    private void line(Canvas canvas, float x1, float y1, float x2, float y2) {
        canvas.drawLine(x1, y1, x2, y2, iconPaint);
    }

    // ---- the game's state ------------------------------------------------

    /**
     * Called when the game starts or stops a vehicle and when a menu opens or closes.
     * The pad changes with it, and a menu releases everything so a direction held when the
     * menu opened cannot move CJ behind it.
     */
    public void setGameState(boolean vehicle, boolean menu, boolean map, boolean talk,
                             boolean spawned, boolean nearCar, boolean gun) {
        boolean changed = vehicle != inVehicle || menu != frontend || map != mapScreen ||
                talk != conversation || spawned != inGame || nearCar != nearVehicle ||
                gun != armedGun;
        if (!changed)
            return;
        if (menu != frontend && menu)
            releaseAll();
        inVehicle = vehicle;
        frontend = menu;
        mapScreen = map;
        conversation = talk;
        inGame = spawned;
        nearVehicle = nearCar;
        armedGun = gun;
        // the scope latch cannot outlive its context
        if (aiming && (!inGame || inVehicle || !armedGun || frontend))
            setAiming(false);
        // release anything the new context hides (enter-car walked away from,
        // fire after aim ends, widgets when a cutscene starts, ...)
        for (Control c : controls) {
            if (c == aimControl)
                continue;
            if (c.pressed && !c.visible(inVehicle, frontend, conversation, inGame,
                    nearVehicle, armedGun, aiming)) {
                release(c);
                c.pointerId = -1;
            }
        }
        if (!inGame && !frontend) {
            releaseStick();
            releaseLook();
        }
        invalidate();
    }

    /** The scope is a latch, as mobile targeting is: tap to aim, tap to stop. */
    private void setAiming(boolean on) {
        if (aiming == on)
            return;
        aiming = on;
        nativePadButton(PAD_RIGHT_SHOULDER, on);
        if (!on) {
            for (Control c : controls) {
                if (c.fireOnly && c.pressed) {
                    release(c);
                    c.pointerId = -1;
                }
            }
        }
        if (aimControl != null)
            aimControl.pressed = on;
        invalidate();
    }

    // ---- touch -----------------------------------------------------------

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                // A down starts a gesture. Anything still marked held is a touch Android never
                // sent the end of: let it go before this one starts, or a lost up leaves CJ
                // walking on his own.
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
        invalidate();
        return true;
    }

    private void pointerDown(MotionEvent event, int index) {
        int id = event.getPointerId(index);
        float x = event.getX(index);
        float y = event.getY(index);

        // a button under the finger, nearest first
        Control hit = null;
        float best = Float.MAX_VALUE;
        for (Control c : controls) {
            if (!c.visible(inVehicle, frontend, conversation, inGame, nearVehicle, armedGun, aiming))
                continue;
            float distance = hitDistance(c, x, y);
            if (distance <= 1.15f && distance < best) {
                hit = c;
                best = distance;
            }
        }
        if (hit != null) {
            if (hit.pointerId == -1 && press(hit))
                hit.pointerId = id;
            return;
        }

        // the left part of the screen is the movement stick: it appears where the thumb lands,
        // so it can be kept off the radar at the bottom left
        if ((inGame || frontend) && x < getWidth() * 0.45f) {
            // a short tap that does not move may be the radar tap (Start/pause, as on
            // mobile); a drag is the stick and cancels it in pointerMove
            if (inGame && !frontend) {
                tapPointer = id;
                tapDownX = x;
                tapDownY = y;
                tapDownTime = event.getEventTime();
            }
            if (stickPointer == -1) {
                stickPointer = id;
                stickX = Math.max(stickRadius * 0.7f,
                        Math.min(x, getWidth() * 0.45f - stickRadius * 0.3f));
                stickY = Math.max(stickRadius * 0.7f,
                        Math.min(y, getHeight() - stickRadius * 0.7f));
                // directions count from the ring the thumb can see, not from a clamped point
                stickOriginX = stickX;
                stickOriginY = stickY;
                knobX = stickX;
                knobY = stickY;
                // a direction a lost touch left held goes with the new one
                for (int d = 0; d < 4; d++)
                    setMenuDirection(d, false);
            }
            return;
        }

        // everything else in the right part of the screen is the camera: drag anywhere,
        // as on mobile San Andreas, and nothing is drawn under the thumb
        if (inGame && !frontend && lookPointer == -1) {
            lookPointer = id;
            beginLook(x, y);
        }
    }

    /** How far a thumb may drift and still be a tap rather than a stick push. */
    private float tapSlop() {
        return Math.min(getWidth(), getHeight()) * 0.035f;
    }

    private static float hitDistance(Control c, float x, float y) {
        float dx = x - c.x;
        float dy = y - c.y;
        if (c.pill) {
            float halfW = c.r * 1.45f;
            return Math.max(Math.abs(dx) / halfW, Math.abs(dy) / c.r);
        }
        return (float) Math.hypot(dx, dy) / c.r;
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
            } else if (id == lookPointer) {
                updateLook(x, y);
            }
        }
    }

    private void pointerUp(MotionEvent event, int index) {
        int id = event.getPointerId(index);
        for (Control c : controls) {
            if (c.pointerId == id) {
                release(c);
                c.pointerId = -1;
            }
        }
        if (id == tapPointer) {
            tapPointer = -1;
            float x = event.getX(index);
            float y = event.getY(index);
            if (event.getEventTime() - tapDownTime < 350 &&
                Math.hypot(x - tapDownX, y - tapDownY) <= tapSlop() &&
                inGame && !frontend && onRadar(x, y))
                tapStart();
        }
        if (id == stickPointer)
            releaseStick();
        if (id == lookPointer)
            releaseLook();
    }

    /**
     * A pointer we were tracking is gone from the event, though no ACTION_UP named it:
     * Android can lose one when a system gesture or a second window takes over. Releasing
     * it here keeps a direction or a button from staying held forever.
     */
    private void releaseLostPointers(MotionEvent event) {
        for (Control c : controls) {
            if (c.pointerId != -1 && event.findPointerIndex(c.pointerId) == -1) {
                release(c);
                c.pointerId = -1;
            }
        }
        if (stickPointer != -1 && event.findPointerIndex(stickPointer) == -1)
            releaseStick();
        if (lookPointer != -1 && event.findPointerIndex(lookPointer) == -1)
            releaseLook();
    }

    private void releaseStick() {
        stickPointer = -1;
        stickX = stickHomeX;
        stickY = stickHomeY;
        knobX = stickX;
        knobY = stickY;
        if (frontend) {
            for (int d = 0; d < 4; d++)
                setMenuDirection(d, false);
        } else {
            setAxis(AXIS_LEFT_X, 0);
            setAxis(AXIS_LEFT_Y, 0);
        }
    }

    private void releaseLook() {
        if (lookPointer == -1 && lookAccX == 0f && lookAccY == 0f)
            return;
        lookPointer = -1;
        lookTicking = false;
        removeCallbacks(this);
        // A flick can end between two animation frames: send what is left before the
        // drag state goes, or a short quick swipe would not turn the camera at all.
        if (lookAccX != 0f || lookAccY != 0f)
            sendLookMouse(lookAccX, lookAccY);
        lookAccX = lookAccY = 0f;
        // the right stick is no longer the camera, but leave it centred for an older
        // game state or a pad that still reads it
        setAxis(AXIS_RIGHT_X, 0);
        setAxis(AXIS_RIGHT_Y, 0);
    }

    private boolean press(Control c) {
        if (c == aimControl && !frontend) {
            setAiming(!aiming);
            return true;
        }
        c.pressed = true;
        // jump is a double-tap of the run button, as the user asked: the
        // second press inside 400 ms pulses Triangle while sprint continues
        if (c == sprintControl && inGame && !inVehicle && !frontend) {
            long now = SystemClock.uptimeMillis();
            if (lastSprintPress != 0 && now - lastSprintPress <= 400) {
                lastSprintPress = 0;
                nativePadButton(PAD_Y, true);
                postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        nativePadButton(PAD_Y, false);
                    }
                }, 130);
            } else {
                lastSprintPress = now;
            }
        }
        if (c.opensCheats) {
            showCheats();
        } else if (c.alwaysKey) {
            SDLActivity.onNativeKeyDown(c.menuKey);
        } else if (frontend) {
            // on the map screen Circle marks the waypoint, as the pad's does there;
            // Start still backs out of the map
            if (mapScreen && c.padButton == PAD_B)
                nativePadButton(PAD_B, true);
            else if (c.menuKey != 0)
                SDLActivity.onNativeKeyDown(c.menuKey);
        } else if (c.triggerAxis != -1) {
            setAxis(c.triggerAxis, TRIGGER_PRESSED);
        } else {
            nativePadButton(c.padButton, true);
        }
        return true;
    }

    private void release(Control c) {
        if (c == aimControl && aiming)
            return; // latched: only a second tap (or context loss) ends aim
        if (!c.pressed)
            return;
        if (c.opensCheats) {
            c.pressed = false;
            return;
        }
        if (c.alwaysKey) {
            SDLActivity.onNativeKeyUp(c.menuKey);
        } else if (frontend) {
            if (mapScreen && c.padButton == PAD_B)
                nativePadButton(PAD_B, false);
            else if (c.menuKey != 0)
                SDLActivity.onNativeKeyUp(c.menuKey);
        } else if (c.triggerAxis != -1) {
            setAxis(c.triggerAxis, TRIGGER_RELEASED);
        } else {
            nativePadButton(c.padButton, false);
        }
        c.pressed = false;
    }

    private void updateStick(float x, float y) {
        // travel from where the thumb landed, not from the drawn ring's centre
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

        if (frontend) {
            updateMenuDirection(FORWARD, -dy);
            updateMenuDirection(BACK, dy);
            updateMenuDirection(LEFT, -dx);
            updateMenuDirection(RIGHT, dx);
            return;
        }

        // the pad's own dead zone is 0.3 of the radius in CapturePad; below it the stick is
        // centred, and the knob still follows the thumb so the pad feels alive
        if (length < STICK_DEAD) {
            setAxis(AXIS_LEFT_X, 0);
            setAxis(AXIS_LEFT_Y, 0);
            return;
        }
        setAxis(AXIS_LEFT_X, (int) (shownX * 32767f));
        setAxis(AXIS_LEFT_Y, (int) (shownY * 32767f));
    }

    private void updateLook(float x, float y) {
        // Drag-to-look: only the distance moved since the last event is the camera's
        // travel. run() sends it as relative mouse motion once an animation frame, so a
        // quick swipe turns further than a slow one and a resting thumb stops the camera.
        float dx = x - lookLastX;
        float dy = y - lookLastY;
        lookLastX = x;
        lookLastY = y;
        if (invertLookX)
            dx = -dx;
        if (invertLookY)
            dy = -dy;
        lookAccX += dx;
        lookAccY += dy;
    }

    private void beginLook(float x, float y) {
        lookLastX = x;
        lookLastY = y;
        lookAccX = lookAccY = 0f;
        mouseRemX = mouseRemY = 0f;
        if (!lookTicking) {
            lookTicking = true;
            postOnAnimation(this);
        }
    }

    /** One animation frame of the camera drag. */
    @Override
    public void run() {
        if (lookPointer == -1) {
            lookTicking = false;
            return;
        }
        // This frame's drag, as relative mouse motion. The game's mouse camera turns a
        // pixel of mouse at a time, so quick swipes and slow ones behave the same way
        // they do on the PC.
        sendLookMouse(lookAccX, lookAccY);
        lookAccX = lookAccY = 0f;
        postOnAnimation(this);
    }

    /**
     * The game's third-person camera reads the mouse, not the right stick: hand it the
     * drag as whole mouse counts, keeping the fraction for the next frame. The PC's
     * camera code takes mouse Y with its sign opposite to the screen's, so it is
     * flipped here (the launcher's invert switches have already been applied).
     */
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

    private void setAxis(int axis, int value) {
        // only send a change: SDL's event queue and the game's pad code both read these, and
        // a stream of identical values would keep the event thread busy
        if (axis == AXIS_LEFT_X) {
            if (leftAxisX == value)
                return;
            leftAxisX = value;
        } else if (axis == AXIS_LEFT_Y) {
            if (leftAxisY == value)
                return;
            leftAxisY = value;
        } else if (axis == AXIS_RIGHT_X) {
            if (rightAxisX == value)
                return;
            rightAxisX = value;
        } else if (axis == AXIS_RIGHT_Y) {
            if (rightAxisY == value)
                return;
            rightAxisY = value;
        } else if (axis == AXIS_TRIGGER_LEFT) {
            if (leftTrigger == value)
                return;
            leftTrigger = value;
        } else if (axis == AXIS_TRIGGER_RIGHT) {
            if (rightTrigger == value)
                return;
            rightTrigger = value;
        }
        nativePadAxis(axis, value);
    }

    private void updateMenuDirection(int direction, float amount) {
        // hysteresis, so a thumb resting on a threshold doesn't scroll a menu forever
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

    /** Releases everything: called when the game pauses, loses focus, or opens a menu. */
    public void releaseAll() {
        if (aiming)
            setAiming(false);
        for (Control c : controls) {
            if (c.pointerId != -1 || c.pressed) {
                release(c);
                c.pointerId = -1;
            }
        }
        releaseStick();
        releaseLook();
        tapPointer = -1;
        for (int d = 0; d < 4; d++)
            setMenuDirection(d, false);
        setAxis(AXIS_TRIGGER_LEFT, TRIGGER_RELEASED);
        setAxis(AXIS_TRIGGER_RIGHT, TRIGGER_RELEASED);
        invalidate();
    }
}
