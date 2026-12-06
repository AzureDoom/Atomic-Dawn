package mod.azure.atomicdawn.terminal;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.camp.CampManager;
import mod.azure.atomicdawn.network.ADNetwork;
import mod.azure.atomicdawn.network.TerminalOpenPayload;
import mod.azure.atomicdawn.network.TerminalPagePayload;
import mod.azure.atomicdawn.network.TerminalRequestPayload;
import mod.azure.atomicdawn.network.TerminalResultPayload;
import mod.azure.atomicdawn.terminal.block.TerminalBlockEntity;
import mod.azure.atomicdawn.terminal.definition.TerminalDefinition;
import mod.azure.atomicdawn.terminal.definition.TerminalDefinitionManager;
import mod.azure.atomicdawn.terminal.definition.TerminalText;
import mod.azure.atomicdawn.terminal.hacking.TerminalSecurity;
import mod.azure.atomicdawn.terminal.session.TerminalKey;
import mod.azure.atomicdawn.terminal.session.TerminalSession;
import mod.azure.atomicdawn.terminal.session.TerminalSessionManager;

public final class TerminalSetup {

    public static final Identifier SETUP_ID = AtomicDawn.id("setup");

    private static final int PAGE_SIZE = 18;

    private static final long LINK_TICKS = 20L * 30L;

    public enum Kind {
        OPEN,
        PREVIEW_HACK,
        DEFINITIONS,
        LOAD,
        PREVIOUS,
        NEXT,
        LINK_MENU,
        LINK,
        POWER,
        RESET,
        CLEAR
    }

    public record Option(
        Kind kind,
        TerminalText label,
        String value,
        boolean action
    ) {}

    private record PendingLink(
        TerminalKey terminal,
        String name,
        long expires
    ) {}

    private static final Map<UUID, PendingLink> LINKS = new ConcurrentHashMap<>();

    private TerminalSetup() {}

    public static boolean allowed(ServerPlayer player) {
        return AtomicDawn.CONFIG.common.settlement.terminals.general.TERMINAL_CREATIVE_SETUP && player.isCreative();
    }

    public static final Identifier CAMP_ID = AtomicDawn.id("camp_control");

    public static boolean sameCamp(ServerPlayer player, BlockPos source, BlockPos target) {
        var level = player.level();
        var server = level.getServer();
        var camp = CampManager.claimAt(server, level.dimension(), source);
        return camp.filter(value -> value.ownedBy(player.getUUID())).isPresent()
            && CampManager.claimAt(server, level.dimension(), target)
                .map(value -> value.campId().equals(camp.get().campId()))
                .orElse(false);
    }

    public static boolean campOwner(ServerPlayer player, BlockPos pos) {
        var level = player.level();
        return CampManager.claimAt(level.getServer(), level.dimension(), pos)
            .map(camp -> camp.ownedBy(player.getUUID()))
            .orElse(false);
    }

    private static boolean allowed(ServerPlayer player, TerminalBlockEntity terminal) {
        return allowed(player) || campOwner(player, terminal.getBlockPos());
    }

    public static boolean wants(ServerPlayer player, TerminalBlockEntity terminal) {
        if (!allowed(player, terminal)) {
            return false;
        }
        if (!allowed(player) && terminal.definitionId().filter(CAMP_ID::equals).isEmpty()) {
            return true;
        }
        var loaded = terminal.definitionId().flatMap(TerminalDefinitionManager::get).isPresent();
        return !loaded || player.isSecondaryUseActive();
    }

    public static void open(ServerPlayer player, TerminalBlockEntity terminal) {
        var key = terminal.key();
        if (key == null) {
            return;
        }
        if (!allowed(player, terminal)) {
            return;
        }
        if (!allowed(player) && terminal.definitionId().filter(CAMP_ID::equals).isEmpty()) {
            terminal.setDefinitionId(CAMP_ID);
        }
        LINKS.remove(player.getUUID());
        var session = TerminalSessionManager.create(
            player,
            key,
            SETUP_ID,
            TerminalDefinitionManager.generation(),
            TerminalSession.State.MENU
        );
        session.markSetup();
        ADNetwork.sendTo(
            player,
            new TerminalOpenPayload(
                session.token(),
                TerminalText.key("terminal.atomicdawn.setup.title"),
                TerminalDefinition.DEFAULT_HEADER,
                0
            )
        );
        showMain(player, session, terminal);
    }

    public static @Nullable String check(ServerPlayer player, TerminalSession session) {
        if (!player.isAlive() || player.isSpectator()) {
            return "terminal.atomicdawn.setup.denied";
        }
        var level = player.level();
        if (!level.dimension().equals(session.dimension()) || !level.isLoaded(session.pos())) {
            return "terminal.atomicdawn.closed";
        }
        if (
            !(level.getBlockEntity(session.pos()) instanceof TerminalBlockEntity terminal)
                || !terminal.terminalId().equals(session.key().id())
        ) {
            return "terminal.atomicdawn.offline";
        }
        if (!allowed(player, terminal)) {
            return "terminal.atomicdawn.setup.denied";
        }
        if (!player.isWithinBlockInteractionRange(session.pos(), 8.0)) {
            return "terminal.atomicdawn.out_of_range";
        }
        return null;
    }

    public static void handle(ServerPlayer player, TerminalSession session, TerminalRequestPayload payload) {
        if (!(player.level().getBlockEntity(session.pos()) instanceof TerminalBlockEntity terminal)) {
            TerminalSessionManager.close(player, session, "terminal.atomicdawn.offline");
            return;
        }
        switch (payload.action()) {
            case BACK -> showMain(player, session, terminal);
            case NAVIGATE, ACTION -> {
                var options = session.setupOptions();
                if (payload.index() >= 0 && payload.index() < options.size()) {
                    select(player, session, terminal, options.get(payload.index()));
                }
            }
            default -> {}
        }
    }

    private static void select(
        ServerPlayer player,
        TerminalSession session,
        TerminalBlockEntity terminal,
        Option option
    ) {
        var level = player.level();
        var pos = terminal.getBlockPos();
        if (!allowed(player) && (switch (option.kind()) {
            case OPEN, LINK_MENU, LINK -> false;
            default -> true;
        })) {
            return;
        }
        switch (option.kind()) {
            case OPEN -> TerminalService.open(player, terminal, false);
            case PREVIEW_HACK -> TerminalService.open(player, terminal, true);
            case DEFINITIONS -> showDefinitions(player, session, 0);
            case PREVIOUS, NEXT -> showDefinitions(player, session, parse(option.value()));
            case LOAD -> {
                var id = Identifier.tryParse(option.value());
                if (id == null || TerminalDefinitionManager.get(id).isEmpty()) {
                    result(player, session, false, "terminal.atomicdawn.setup.load_failed", option.value());
                    return;
                }
                terminal.setDefinitionId(id);
                showMain(player, session, terminal);
                result(player, session, true, "terminal.atomicdawn.setup.loaded", id.toString());
            }
            case LINK_MENU -> showLinks(player, session, terminal);
            case LINK -> {
                var key = terminal.key();
                if (key == null) {
                    return;
                }
                LINKS.put(
                    player.getUUID(),
                    new PendingLink(key, option.value(), level.getServer().getTickCount() + LINK_TICKS)
                );
                TerminalSessionManager.close(player, session, "");
                TerminalService.notify(
                    player,
                    "terminal.atomicdawn.setup.link_prompt",
                    ChatFormatting.AQUA,
                    option.value()
                );
            }
            case POWER -> {
                var powered = !terminal.powered();
                TerminalService.setPowered(level, pos, powered);
                showMain(player, session, terminal);
                result(
                    player,
                    session,
                    true,
                    powered ? "commands.atomicdawn.terminal.powered_on" : "commands.atomicdawn.terminal.powered_off",
                    ""
                );
            }
            case RESET -> {
                TerminalService.resetSecurity(terminal);
                var key = terminal.key();
                if (key != null) {
                    var replacement = TerminalSessionManager.create(
                        player,
                        key,
                        SETUP_ID,
                        TerminalDefinitionManager.generation(),
                        TerminalSession.State.MENU
                    );
                    replacement.markSetup();
                    ADNetwork.sendTo(
                        player,
                        new TerminalOpenPayload(
                            replacement.token(),
                            TerminalText.key("terminal.atomicdawn.setup.title"),
                            TerminalDefinition.DEFAULT_HEADER,
                            0
                        )
                    );
                    showMain(player, replacement, terminal);
                    result(player, replacement, true, "commands.atomicdawn.terminal.reset", "");
                }
            }
            case CLEAR -> {
                terminal.setDefinitionId(null);
                showMain(player, session, terminal);
                result(player, session, true, "commands.atomicdawn.terminal.cleared", "");
            }
        }
    }

    private static int parse(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            return 0;
        }
    }

    private static void showMain(ServerPlayer player, TerminalSession session, TerminalBlockEntity terminal) {
        session.showPage("setup");
        var definition = terminal.definitionId().flatMap(TerminalDefinitionManager::get);
        var options = new ArrayList<Option>();
        if (definition.isPresent()) {
            options.add(new Option(Kind.OPEN, TerminalText.key("terminal.atomicdawn.setup.open"), "", false));
            if (allowed(player) && TerminalSecurity.clamp(definition.get().securityLevel()) > 0) {
                options.add(
                    new Option(Kind.PREVIEW_HACK, TerminalText.key("terminal.atomicdawn.setup.preview_hack"), "", false)
                );
            }
        }
        if (allowed(player)) {
            options.add(new Option(Kind.DEFINITIONS, TerminalText.key("terminal.atomicdawn.setup.choose"), "", false));
        }
        if (definition.isPresent() && !targets(definition.get()).isEmpty()) {
            options.add(new Option(Kind.LINK_MENU, TerminalText.key("terminal.atomicdawn.setup.links"), "", false));
        }
        if (allowed(player)) {
            options.add(
                new Option(
                    Kind.POWER,
                    TerminalText.key(
                        terminal.powered()
                            ? "terminal.atomicdawn.setup.power_off"
                            : "terminal.atomicdawn.setup.power_on"
                    ),
                    "",
                    true
                )
            );
            if (definition.isPresent()) {
                options.add(new Option(Kind.RESET, TerminalText.key("terminal.atomicdawn.setup.reset"), "", true));
                options.add(new Option(Kind.CLEAR, TerminalText.key("terminal.atomicdawn.setup.clear"), "", true));
            }
        }
        var body = new ArrayList<TerminalText>();
        body.add(TerminalText.key("terminal.atomicdawn.setup.intro"));
        body.add(TerminalText.literal(""));
        body.add(
            TerminalText.literal(
                "DEFINITION: " + terminal.definitionId().map(Identifier::toString).orElse("-")
                    + (terminal.definitionId().isPresent() && definition.isEmpty() ? " (MISSING)" : "")
            )
        );
        definition.ifPresent(
            value -> body.add(
                TerminalText.literal(
                    "SECURITY: " + TerminalSecurity.name(value.securityLevel()).toUpperCase(Locale.ROOT)
                        + " (" + TerminalSecurity.clamp(value.securityLevel()) + ")"
                )
            )
        );
        body.add(TerminalText.literal("POWER: " + (terminal.powered() ? "ON" : "OFF")));
        body.add(TerminalText.literal("LINKED DEVICES: " + terminal.bindings().size()));
        send(player, session, TerminalText.key("terminal.atomicdawn.setup.title"), body, options, false);
    }

    private static void showDefinitions(ServerPlayer player, TerminalSession session, int offset) {
        session.showPage("setup_definitions");
        var ids = List.copyOf(TerminalDefinitionManager.ids());
        var start = Math.clamp(offset, 0, Math.max(0, ids.size() - 1));
        var options = new ArrayList<Option>();
        if (start > 0) {
            options.add(
                new Option(
                    Kind.PREVIOUS,
                    TerminalText.key("terminal.atomicdawn.setup.previous"),
                    Integer.toString(Math.max(0, start - PAGE_SIZE)),
                    false
                )
            );
        }
        for (var i = start; i < Math.min(ids.size(), start + PAGE_SIZE); i++) {
            var id = ids.get(i);
            var level = TerminalDefinitionManager.get(id).map(TerminalDefinition::securityLevel).orElse(0);
            var label = id + " [" + TerminalSecurity.name(level).toUpperCase(Locale.ROOT) + "]";
            options.add(new Option(Kind.LOAD, TerminalText.literal(trim(label, 60)), id.toString(), true));
        }
        if (start + PAGE_SIZE < ids.size()) {
            options.add(
                new Option(
                    Kind.NEXT,
                    TerminalText.key("terminal.atomicdawn.setup.next"),
                    Integer.toString(start + PAGE_SIZE),
                    false
                )
            );
        }
        var body = List.of(
            ids.isEmpty()
                ? TerminalText.key("terminal.atomicdawn.setup.no_definitions")
                : TerminalText.key("terminal.atomicdawn.setup.choose_hint")
        );
        send(player, session, TerminalText.key("terminal.atomicdawn.setup.choose"), body, options, true);
    }

    private static void showLinks(ServerPlayer player, TerminalSession session, TerminalBlockEntity terminal) {
        session.showPage("setup_links");
        var definition = terminal.definitionId().flatMap(TerminalDefinitionManager::get);
        var options = new ArrayList<Option>();
        if (definition.isPresent()) {
            for (var name : targets(definition.get())) {
                var bound = terminal.binding(name);
                String where;
                if (bound.isPresent()) {
                    where = bound.get().pos().toShortString();
                } else if (definition.get().targets().containsKey(name)) {
                    where = terminal.relative(definition.get().targets().get(name)).toShortString() + " (default)";
                } else {
                    where = "unlinked";
                }
                options.add(new Option(Kind.LINK, TerminalText.literal(trim(name + " -> " + where, 60)), name, false));
                if (options.size() >= PAGE_SIZE) {
                    break;
                }
            }
        }
        var body = List.of(TerminalText.key("terminal.atomicdawn.setup.links_hint"));
        send(player, session, TerminalText.key("terminal.atomicdawn.setup.links"), body, options, true);
    }

    private static List<String> targets(TerminalDefinition definition) {
        var names = new LinkedHashSet<String>(definition.targets().keySet());
        for (var action : definition.actions().values()) {
            names.addAll(action.targets());
        }
        return List.copyOf(names);
    }

    private static String trim(String value, int max) {
        return value.length() > max ? value.substring(0, max) : value;
    }

    private static void send(
        ServerPlayer player,
        TerminalSession session,
        TerminalText title,
        List<TerminalText> body,
        List<Option> options,
        boolean canGoBack
    ) {
        session.setSetupOptions(options);
        var entries = options.stream()
            .map(option -> new TerminalPagePayload.Entry(option.label(), option.action()))
            .toList();
        ADNetwork.sendTo(player, new TerminalPagePayload(session.token(), title, body, entries, canGoBack));
    }

    private static void result(
        ServerPlayer player,
        TerminalSession session,
        boolean success,
        String key,
        String argument
    ) {
        ADNetwork.sendTo(
            player,
            new TerminalResultPayload(session.token(), success, key, trim(argument, 64))
        );
    }

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        var pending = LINKS.get(player.getUUID());
        if (pending == null) {
            return;
        }
        var level = player.level();
        if (level.getServer().getTickCount() > pending.expires()) {
            LINKS.remove(player.getUUID());
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        LINKS.remove(player.getUUID());
        var terminalPos = pending.terminal().pos();
        if (
            !level.dimension().equals(pending.terminal().dimension())
                || !(level.getBlockEntity(terminalPos) instanceof TerminalBlockEntity terminal)
                || !terminal.terminalId().equals(pending.terminal().id())
                || !allowed(player, terminal)
        ) {
            TerminalService.notify(player, "terminal.atomicdawn.setup.link_failed", ChatFormatting.RED);
            return;
        }
        BlockPos target = event.getPos();
        if (
            target.equals(terminalPos) || (!allowed(player) && !sameCamp(player, terminalPos, target))
                || !terminal.bind(pending.name(), GlobalPos.of(level.dimension(), target))
        ) {
            TerminalService.notify(player, "terminal.atomicdawn.setup.link_failed", ChatFormatting.RED);
            return;
        }
        level.playSound(null, target, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.4F, 1.4F);
        TerminalService.notify(
            player,
            "terminal.atomicdawn.setup.linked",
            ChatFormatting.GREEN,
            pending.name(),
            target.toShortString()
        );
    }

    public static void forget(UUID player) {
        LINKS.remove(player);
    }

    public static void clear() {
        LINKS.clear();
    }
}
