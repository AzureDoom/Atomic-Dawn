package mod.azure.atomicdawn.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.BooleanArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import org.jetbrains.annotations.Nullable;

import mod.azure.atomicdawn.helper.ADRegistryUtil;
import mod.azure.atomicdawn.terminal.TerminalService;
import mod.azure.atomicdawn.terminal.block.TerminalBlockEntity;
import mod.azure.atomicdawn.terminal.definition.TerminalDefinitionManager;
import mod.azure.atomicdawn.terminal.session.TerminalSessionManager;

public final class TerminalCommands {

    private TerminalCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
            Commands.literal("atomicdawn")
                .requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
                .then(
                    Commands.literal("terminal")
                        .then(Commands.literal("list").executes(TerminalCommands::list))
                        .then(
                            Commands.literal("set")
                                .then(
                                    Commands.argument("pos", BlockPosArgument.blockPos())
                                        .then(
                                            Commands.argument("definition", StringArgument.greedyString())
                                                .suggests(
                                                    SuggestionProviders.serverOnly(
                                                        (server, ignored, builder) -> SuggestionContext.suggest(
                                                            TerminalDefinitionManager.ids()
                                                                .stream()
                                                                .map(Object::toString),
                                                            builder
                                                        )
                                                    )
                                                )
                                                .executes(TerminalCommands::set)
                                        )
                                )
                        )
                        .then(
                            Commands.literal("bind")
                                .then(
                                    Commands.argument("pos", BlockPosArgument.blockPos())
                                        .then(
                                            Commands.argument("name", StringArgument.word())
                                                .then(
                                                    Commands.argument("target", BlockPosArgument.blockPos())
                                                        .executes(TerminalCommands::bind)
                                                )
                                        )
                                )
                        )
                        .then(
                            Commands.literal("unbind")
                                .then(
                                    Commands.argument("pos", BlockPosArgument.blockPos())
                                        .then(
                                            Commands.argument("name", StringArgument.word())
                                                .executes(TerminalCommands::unbind)
                                        )
                                )
                        )
                        .then(
                            Commands.literal("power")
                                .then(
                                    Commands.argument("pos", BlockPosArgument.blockPos())
                                        .then(
                                            Commands.argument("powered", BooleanArgument.bool())
                                                .executes(TerminalCommands::power)
                                        )
                                )
                        )
                        .then(
                            Commands.literal("name")
                                .then(
                                    Commands.argument("pos", BlockPosArgument.blockPos())
                                        .executes(context -> rename(context, ""))
                                        .then(
                                            Commands.argument("name", StringArgument.greedyString())
                                                .executes(
                                                    context -> rename(
                                                        context,
                                                        StringArgument.getString(context, "name")
                                                    )
                                                )
                                        )
                                )
                        )
                        .then(posAction("clear", TerminalCommands::clear))
                        .then(posAction("reset", TerminalCommands::reset))
                        .then(posAction("info", TerminalCommands::info))
                )
        );
    }

    private static LiteralArgumentBuilder<CommandSourceStack> posAction(
        String name,
        Command<CommandSourceStack> command
    ) {
        return Commands.literal(name)
            .then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(command));
    }

    private static @Nullable TerminalBlockEntity terminal(
        CommandContext<CommandSourceStack> context
    ) throws CommandSyntaxException {
        var source = context.getSource();
        var pos = BlockPosArgument.getLoadedBlockPos(context, "pos");
        if (source.getLevel().getBlockEntity(pos) instanceof TerminalBlockEntity terminal) {
            return terminal;
        }
        source.sendFailure(Component.translatable("commands.atomicdawn.terminal.none"));
        return null;
    }

    private static int list(CommandContext<CommandSourceStack> context) {
        var ids = TerminalDefinitionManager.ids();
        context.getSource()
            .sendSuccess(
                () -> Component.translatable(
                    "commands.atomicdawn.terminal.list",
                    ids.size(),
                    String.join(", ", ids.stream().map(Object::toString).toList())
                ),
                false
            );
        return ids.size();
    }

    private static int set(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        var terminal = terminal(context);
        if (terminal == null) {
            return 0;
        }
        var source = context.getSource();
        var id = ADRegistryUtil.tryParse(StringArgument.getString(context, "definition").strip());
        if (id == null || TerminalDefinitionManager.get(id).isEmpty()) {
            source.sendFailure(Component.translatable("commands.atomicdawn.terminal.unknown_definition"));
            return 0;
        }
        terminal.setDefinitionId(id);
        TerminalSessionManager.invalidate(source.getLevel().dimension(), terminal.getBlockPos());
        source.sendSuccess(() -> Component.translatable("commands.atomicdawn.terminal.set", id.toString()), true);
        return 1;
    }

    private static int clear(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        var terminal = terminal(context);
        if (terminal == null) {
            return 0;
        }
        terminal.setDefinitionId(null);
        TerminalSessionManager.invalidate(context.getSource().getLevel().dimension(), terminal.getBlockPos());
        context.getSource().sendSuccess(() -> Component.translatable("commands.atomicdawn.terminal.cleared"), true);
        return 1;
    }

    private static int bind(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        var terminal = terminal(context);
        if (terminal == null) {
            return 0;
        }
        var source = context.getSource();
        var name = StringArgument.getString(context, "name");
        var target = BlockPosArgument.getLoadedBlockPos(context, "target");
        if (name.length() > 32 || !terminal.bind(name, GlobalPos.of(source.getLevel().dimension(), target))) {
            source.sendFailure(Component.translatable("commands.atomicdawn.terminal.bind_failed"));
            return 0;
        }
        source.sendSuccess(
            () -> Component.translatable(
                "commands.atomicdawn.terminal.bound",
                name,
                target.getX(),
                target.getY(),
                target.getZ()
            ),
            true
        );
        return 1;
    }

    private static int unbind(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        var terminal = terminal(context);
        if (terminal == null) {
            return 0;
        }
        var source = context.getSource();
        var name = StringArgument.getString(context, "name");
        if (!terminal.unbind(name)) {
            source.sendFailure(Component.translatable("commands.atomicdawn.terminal.not_bound", name));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("commands.atomicdawn.terminal.unbound", name), true);
        return 1;
    }

    private static int power(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        var terminal = terminal(context);
        if (terminal == null) {
            return 0;
        }
        var source = context.getSource();
        var powered = BooleanArgument.getBool(context, "powered");
        TerminalService.setPowered(source.getLevel(), terminal.getBlockPos(), powered);
        source.sendSuccess(
            () -> Component.translatable(
                powered ? "commands.atomicdawn.terminal.powered_on" : "commands.atomicdawn.terminal.powered_off"
            ),
            true
        );
        return 1;
    }

    private static int rename(CommandContext<CommandSourceStack> context, String name) throws CommandSyntaxException {
        var terminal = terminal(context);
        if (terminal == null) {
            return 0;
        }
        var trimmed = name.strip();
        if (trimmed.length() > 64) {
            trimmed = trimmed.substring(0, 64);
        }
        terminal.setCustomName(trimmed);
        context.getSource().sendSuccess(() -> Component.translatable("commands.atomicdawn.terminal.renamed"), true);
        return 1;
    }

    private static int reset(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        var terminal = terminal(context);
        if (terminal == null) {
            return 0;
        }
        TerminalService.resetSecurity(terminal);
        context.getSource().sendSuccess(() -> Component.translatable("commands.atomicdawn.terminal.reset"), true);
        return 1;
    }

    private static int info(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        var terminal = terminal(context);
        if (terminal == null) {
            return 0;
        }
        var source = context.getSource();
        var definition = terminal.definitionId().map(Object::toString).orElse("-");
        var loaded = terminal.definitionId().flatMap(TerminalDefinitionManager::get).isPresent();
        var bindings = String.join(
            ", ",
            terminal.bindings()
                .entrySet()
                .stream()
                .map(entry -> entry.getKey() + "=" + entry.getValue().pos().toShortString())
                .sorted()
                .toList()
        );
        source.sendSuccess(
            () -> Component.translatable(
                "commands.atomicdawn.terminal.info",
                definition,
                Component.translatable(loaded ? "gui.yes" : "gui.no"),
                Component.translatable(terminal.powered() ? "gui.yes" : "gui.no"),
                Component.translatable(terminal.sharedUnlocked() ? "gui.yes" : "gui.no"),
                bindings.isEmpty() ? "-" : bindings,
                terminal.terminalId().toString()
            ),
            false
        );
        return 1;
    }
}
