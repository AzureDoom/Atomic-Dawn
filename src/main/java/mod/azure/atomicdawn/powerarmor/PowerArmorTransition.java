package mod.azure.atomicdawn.powerarmor;

public enum PowerArmorTransition {

    NONE(0),
    ENTERING(84),
    EXITING(48),
    CORE_INSERT(25),
    LANDING(36);

    public static final int ENTER_SOUND_TICK = 12;

    public static final int STEP_IN_SOUND_TICK = 57;

    public static final int EXIT_DISMOUNT_TICK = 30;

    public static final int CORE_SOUND_TICK = 16;

    private static final PowerArmorTransition[] VALUES = values();

    private final int duration;

    PowerArmorTransition(int duration) {
        this.duration = duration;
    }

    public int duration() {
        return duration;
    }

    public static PowerArmorTransition byIndex(int index) {
        return index < 0 || index >= VALUES.length ? NONE : VALUES[index];
    }
}
