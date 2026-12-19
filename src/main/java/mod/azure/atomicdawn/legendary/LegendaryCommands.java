package mod.azure.atomicdawn.legendary;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

import mod.azure.atomicdawn.helper.ADEntityUtil;

@SuppressWarnings("unused")
public final class LegendaryCommands {

    private LegendaryCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
            Commands.literal("atomicdawn")
                .requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
                .then(
                    Commands.literal("legendary")
                        .then(
                            Commands.literal("set")
                                .then(
                                    Commands.argument("entity", EntityArgument.entity())
                                        .then(
                                            Commands.argument(
                                                "rank",
                                                IntegerArgument.integer(0, LegendaryRank.MAX_STARS)
                                            )
                                                .executes(LegendaryCommands::set)
                                        )
                                )
                        )
                        .then(
                            Commands.literal("get")
                                .then(
                                    Commands.argument("entity", EntityArgument.entity())
                                        .executes(LegendaryCommands::get)
                                )
                        )
                        .then(
                            Commands.literal("clear")
                                .then(
                                    Commands.argument("entity", EntityArgument.entity())
                                        .executes(LegendaryCommands::clear)
                                )
                        )
                        .then(
                            Commands.literal("spawn")
                                .then(
                                    Commands.argument("entity_type", IdentifierArgument.id())
                                        .suggests(
                                            SuggestionProviders.serverOnly(
                                                (server, context, builder) -> SuggestionContext.suggestResource(
                                                    BuiltInRegistries.ENTITY_TYPE.keySet(),
                                                    builder
                                                )
                                            )
                                        )
                                        .then(
                                            Commands.argument(
                                                "rank",
                                                IntegerArgument.integer(0, LegendaryRank.MAX_STARS)
                                            )
                                                .executes(LegendaryCommands::spawn)
                                        )
                                )
                        )
                )
        );
    }

    private static LivingEntity living(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        var entity = EntityArgument.getEntity(context, "entity");
        if (entity instanceof LivingEntity living) {
            return living;
        }
        context.getSource().sendFailure(Component.translatable("commands.atomicdawn.legendary.not_living"));
        return null;
    }

    private static int set(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        var entity = living(context);
        if (entity == null) {
            return 0;
        }
        var rank = LegendaryRank.of(IntegerArgument.getInteger(context, "rank"));
        LegendaryService.forceRank(entity, rank);
        context.getSource()
            .sendSuccess(
                () -> Component.translatable(
                    "commands.atomicdawn.legendary.set",
                    entity.getDisplayName(),
                    rank.stars()
                ),
                true
            );
        return 1;
    }

    private static int clear(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        var entity = living(context);
        if (entity == null) {
            return 0;
        }
        LegendaryService.forceRank(entity, LegendaryRank.NONE);
        context.getSource()
            .sendSuccess(
                () -> Component.translatable("commands.atomicdawn.legendary.clear", entity.getDisplayName()),
                true
            );
        return 1;
    }

    private static int get(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        var entity = living(context);
        if (entity == null) {
            return 0;
        }
        var data = LegendaryService.data(entity);
        var rank = data.legendaryRank();
        MutableComponent abilities = Component.empty();
        var active = LegendaryAbility.active(entity);
        if (active.isEmpty()) {
            abilities.append(Component.translatable("commands.atomicdawn.legendary.no_abilities"));
        }
        for (var i = 0; i < active.size(); i++) {
            if (i > 0) {
                abilities.append(", ");
            }
            abilities.append(Component.translatable(active.get(i).translationKey()));
        }
        context.getSource()
            .sendSuccess(
                () -> Component.translatable(
                    "commands.atomicdawn.legendary.get",
                    entity.getDisplayName(),
                    rank.stars(),
                    String.format("%.2f", rank.healthMultiplier()),
                    String.format("%.2f", rank.damageMultiplier()),
                    abilities,
                    String.valueOf(data.initialized()),
                    String.valueOf(data.rewardClaimed())
                ),
                false
            );
        return rank.stars();
    }

    private static int spawn(CommandContext<CommandSourceStack> context) {
        var source = context.getSource();
        var id = IdentifierArgument.getId(context, "entity_type");
        var type = BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
        var level = source.getLevel();

        @Nullable
        Entity entity = type == null
            ? null
            : ADEntityUtil.create(type, level, EntitySpawnReason.COMMAND);

        if (!(entity instanceof Mob mob)) {
            if (entity != null) {
                entity.discard();
            }

            source.sendFailure(Component.translatable("commands.atomicdawn.legendary.unknown_entity", id.toString()));
            return 0;
        }

        var position = source.getPosition();
        mob.setPos(position.x, position.y, position.z);

        EventHooks.finalizeMobSpawn(
            mob,
            level,
            level.getCurrentDifficultyAt(mob.blockPosition()),
            EntitySpawnReason.COMMAND,
            null
        );

        var rank = LegendaryRank.of(IntegerArgument.getInteger(context, "rank"));
        LegendaryService.assign(mob, rank, true);

        if (!level.addFreshEntity(mob)) {
            source.sendFailure(Component.translatable("commands.atomicdawn.legendary.unknown_entity", id.toString()));
            return 0;
        }

        source.sendSuccess(
            () -> Component.translatable("commands.atomicdawn.legendary.spawn", mob.getDisplayName(), rank.stars()),
            true
        );

        return 1;
    }
}
