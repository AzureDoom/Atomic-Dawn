package mod.azure.atomicdawn.entity.deathclaw;

import mod.azure.azurelib.animation.dispatch.command.AzCommand;
import mod.azure.azurelib.animation.dispatch.command.sequence.AzSequence;
import mod.azure.azurelib.animation.play_behavior.AzPlayBehaviors;
import net.minecraft.world.entity.Entity;

import java.util.EnumMap;
import java.util.Map;

public final class DeathclawAnimations {

    public static final String BASE = "base";

    public static final String ACTION = "action";

    private static final Map<DeathclawState, AzCommand> STATES = new EnumMap<>(DeathclawState.class);

    private static final Map<DeathclawAction, AzCommand> ACTIONS = new EnumMap<>(DeathclawAction.class);

    static {
        for (var state : DeathclawState.values()) {
            STATES.put(
                state,
                AzCommand.create(
                    BASE,
                    state.animation(),
                    state == DeathclawState.DEAD ? AzPlayBehaviors.HOLD_ON_LAST_FRAME : AzPlayBehaviors.LOOP
                )
            );
        }
        for (var action : DeathclawAction.values()) {
            if (action == DeathclawAction.NONE) {
                ACTIONS.put(action, AzCommand.controllerBuilder().cancel(ACTION).build());
                continue;
            }
            ACTIONS.put(
                action,
                AzCommand.controllerBuilder()
                    .cancel(ACTION)
                    .playSequence(ACTION, AzSequence.builder().play(action.animation()).build())
                    .build()
            );
        }
    }

    private DeathclawAnimations() {}

    public static void state(Entity entity, DeathclawState state) {
        STATES.get(state).sendForEntity(entity);
    }

    public static void action(Entity entity, DeathclawAction action) {
        ACTIONS.get(action).sendForEntity(entity);
    }
}
