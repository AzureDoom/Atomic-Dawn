package mod.azure.atomicdawn.npc.wasteland;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.BooleanArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import org.jetbrains.annotations.Nullable;

import mod.azure.atomicdawn.helper.ADEntityUtil;
import mod.azure.atomicdawn.registry.ADEntities;

public final class WastelandCommands {

    private static final int AHEAD = 6;

    private WastelandCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
            Commands.literal("atomicdawn")
                .requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
                .then(
                    Commands.literal("wasteland")
                        .then(
                            Commands.literal("patrol")
                                .then(
                                    type().executes(context -> patrol(context, -1, null))
                                        .then(
                                            Commands.argument("size", IntegerArgument.integer(1, 16))
                                                .executes(
                                                    context -> patrol(
                                                        context,
                                                        IntegerArgument.getInteger(context, "size"),
                                                        null
                                                    )
                                                )
                                                .then(
                                                    Commands.argument("leader_power_armor", BooleanArgument.bool())
                                                        .executes(
                                                            context -> patrol(
                                                                context,
                                                                IntegerArgument.getInteger(context, "size"),
                                                                BooleanArgument.getBool(context, "leader_power_armor")
                                                            )
                                                        )
                                                )
                                        )
                                )
                        )
                        .then(
                            Commands.literal("spawn")
                                .then(
                                    type().executes(context -> spawn(context, null))
                                        .then(
                                            Commands.argument("power_armor", BooleanArgument.bool())
                                                .executes(
                                                    context -> spawn(
                                                        context,
                                                        Boolean.valueOf(
                                                            BooleanArgument.getBool(context, "power_armor")
                                                        )
                                                    )
                                                )
                                        )
                                )
                        )
                )
        );
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> type() {
        return Commands.argument("type", StringArgument.word())
            .suggests(
                SuggestionProviders.serverOnly(
                    (server, ignored, builder) -> SuggestionContext.suggest(WastelandArchetype.COMMAND_NAMES, builder)
                )
            );
    }

    @Nullable
    private static WastelandArchetype archetype(CommandContext<CommandSourceStack> context) {
        var name = StringArgument.getString(context, "type");
        var archetype = WastelandArchetype.byName(name);
        if (archetype == null) {
            context.getSource()
                .sendFailure(
                    Component.translatable(
                        "commands.atomicdawn.wasteland.unknown",
                        name,
                        String.join(", ", WastelandArchetype.COMMAND_NAMES)
                    )
                );
        }
        return archetype;
    }

    private static BlockPos ahead(ServerLevel level, ServerPlayer player) {
        var yaw = player.getYRot() * Mth.DEG_TO_RAD;
        var x = Mth.floor(player.getX() - Mth.sin(yaw) * AHEAD);
        var z = Mth.floor(player.getZ() + Mth.cos(yaw) * AHEAD);
        var surface = WastelandPatrols.surface(level, x, z);
        if (surface != null && Math.abs(surface.getY() - player.getBlockY()) <= 6) {
            return surface;
        }
        return player.blockPosition();
    }

    private static int patrol(
        CommandContext<CommandSourceStack> context,
        int size,
        @Nullable Boolean leaderArmor
    ) throws CommandSyntaxException {
        var player = context.getSource().getPlayerOrException();
        var archetype = archetype(context);
        if (archetype == null) {
            return 0;
        }
        var patrols = WastelandSettings.patrols(archetype);
        var level = context.getSource().getLevel();
        var random = level.getRandom();
        var count = size > 0 ? size : patrols.groupMin() + random.nextInt(patrols.groupMax() - patrols.groupMin() + 1);
        var spawned = WastelandPatrols.spawnGroup(
            level,
            archetype,
            ahead(level, player),
            count,
            random,
            leaderArmor,
            EntitySpawnReason.COMMAND
        );
        if (spawned <= 0) {
            context.getSource().sendFailure(Component.translatable("commands.atomicdawn.wasteland.failed"));
            return 0;
        }
        context.getSource()
            .sendSuccess(
                () -> Component.translatable(
                    "commands.atomicdawn.wasteland.patrol",
                    spawned,
                    Component.translatable(archetype.translationKey())
                ),
                true
            );
        return spawned;
    }

    private static int spawn(
        CommandContext<CommandSourceStack> context,
        @Nullable Boolean powerArmor
    ) throws CommandSyntaxException {
        var player = context.getSource().getPlayerOrException();
        var archetype = archetype(context);
        if (archetype == null) {
            return 0;
        }
        var level = context.getSource().getLevel();
        var pos = ahead(level, player);
        var npc = ADEntityUtil.create(ADEntities.human(archetype), level, EntitySpawnReason.COMMAND);
        if (npc == null) {
            context.getSource().sendFailure(Component.translatable("commands.atomicdawn.wasteland.failed"));
            return 0;
        }
        var yaw = player.getYRot() + 180F;
        npc.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        npc.setYRot(yaw);
        npc.setYHeadRot(yaw);
        npc.yBodyRot = yaw;
        if (powerArmor != null) {
            npc.setPendingPowerArmor(powerArmor);
        }
        npc.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.COMMAND, null);
        level.addFreshEntity(npc);
        if (powerArmor != null && powerArmor && !archetype.canWearPowerArmor()) {
            context.getSource()
                .sendSuccess(() -> Component.translatable("commands.atomicdawn.wasteland.no_power_armor"), false);
        }
        context.getSource()
            .sendSuccess(
                () -> Component.translatable(
                    "commands.atomicdawn.wasteland.spawn",
                    npc.getDisplayName(),
                    Component.translatable(archetype.translationKey())
                ),
                true
            );
        return 1;
    }
}
