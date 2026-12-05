package mod.azure.atomicdawn.terminal.action;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import mod.azure.atomicdawn.pipboy.location.Waypoint;
import mod.azure.atomicdawn.terminal.integration.TerminalHolotapeBridge;
import mod.azure.atomicdawn.terminal.integration.TerminalPipBoyBridge;
import mod.azure.atomicdawn.terminal.session.TerminalRecords;

public final class PipBoyDiscoveryAction implements TerminalAction<PipBoyDiscoveryAction.Config> {

    public record Config(
        Optional<Identifier> holotape,
        Optional<String> waypoint,
        String waypointName,
        int color
    ) implements TerminalActionConfig {

        public static final MapCodec<Config> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                Identifier.CODEC.optionalFieldOf("holotape").forGetter(Config::holotape),
                Codec.STRING.optionalFieldOf("waypoint").forGetter(Config::waypoint),
                Codec.STRING.optionalFieldOf("waypoint_name", "").forGetter(Config::waypointName),
                Codec.intRange(0, Waypoint.COLORS.length - 1).optionalFieldOf("color", 0).forGetter(Config::color)
            ).apply(instance, Config::new)
        );

        @Override
        public TerminalActionType<?> type() {
            return TerminalActionRegistry.PIPBOY_DISCOVERY;
        }

        @Override
        public List<String> targets() {
            return waypoint.map(List::of).orElse(List.of());
        }

        @Override
        public void validate(Consumer<String> errors) {
            if (holotape.isEmpty() && waypoint.isEmpty()) {
                errors.accept("needs a 'holotape' and/or a 'waypoint' target");
            }
            if (waypointName.length() > 32) {
                errors.accept("waypoint_name exceeds 32 characters");
            }
        }
    }

    @Override
    public TerminalActionResult execute(TerminalActionContext context, Config config) {
        var player = context.player();
        var once = context.onceKey();
        if (TerminalRecords.hasFired(player, once)) {
            return TerminalActionResult.failure("terminal.atomicdawn.action.already_done");
        }
        var waypoint = config.waypoint().flatMap(context::resolve);
        if (config.waypoint().isPresent()) {
            if (waypoint.isEmpty()) {
                return TerminalActionResult.failure("terminal.atomicdawn.action.unbound", config.waypoint().get());
            }
            if (!waypoint.get().dimension().equals(player.level().dimension())) {
                return TerminalActionResult.failure("terminal.atomicdawn.action.unavailable");
            }
        }
        if (config.holotape().isPresent() && !TerminalHolotapeBridge.collect(player, config.holotape().get())) {
            return TerminalActionResult.failure("terminal.atomicdawn.action.unavailable");
        }
        waypoint.ifPresent(
            pos -> TerminalPipBoyBridge.addWaypoint(
                player,
                pos.pos(),
                config.waypointName().isBlank() ? config.waypoint().orElse("") : config.waypointName(),
                config.color()
            )
        );
        TerminalRecords.markFired(player, once);
        context.audit("pip-boy discovery");
        return TerminalActionResult.success("terminal.atomicdawn.action.discovery");
    }
}
