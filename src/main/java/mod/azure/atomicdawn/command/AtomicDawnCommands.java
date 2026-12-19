package mod.azure.atomicdawn.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;

import mod.azure.atomicdawn.helper.ADRegistryUtil;
import mod.azure.atomicdawn.special.SpecialService;

public final class AtomicDawnCommands {

    private AtomicDawnCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
            Commands.literal("atomicdawn")
                .requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
                .then(
                    Commands.literal("special")
                        .then(
                            Commands.argument("player", EntityArgument.player())
                                .then(
                                    Commands.literal("xp")
                                        .then(
                                            Commands.argument("amount", IntegerArgument.integer(1))
                                                .executes(context -> {
                                                    var player = player(context);
                                                    SpecialService.addXp(
                                                        player,
                                                        IntegerArgument.getInteger(context, "amount")
                                                    );
                                                    return feedback(context, "xp", player);
                                                })
                                        )
                                )
                                .then(
                                    Commands.literal("perkpicks")
                                        .then(
                                            Commands.argument("amount", IntegerArgument.integer(1, 1000))
                                                .executes(context -> {
                                                    var player = player(context);
                                                    SpecialService.grantPerkPicks(
                                                        player,
                                                        IntegerArgument.getInteger(context, "amount")
                                                    );
                                                    return feedback(context, "perkpicks", player);
                                                })
                                        )
                                )
                                .then(
                                    Commands.literal("grant")
                                        .then(
                                            Commands.argument("perk", StringArgument.string())
                                                .then(
                                                    Commands.argument("rank", IntegerArgument.integer(1, 10))
                                                        .executes(context -> {
                                                            var player = player(context);
                                                            var id = ADRegistryUtil.tryParse(
                                                                StringArgument.getString(context, "perk")
                                                            );
                                                            if (
                                                                id == null || !SpecialService.grantPerk(
                                                                    player,
                                                                    id,
                                                                    IntegerArgument.getInteger(context, "rank")
                                                                )
                                                            ) {
                                                                context.getSource()
                                                                    .sendFailure(
                                                                        Component.translatable(
                                                                            "commands.atomicdawn.special.unknown_perk"
                                                                        )
                                                                    );
                                                                return 0;
                                                            }
                                                            return feedback(context, "grant", player);
                                                        })
                                                )
                                        )
                                )
                                .then(
                                    Commands.literal("coins")
                                        .then(
                                            Commands.argument("amount", IntegerArgument.integer(1, 1_000_000))
                                                .executes(context -> {
                                                    var player = player(context);
                                                    SpecialService.grantLegendaryCoins(
                                                        player,
                                                        IntegerArgument.getInteger(context, "amount")
                                                    );
                                                    return feedback(context, "coins", player);
                                                })
                                        )
                                )
                                .then(
                                    Commands.literal("legendary")
                                        .then(
                                            Commands.argument("perk", StringArgument.string())
                                                .then(
                                                    Commands.argument("rank", IntegerArgument.integer(1, 8))
                                                        .executes(context -> {
                                                            var player = player(context);
                                                            var id = ADRegistryUtil.tryParse(
                                                                StringArgument.getString(context, "perk")
                                                            );
                                                            if (
                                                                id == null || !SpecialService.grantLegendary(
                                                                    player,
                                                                    id,
                                                                    IntegerArgument.getInteger(context, "rank")
                                                                )
                                                            ) {
                                                                context.getSource()
                                                                    .sendFailure(
                                                                        Component.translatable(
                                                                            "commands.atomicdawn.special.unknown_perk"
                                                                        )
                                                                    );
                                                                return 0;
                                                            }
                                                            return feedback(context, "legendary", player);
                                                        })
                                                )
                                        )
                                )
                                .then(Commands.literal("respec").executes(context -> {
                                    var player = player(context);
                                    SpecialService.respec(player);
                                    return feedback(context, "respec", player);
                                }))
                                .then(Commands.literal("reset").executes(context -> {
                                    var player = player(context);
                                    SpecialService.reset(player);
                                    return feedback(context, "reset", player);
                                }))
                        )
                )
        );
    }

    private static ServerPlayer player(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        return EntityArgument.getPlayer(context, "player");
    }

    private static int feedback(CommandContext<CommandSourceStack> context, String key, ServerPlayer player) {
        context.getSource()
            .sendSuccess(
                () -> Component.translatable("commands.atomicdawn.special." + key, player.getDisplayName()),
                true
            );
        return 1;
    }
}
