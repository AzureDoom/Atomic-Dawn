package mod.azure.atomicdawn.entity.deathclaw;

import net.minecraft.util.RandomSource;

public enum DeathclawAction {

    NONE("", 0),
    SWIPE_LEFT("attack_left", 12),
    SWIPE_RIGHT("attack_right", 12),
    COMBO("attack_combo", 24),
    BITE("attack_bite", 12),
    LUNGE("lunge", 20),
    STAGGER_LEG("stagger_leg", 24),
    STAGGER_LEG_RIGHT("stagger_leg_right", 24),
    HURT("hurt", 10),
    HURT_LEFT("hurt_left", 11),
    HURT_RIGHT("hurt_right", 11),
    IDLE_SNIFF("idle_sniff", 65),
    IDLE_LOOK_AROUND("idle_look_around", 74),
    IDLE_ROAR("idle_roar", 43),
    IDLE_CLAW_FLEX("idle_claw_flex", 49),
    IDLE_STOMP("idle_stomp", 24),
    IDLE_STOMP_LONG("idle_stomp_long", 39),
    IDLE_SCRAPE("idle_scrape", 65);

    private static final DeathclawAction[] VALUES = values();

    private static final DeathclawAction[] IDLES = {
        IDLE_SNIFF,
        IDLE_LOOK_AROUND,
        IDLE_ROAR,
        IDLE_CLAW_FLEX,
        IDLE_STOMP,
        IDLE_STOMP_LONG,
        IDLE_SCRAPE };

    private final String animation;

    private final int duration;

    DeathclawAction(String animation, int duration) {
        this.animation = animation.isEmpty() ? "" : "animation.deathclaw." + animation;
        this.duration = duration;
    }

    public String animation() {
        return animation;
    }

    public int duration() {
        return duration;
    }

    public boolean idle() {
        return ordinal() >= IDLE_SNIFF.ordinal();
    }

    public static DeathclawAction randomIdle(RandomSource random) {
        return IDLES[random.nextInt(IDLES.length)];
    }

    public static DeathclawAction byIndex(int index) {
        return index >= 0 && index < VALUES.length ? VALUES[index] : NONE;
    }
}
