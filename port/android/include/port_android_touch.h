#ifndef PORT_ANDROID_TOUCH_H
#define PORT_ANDROID_TOUCH_H

#ifdef __cplusplus
extern "C" {
#endif

/* Game -> Android overlay snapshot flags (matching gtasa-android-matching widgets) */
#define PORT_TOUCH_IN_VEHICLE          (1 << 0)
#define PORT_TOUCH_FRONTEND            (1 << 1)
#define PORT_TOUCH_MAP_SCREEN          (1 << 2)
#define PORT_TOUCH_CONVERSATION        (1 << 3)
#define PORT_TOUCH_IN_GAME             (1 << 4)
#define PORT_TOUCH_NEAR_VEHICLE        (1 << 5)
#define PORT_TOUCH_CUTSCENE            (1 << 6)
#define PORT_TOUCH_SWIMMING            (1 << 7)
#define PORT_TOUCH_UNDERWATER          (1 << 8)
#define PORT_TOUCH_JETPACK             (1 << 9)
#define PORT_TOUCH_TARGETING           (1 << 10)
#define PORT_TOUCH_USES_TARGET_BTN     (1 << 11)
#define PORT_TOUCH_ZOOM_WEAPON         (1 << 12)
#define PORT_TOUCH_CAN_DRIVEBY         (1 << 13)
#define PORT_TOUCH_HAS_CAR_GUN         (1 << 14)
#define PORT_TOUCH_HAS_AIR_GUN         (1 << 15)
#define PORT_TOUCH_HAS_ROCKETS         (1 << 16)
#define PORT_TOUCH_HAS_HYDRAULICS      (1 << 17)
#define PORT_TOUCH_HAS_NITRO           (1 << 18)
#define PORT_TOUCH_IS_BIKE_OR_BMX      (1 << 19)
#define PORT_TOUCH_IS_AIRCRAFT_OR_BOAT (1 << 20)
#define PORT_TOUCH_PARACHUTING         (1 << 21)
#define PORT_TOUCH_CAN_HORN            (1 << 22)
#define PORT_TOUCH_IS_DUCKING          (1 << 23)
#define PORT_TOUCH_DISABLED            (1 << 24)
#define PORT_TOUCH_VEHICLE_PASSENGER   (1 << 25)

/* Enter-car widget icon indices (CWidgetButtonEnterCar::SetEnterCarVehicleType) */
#define PORT_ENTER_ICON_CAR          0
#define PORT_ENTER_ICON_BIKE         1
#define PORT_ENTER_ICON_BICYCLE      2
#define PORT_ENTER_ICON_CHOPPER      3
#define PORT_ENTER_ICON_PLANE        4
#define PORT_ENTER_ICON_BOAT         5
#define PORT_ENTER_ICON_MONSTERTRUCK 6
#define PORT_ENTER_ICON_TRAIN        7
#define PORT_ENTER_ICON_HYDRAULICS   8
#define PORT_ENTER_ICON_JETPACK      9

/* Android -> Game continuous held button mask */
#define PORT_INPUT_ATTACK              (1 << 0)
#define PORT_INPUT_TARGET              (1 << 1)
#define PORT_INPUT_VC_SHOOT            (1 << 2)
#define PORT_INPUT_SPRINT              (1 << 3)
#define PORT_INPUT_ACCELERATE          (1 << 4)
#define PORT_INPUT_BRAKE               (1 << 5)
#define PORT_INPUT_HANDBRAKE           (1 << 6)
#define PORT_INPUT_STEER_LEFT          (1 << 7)
#define PORT_INPUT_STEER_RIGHT         (1 << 8)
#define PORT_INPUT_HORN                (1 << 9)
#define PORT_INPUT_CAR_SHOOT           (1 << 10)
#define PORT_INPUT_AIR_GUN             (1 << 11)
#define PORT_INPUT_SHOOT_LEFT          (1 << 12)
#define PORT_INPUT_SHOOT_RIGHT         (1 << 13)
#define PORT_INPUT_ZOOM_IN             (1 << 14)
#define PORT_INPUT_ZOOM_OUT            (1 << 15)
#define PORT_INPUT_LOOK_BEHIND         (1 << 16)
#define PORT_INPUT_VITAL_STATS         (1 << 17)
#define PORT_INPUT_ENTER_CAR           (1 << 18)
#define PORT_INPUT_NITRO               (1 << 19)
#define PORT_INPUT_CROUCH              (1 << 20)
#define PORT_INPUT_PED_MOVE_ACTIVE     (1 << 21)
#define PORT_INPUT_STEER_ANALOG_ACTIVE (1 << 22)
#define PORT_INPUT_YES                 (1 << 23)
#define PORT_INPUT_NO                  (1 << 24)
#define PORT_INPUT_HYDRAULICS          (1 << 25)
#define PORT_INPUT_ROCKET              (1 << 26)
#define PORT_INPUT_ACTIVE              (1 << 30)

#define PORT_AIM_LOCK_ON  0
#define PORT_AIM_FREE_AIM 1

#define PORT_STEER_DIGITAL 0
#define PORT_STEER_ANALOG  1

/* Discrete event pulse IDs passed from TouchControlsView.nativeTouchPulse */
#define PORT_PULSE_ATTACK_TAP          1
#define PORT_PULSE_ATTACK_DOUBLE_TAP   2
#define PORT_PULSE_PED_MOVE_DOUBLE_TAP 3
#define PORT_PULSE_SPRINT_DOUBLE_TAP   4
#define PORT_PULSE_CROUCH_TAP          5
#define PORT_PULSE_DIVE_TAP            6
#define PORT_PULSE_ENTER_CAR_TAP       7
#define PORT_PULSE_ACCEL_DOUBLE_TAP    8
#define PORT_PULSE_BRAKE_DOUBLE_TAP    9
#define PORT_PULSE_TARGET_TAP          10
#define PORT_PULSE_VC_SHOOT_TAP        11
#define PORT_PULSE_CAM_TOGGLE_TAP      12
#define PORT_PULSE_SKIP_CUTSCENE_TAP   13
#define PORT_PULSE_SWAP_WEAPON_LEFT    14
#define PORT_PULSE_SWAP_WEAPON_RIGHT   15
#define PORT_PULSE_RADIO_NEXT          16
#define PORT_PULSE_RADIO_PREV          17
#define PORT_PULSE_SHIFT_TARGET_LEFT   18
#define PORT_PULSE_SHIFT_TARGET_RIGHT  19
#define PORT_PULSE_YES_TAP             20
#define PORT_PULSE_NO_TAP              21
#define PORT_PULSE_ROCKET_TAP          22
#define PORT_PULSE_HYDRAULICS_TAP      23

typedef struct PortAndroidTouchSnapshot {
    int flags;
    int weaponType;
    int enterCarIcon;
    int enterCarHasArrow;
    float enterCarAngle;
    float sprintEnergy;
    float vehicleSpeed;
} PortAndroidTouchSnapshot;

typedef struct PortAndroidTouchRawInput {
    int heldMask;
    int pedMoveX;
    int pedMoveY;
    int steerX;
    int steerY;
    int aimMode;
    int steerMode;
    int seqAttackTap;
    int seqAttackDoubleTap;
    int seqPedMoveDoubleTap;
    int seqSprintDoubleTap;
    int seqCrouchTap;
    int seqDiveTap;
    int seqEnterCarTap;
    int seqAccelerateDoubleTap;
    int seqBrakeDoubleTap;
    int seqTargetTap;
    int seqVcShootTap;
    int seqCamToggleTap;
    int seqSkipCutsceneTap;
    int seqSwapWeaponLeft;
    int seqSwapWeaponRight;
    int seqRadioNext;
    int seqRadioPrev;
    int seqShiftTargetLeft;
    int seqShiftTargetRight;
    int seqTapToTarget;
    float tapToTargetX;
    float tapToTargetY;
    int seqYesTap;
    int seqNoTap;
    int seqRocketTap;
    int seqHydraulicsTap;
} PortAndroidTouchRawInput;

typedef struct PortAndroidTouchFrame {
    int active;
    int held;
    int prevHeld;
    int pedMoveX;
    int pedMoveY;
    int steerX;
    int steerY;
    int aimMode;
    int steerMode;
    int justAttackTap;
    int justAttackDoubleTap;
    int justPedMoveDoubleTap;
    int justSprintDoubleTap;
    int justCrouchTap;
    int justDiveTap;
    int justEnterCarTap;
    int justAccelerateDoubleTap;
    int justBrakeDoubleTap;
    int justTargetTap;
    int justVcShootTap;
    int justCamToggleTap;
    int justSkipCutsceneTap;
    int justSwapWeaponLeft;
    int justSwapWeaponRight;
    int justRadioNext;
    int justRadioPrev;
    int justShiftTargetLeft;
    int justShiftTargetRight;
    int justTapToTarget;
    float tapToTargetX;
    float tapToTargetY;
    int justYesTap;
    int justNoTap;
    int justRocketTap;
    int justHydraulicsTap;
} PortAndroidTouchFrame;

extern PortAndroidTouchSnapshot gPortTouchSnapshot;
extern PortAndroidTouchRawInput gPortTouchRaw;
extern PortAndroidTouchFrame gPortTouchFrame;

void PortTouchGetSnapshot(PortAndroidTouchSnapshot *out);
void PortTouchBeginFrame(void);
void PortTouchPostTapToTarget(float normX, float normY);

#ifdef __cplusplus
}
#endif

#endif
