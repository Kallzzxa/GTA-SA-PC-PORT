package mu.alma.gtasa.port;

/** Keys and defaults shared by the launcher and the game activity. */
final class LauncherSettings {
    static final String PREFS = "launcher";

    static final String KEY_DIR = "game_dir";
    static final String KEY_RESOLUTION = "resolution";
    static final String KEY_FULLSCREEN = "fullscreen";
    static final String KEY_RENDERER = "renderer";
    static final String KEY_CONTROLS = "show_controls";
    static final String KEY_FPS = "fps_counter";
    static final String KEY_AUDIO = "audio";
    static final String KEY_CONTROL_SCALE = "control_scale";
    static final String KEY_CONTROL_OPACITY = "control_opacity";
    static final String KEY_LOOK_SENSITIVITY = "look_sensitivity";
    static final String KEY_LOOK_INVERT_X = "look_invert_x";
    static final String KEY_LOOK_INVERT_Y = "look_invert_y";
    static final String KEY_SHADOWS = "shadows";
    static final String KEY_FRAME_LIMIT = "frame_limit";
    static final String KEY_HUD_SCALE = "hud_scale";
    static final String KEY_STEER_MODE = "steer_mode";
    static final String KEY_AIM_MODE = "aim_mode";
    static final String KEY_CROUCH_BUTTON = "crouch_button";

    static final String DEFAULT_DIR = "/storage/emulated/0/GTA-SA";
    static final String DEFAULT_SHADOWS = "low";
    // 60 is the stable default; "0" is unlimited (the game's own limiter defaults to 30,
    // which capped the upstream build at 30 FPS with no launcher setting to change it)
    static final String DEFAULT_FRAME_LIMIT = "60";
    // 130% restores the HUD's old presence: 1.0.7's proportional scale un-stretched the
    // radar but shrank every element's width to 2.41/3.75 of the stretched original
    static final String DEFAULT_HUD_SCALE = "1.30";
    static final String DEFAULT_STEER_MODE = "digital";
    static final String DEFAULT_AIM_MODE = "lockon";
    static final String RENDERER = "gles2";

    private LauncherSettings() {
    }
}
