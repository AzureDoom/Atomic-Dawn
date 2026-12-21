package mod.azure.atomicdawn.powerarmor;

import mod.azure.azurelib.animation.dispatch.command.AzCommand;
import mod.azure.azurelib.animation.dispatch.command.sequence.AzSequence;
import mod.azure.azurelib.animation.play_behavior.AzPlayBehaviors;
import net.minecraft.world.entity.Entity;

public final class PowerArmorAnimations {

    public static final String BASE = "base";

    private static final AzCommand IDLE = AzCommand.create(BASE, "idle", AzPlayBehaviors.LOOP);

    private static final AzCommand WALK = AzCommand.create(BASE, "walk", AzPlayBehaviors.LOOP);

    private static final AzCommand RUN = AzCommand.create(BASE, "run", AzPlayBehaviors.LOOP);

    private static final AzCommand CROUCH_IDLE = AzCommand.create(BASE, "crouch_idle", AzPlayBehaviors.LOOP);

    private static final AzCommand CROUCH_WALK = AzCommand.create(BASE, "crouch_walk", AzPlayBehaviors.LOOP);

    private static final AzCommand EMPTY = AzCommand.create(BASE, "empty", AzPlayBehaviors.LOOP);

    private static final AzCommand FALL = AzCommand.create(BASE, "fall", AzPlayBehaviors.LOOP);

    private static final AzCommand JUMP = sequence("jump", "fall");

    private static final AzCommand LAND_SOFT = sequence("land_soft", "idle");

    private static final AzCommand LANDING = sequence("landing", "idle");

    private static final AzCommand ENTER = sequence("enter", "idle");

    private static final AzCommand EXIT = sequence("exit", "empty");

    private static final AzCommand CORE_INSERT = sequence("core_insert", "empty");

    private static final AzCommand PUNCH = sequence("punch", "idle");

    private static final AzCommand PUNCH_LEFT = sequence("punch_left", "idle");

    private static final AzCommand PUNCH_FINISHER = sequence("punch_finisher", "idle");

    private PowerArmorAnimations() {}

    private static AzCommand sequence(String action, String loopAfter) {
        return AzCommand.controllerBuilder()
            .cancel(BASE)
            .playSequence(BASE, AzSequence.builder().play(action).then(loopAfter, AzPlayBehaviors.LOOP).build())
            .build();
    }

    public static void play(Entity entity, PowerArmorTransition transition) {
        switch (transition) {
            case ENTERING -> ENTER.sendForEntity(entity);
            case EXITING -> EXIT.sendForEntity(entity);
            case CORE_INSERT -> CORE_INSERT.sendForEntity(entity);
            case LANDING -> LANDING.sendForEntity(entity);
            case NONE -> {}
        }
    }

    public static void idle(Entity entity) {
        IDLE.sendForEntity(entity);
    }

    public static void walk(Entity entity) {
        WALK.sendForEntity(entity);
    }

    public static void run(Entity entity) {
        RUN.sendForEntity(entity);
    }

    public static void crouchIdle(Entity entity) {
        CROUCH_IDLE.sendForEntity(entity);
    }

    public static void crouchWalk(Entity entity) {
        CROUCH_WALK.sendForEntity(entity);
    }

    public static void empty(Entity entity) {
        EMPTY.sendForEntity(entity);
    }

    public static void fall(Entity entity) {
        FALL.sendForEntity(entity);
    }

    public static void jump(Entity entity) {
        JUMP.sendForEntity(entity);
    }

    public static void landSoft(Entity entity) {
        LAND_SOFT.sendForEntity(entity);
    }

    public static void punch(Entity entity, int step) {
        var command = switch (step) {
            case 1 -> PUNCH_LEFT;
            case 2 -> PUNCH_FINISHER;
            default -> PUNCH;
        };
        command.sendForEntity(entity);
    }
}
