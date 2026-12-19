package mod.azure.atomicdawn.entity.deathclaw;

public enum DeathclawState {

    IDLE("idle"),
    WALK("walk"),
    RUN("run"),
    LIMP("limp"),
    LIMP_RIGHT("limp_right"),
    CROUCH_IDLE("crouch_idle"),
    CROUCH_WALK("crouch_walk"),
    DEAD("death");

    private static final DeathclawState[] VALUES = values();

    private final String animation;

    DeathclawState(String animation) {
        this.animation = "animation.deathclaw." + animation;
    }

    public String animation() {
        return animation;
    }

    public static DeathclawState byIndex(int index) {
        return index >= 0 && index < VALUES.length ? VALUES[index] : IDLE;
    }
}
