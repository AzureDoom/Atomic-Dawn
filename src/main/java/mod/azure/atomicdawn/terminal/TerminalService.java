package mod.azure.atomicdawn.terminal;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.camp.CampManager;
import mod.azure.atomicdawn.network.ADNetwork;
import mod.azure.atomicdawn.network.TerminalHackPayload;
import mod.azure.atomicdawn.network.TerminalOpenPayload;
import mod.azure.atomicdawn.network.TerminalPagePayload;
import mod.azure.atomicdawn.network.TerminalRequestPayload;
import mod.azure.atomicdawn.network.TerminalResultPayload;
import mod.azure.atomicdawn.pipboy.PipBoyNames;
import mod.azure.atomicdawn.special.SpecialService;
import mod.azure.atomicdawn.terminal.action.TerminalActionContext;
import mod.azure.atomicdawn.terminal.action.TerminalActionRegistry;
import mod.azure.atomicdawn.terminal.action.TerminalActionResult;
import mod.azure.atomicdawn.terminal.block.TerminalBlock;
import mod.azure.atomicdawn.terminal.block.TerminalBlockEntity;
import mod.azure.atomicdawn.terminal.definition.TerminalDefinition;
import mod.azure.atomicdawn.terminal.definition.TerminalDefinitionManager;
import mod.azure.atomicdawn.terminal.definition.TerminalEntry;
import mod.azure.atomicdawn.terminal.definition.TerminalText;
import mod.azure.atomicdawn.terminal.hacking.TerminalHackPuzzle;
import mod.azure.atomicdawn.terminal.hacking.TerminalHackService;
import mod.azure.atomicdawn.terminal.hacking.TerminalSecurity;
import mod.azure.atomicdawn.terminal.integration.TerminalHolotapeBridge;
import mod.azure.atomicdawn.terminal.integration.TerminalPerkAccess;
import mod.azure.atomicdawn.terminal.integration.TerminalQuestBridge;
import mod.azure.atomicdawn.terminal.session.TerminalKey;
import mod.azure.atomicdawn.terminal.session.TerminalRecords;
import mod.azure.atomicdawn.terminal.session.TerminalSession;
import mod.azure.atomicdawn.terminal.session.TerminalSessionManager;

public final class TerminalService {

    private TerminalService() {}

    public static boolean enabled() {
        return AtomicDawn.CONFIG.common.settlement.terminals.general.TERMINALS_ENABLED;
    }

    private static double reach() {
        return AtomicDawn.CONFIG.common.settlement.terminals.general.TERMINAL_EXTRA_REACH;
    }

    private static long now(ServerPlayer player) {
        return player.level().getServer().getTickCount();
    }

    public static void interact(ServerPlayer player, BlockPos pos) {
        if (!enabled()) {
            notify(player, "terminal.atomicdawn.disabled", ChatFormatting.RED);
            return;
        }
        var level = player.level();
        if (!(level.getBlockEntity(pos) instanceof TerminalBlockEntity terminal)) {
            return;
        }
        if (!player.isWithinBlockInteractionRange(pos, reach())) {
            return;
        }
        if (!campAccess(player, pos, terminal)) {
            notify(player, "terminal.atomicdawn.setup.denied", ChatFormatting.RED);
            return;
        }
        if (TerminalSetup.wants(player, terminal)) {
            TerminalSetup.open(player, terminal);
            return;
        }
        open(player, terminal, false);
    }

    private static boolean campAccess(ServerPlayer player, BlockPos pos, TerminalBlockEntity terminal) {
        var level = player.level();
        var camp = CampManager.claimAt(level.getServer(), level.dimension(), pos);
        if (camp.isPresent()) {
            return camp.get().ownedBy(player.getUUID()) || TerminalSetup.allowed(player);
        }
        return terminal.definitionId().filter(TerminalSetup.CAMP_ID::equals).isEmpty();
    }

    public static void open(ServerPlayer player, TerminalBlockEntity terminal, boolean forceHack) {
        if (!campAccess(player, terminal.getBlockPos(), terminal)) {
            return;
        }
        var level = player.level();
        var pos = terminal.getBlockPos();
        if (!terminal.powered()) {
            notify(player, "terminal.atomicdawn.offline", ChatFormatting.RED);
            level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.BLOCKS, 0.6F, 0.6F);
            if (TerminalSessionManager.get(player) instanceof TerminalSession current && current.setup()) {
                TerminalSessionManager.close(player, current, "");
            }
            return;
        }
        var definitionId = terminal.definitionId();
        if (definitionId.isEmpty()) {
            notify(player, "terminal.atomicdawn.no_definition", ChatFormatting.YELLOW);
            return;
        }
        var definition = TerminalDefinitionManager.get(definitionId.get());
        var key = terminal.key();
        if (definition.isEmpty() || key == null) {
            notify(player, "terminal.atomicdawn.corrupted", ChatFormatting.RED, definitionId.get().toString());
            return;
        }
        var authorized = !forceHack && authorized(player, terminal, key, definition.get());
        var session = TerminalSessionManager.create(
            player,
            key,
            definitionId.get(),
            TerminalDefinitionManager.generation(),
            authorized ? TerminalSession.State.MENU : TerminalSession.State.HACKING
        );
        if (forceHack) {
            session.markForced();
        }
        var title = terminal.customName().isBlank()
            ? definition.get().titleOrDefault()
            : TerminalText.literal(terminal.customName());
        ADNetwork.sendTo(
            player,
            new TerminalOpenPayload(
                session.token(),
                title,
                definition.get().headerOrDefault(),
                TerminalSecurity.clamp(definition.get().securityLevel())
            )
        );
        if (authorized) {
            session.showPage(definition.get().startPage());
            sendPage(player, session, definition.get());
            return;
        }
        startHack(player, session, definition.get());
    }

    public static void insertHolotape(ServerPlayer player, BlockPos pos, Identifier holotape) {
        if (!enabled()) {
            notify(player, "terminal.atomicdawn.disabled", ChatFormatting.RED);
            return;
        }
        var level = player.level();
        if (
            !(level.getBlockEntity(pos) instanceof TerminalBlockEntity terminal)
                || !player.isWithinBlockInteractionRange(pos, reach())
        ) {
            return;
        }
        if (!terminal.powered()) {
            notify(player, "terminal.atomicdawn.offline", ChatFormatting.RED);
            return;
        }
        if (!TerminalHolotapeBridge.play(player, holotape)) {
            notify(player, "terminal.atomicdawn.holotape_unreadable", ChatFormatting.RED);
            return;
        }
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.5F, 1.8F);
        notify(player, "terminal.atomicdawn.holotape_inserted", ChatFormatting.GREEN, PipBoyNames.holotape(holotape));
    }

    private static void startHack(ServerPlayer player, TerminalSession session, TerminalDefinition definition) {
        var level = TerminalSecurity.clamp(definition.securityLevel());
        if (!session.forced() && !TerminalPerkAccess.canAttempt(player, level)) {
            session.setState(TerminalSession.State.LOCKED);
            sendHack(player, session, TerminalHackPayload.Status.DENIED, null, 0, level);
            return;
        }
        var outcome = TerminalHackService.begin(player, session.key(), definition);
        if (outcome.status() == TerminalHackService.Status.LOCKED_OUT) {
            session.setState(TerminalSession.State.LOCKED);
            sendHack(player, session, TerminalHackPayload.Status.LOCKED_OUT, null, outcome.lockoutSeconds(), level);
            return;
        }
        session.setState(TerminalSession.State.HACKING);
        sendHack(player, session, TerminalHackPayload.Status.STARTED, outcome.puzzle(), 0, level);
    }

    public static void request(ServerPlayer player, TerminalRequestPayload payload) {
        var session = TerminalSessionManager.get(player);
        if (session == null || session.token() != payload.token()) {
            return;
        }
        if (payload.action() == TerminalRequestPayload.Action.CLOSE) {
            TerminalSessionManager.remove(player);
            return;
        }
        if (!session.allow(now(player), AtomicDawn.CONFIG.common.settlement.terminals.general.TERMINAL_REQUEST_LIMIT)) {
            return;
        }
        var reason = check(player, session);
        if (reason != null) {
            TerminalSessionManager.close(player, session, reason);
            return;
        }
        if (session.setup()) {
            TerminalSetup.handle(player, session, payload);
            return;
        }
        var terminal = (TerminalBlockEntity) player.level().getBlockEntity(session.pos());
        var definition = TerminalDefinitionManager.get(session.definitionId()).orElse(null);
        if (terminal == null || definition == null) {
            TerminalSessionManager.close(player, session, "terminal.atomicdawn.offline");
            return;
        }
        switch (payload.action()) {
            case NAVIGATE -> navigate(player, session, definition, payload.index());
            case BACK -> {
                if (session.state() == TerminalSession.State.MENU && session.back()) {
                    sendPage(player, session, definition);
                }
            }
            case ACTION -> action(player, session, terminal, definition, payload.index());
            case GUESS_WORD -> guess(player, session, terminal, definition, payload.index(), false);
            case GUESS_BRACKET -> guess(player, session, terminal, definition, payload.index(), true);
            case RETRY -> {
                if (session.state() == TerminalSession.State.LOCKED) {
                    if (!session.forced() && authorized(player, terminal, session.key(), definition)) {
                        session.setState(TerminalSession.State.MENU);
                        session.showPage(definition.startPage());
                        sendPage(player, session, definition);
                    } else {
                        startHack(player, session, definition);
                    }
                }
            }
            case CLOSE -> TerminalSessionManager.remove(player);
        }
    }

    private static Optional<TerminalEntry> entry(
        TerminalSession session,
        TerminalDefinition definition,
        int index
    ) {
        return definition.page(session.page())
            .filter(page -> index >= 0 && index < page.entries().size())
            .map(page -> page.entries().get(index));
    }

    private static void navigate(
        ServerPlayer player,
        TerminalSession session,
        TerminalDefinition definition,
        int index
    ) {
        if (session.state() != TerminalSession.State.MENU) {
            return;
        }
        var target = entry(session, definition, index).flatMap(TerminalEntry::target);
        if (target.isEmpty() || definition.page(target.get()).isEmpty()) {
            return;
        }
        session.navigate(target.get());
        sendPage(player, session, definition);
    }

    private static void action(
        ServerPlayer player,
        TerminalSession session,
        TerminalBlockEntity terminal,
        TerminalDefinition definition,
        int index
    ) {
        if (session.state() != TerminalSession.State.MENU) {
            return;
        }
        var actionId = entry(session, definition, index).flatMap(TerminalEntry::action);
        if (actionId.isEmpty()) {
            return;
        }
        if (!authorized(player, terminal, session.key(), definition)) {
            TerminalSessionManager.close(player, session, "terminal.atomicdawn.access_revoked");
            return;
        }
        var config = definition.action(actionId.get());
        if (config.isEmpty()) {
            sendResult(player, session, TerminalActionResult.failure("terminal.atomicdawn.action.invalid"));
            return;
        }
        var context = new TerminalActionContext(
            player,
            player.level(),
            terminal,
            session.key(),
            session.definitionId(),
            definition,
            actionId.get()
        );
        TerminalActionResult result;
        try {
            result = TerminalActionRegistry.execute(context, config.get());
        } catch (RuntimeException exception) {
            AtomicDawn.LOGGER.error(
                "Terminal action '{}' of {} failed",
                actionId.get(),
                session.definitionId(),
                exception
            );
            result = TerminalActionResult.failure("terminal.atomicdawn.action.error");
        }
        sendResult(player, session, result);
    }

    private static void guess(
        ServerPlayer player,
        TerminalSession session,
        TerminalBlockEntity terminal,
        TerminalDefinition definition,
        int offset,
        boolean bracket
    ) {
        if (session.state() != TerminalSession.State.HACKING) {
            return;
        }
        var level = TerminalSecurity.clamp(definition.securityLevel());
        if (!session.forced() && !TerminalPerkAccess.canAttempt(player, level)) {
            session.setState(TerminalSession.State.LOCKED);
            sendHack(player, session, TerminalHackPayload.Status.DENIED, null, 0, level);
            return;
        }
        if (offset < 0 || offset >= TerminalHackPuzzle.SIZE) {
            return;
        }
        var outcome = TerminalHackService.guess(player, session.key(), definition, offset, bracket);
        switch (outcome.status()) {
            case SUCCESS -> {
                sendHack(player, session, TerminalHackPayload.Status.SUCCESS, outcome.puzzle(), 0, level);
                unlock(player, terminal, session, definition);
            }
            case LOCKED_OUT -> {
                session.setState(TerminalSession.State.LOCKED);
                player.level()
                    .playSound(null, session.pos(), SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 0.8F, 0.8F);
                sendHack(
                    player,
                    session,
                    TerminalHackPayload.Status.LOCKED_OUT,
                    outcome.puzzle(),
                    outcome.lockoutSeconds(),
                    level
                );
            }
            case LIKENESS -> sendHack(player, session, TerminalHackPayload.Status.LIKENESS, outcome.puzzle(), 0, level);
            case DUD_REMOVED -> sendHack(
                player,
                session,
                TerminalHackPayload.Status.DUD_REMOVED,
                outcome.puzzle(),
                0,
                level
            );
            case ATTEMPTS_RESET -> sendHack(
                player,
                session,
                TerminalHackPayload.Status.ATTEMPTS_RESET,
                outcome.puzzle(),
                0,
                level
            );
            default -> sendHack(player, session, TerminalHackPayload.Status.INVALID, outcome.puzzle(), 0, level);
        }
    }

    private static void unlock(
        ServerPlayer player,
        TerminalBlockEntity terminal,
        TerminalSession session,
        TerminalDefinition definition
    ) {
        TerminalRecords.unlock(player, session.key());
        if (definition.sharedUnlock()) {
            terminal.setSharedUnlocked(true);
        }
        var level = TerminalSecurity.clamp(definition.securityLevel());
        var xp = (long) AtomicDawn.CONFIG.common.settlement.terminals.hacking.TERMINAL_HACK_XP * (level + 1L);
        if (xp > 0L) {
            SpecialService.awardXp(player, xp);
        }
        TerminalQuestBridge.hacked(player);
        session.setState(TerminalSession.State.MENU);
        session.showPage(definition.startPage());
        sendPage(player, session, definition);
    }

    public static boolean authorized(
        ServerPlayer player,
        TerminalBlockEntity terminal,
        TerminalKey key,
        TerminalDefinition definition
    ) {
        if (TerminalSecurity.clamp(definition.securityLevel()) <= 0) {
            return true;
        }
        if (AtomicDawn.CONFIG.common.settlement.terminals.general.TERMINAL_CREATIVE_BYPASS && player.isCreative()) {
            return true;
        }
        if (definition.sharedUnlock() && terminal.sharedUnlocked()) {
            return true;
        }
        return TerminalRecords.isUnlocked(player, key);
    }

    public static @Nullable String check(ServerPlayer player, TerminalSession session) {
        if (!enabled()) {
            return "terminal.atomicdawn.disabled";
        }
        if (session.setup()) {
            return TerminalSetup.check(player, session);
        }
        if (!player.isAlive() || player.isSpectator()) {
            return "terminal.atomicdawn.closed";
        }
        var level = player.level();
        if (!level.dimension().equals(session.dimension())) {
            return "terminal.atomicdawn.closed";
        }
        var timeout = 20L * AtomicDawn.CONFIG.common.settlement.terminals.general.TERMINAL_SESSION_TIMEOUT;
        if (now(player) - session.lastActivity() > timeout) {
            return "terminal.atomicdawn.timeout";
        }
        if (!level.isLoaded(session.pos())) {
            return "terminal.atomicdawn.offline";
        }
        if (
            !(level.getBlockEntity(session.pos()) instanceof TerminalBlockEntity terminal)
                || !terminal.terminalId().equals(session.key().id())
                || !terminal.definitionId().map(session.definitionId()::equals).orElse(false)
                || !terminal.powered()
        ) {
            return "terminal.atomicdawn.offline";
        }
        if (!campAccess(player, session.pos(), terminal)) {
            return "terminal.atomicdawn.setup.denied";
        }
        if (!player.isWithinBlockInteractionRange(session.pos(), reach() + 1.0)) {
            return "terminal.atomicdawn.out_of_range";
        }
        if (
            session.generation() != TerminalDefinitionManager.generation()
                || TerminalDefinitionManager.get(session.definitionId()).isEmpty()
        ) {
            return "terminal.atomicdawn.reloaded";
        }
        return null;
    }

    private static void sendPage(ServerPlayer player, TerminalSession session, TerminalDefinition definition) {
        var page = definition.page(session.page());
        if (page.isEmpty()) {
            TerminalSessionManager.close(player, session, "terminal.atomicdawn.corrupted");
            return;
        }
        var entries = page.get()
            .entries()
            .stream()
            .map(entry -> new TerminalPagePayload.Entry(entry.label(), entry.runsAction()))
            .toList();
        ADNetwork.sendTo(
            player,
            new TerminalPagePayload(
                session.token(),
                page.get().titleOr(session.page()),
                page.get().body(),
                entries,
                session.canGoBack()
            )
        );
    }

    private static void sendHack(
        ServerPlayer player,
        TerminalSession session,
        TerminalHackPayload.Status status,
        @Nullable TerminalHackPuzzle puzzle,
        int lockoutSeconds,
        int requiredTier
    ) {
        var board = puzzle == null
            ? TerminalHackPayload.Board.EMPTY
            : new TerminalHackPayload.Board(
                puzzle.dump(),
                puzzle.activeWordStarts(),
                AtomicDawn.CONFIG.common.settlement.terminals.hacking.TERMINAL_BRACKETS
                    ? puzzle.activeBrackets()
                    : List.of(),
                puzzle.wordLength(),
                puzzle.address()
            );
        var progress = new TerminalHackPayload.Progress(
            puzzle == null ? 0 : puzzle.attemptsLeft(),
            puzzle == null ? 0 : puzzle.maxAttempts(),
            lockoutSeconds,
            requiredTier
        );
        var log = puzzle == null
            ? List.<TerminalHackPayload.LogEntry>of()
            : puzzle.log()
                .stream()
                .map(line -> new TerminalHackPayload.LogEntry(line.kind(), line.text(), line.value()))
                .toList();
        ADNetwork.sendTo(player, new TerminalHackPayload(session.token(), status, board, progress, log));
    }

    private static void sendResult(ServerPlayer player, TerminalSession session, TerminalActionResult result) {
        var argument = result.argument().length() > 64 ? result.argument().substring(0, 64) : result.argument();
        ADNetwork.sendTo(
            player,
            new TerminalResultPayload(session.token(), result.success(), result.messageKey(), argument)
        );
    }

    public static void setPowered(ServerLevel level, BlockPos pos, boolean powered) {
        var state = level.getBlockState(pos);
        if (state.hasProperty(TerminalBlock.POWERED) && state.getValue(TerminalBlock.POWERED) != powered) {
            level.setBlock(pos, state.setValue(TerminalBlock.POWERED, powered), Block.UPDATE_ALL);
            level.playSound(
                null,
                pos,
                powered ? SoundEvents.STONE_BUTTON_CLICK_ON : SoundEvents.STONE_BUTTON_CLICK_OFF,
                SoundSource.BLOCKS,
                0.6F,
                powered ? 1.2F : 0.6F
            );
        }
        if (!powered) {
            for (var player : level.players()) {
                if (
                    TerminalSessionManager.get(player) instanceof TerminalSession session && !session.setup()
                        && session.dimension().equals(level.dimension()) && session.pos().equals(pos)
                ) {
                    TerminalSessionManager.close(player, session, "terminal.atomicdawn.offline");
                }
            }
        }
    }

    public static void resetSecurity(TerminalBlockEntity terminal) {
        var previous = terminal.key();
        terminal.resetIdentity();
        if (previous != null) {
            TerminalHackService.forget(previous);
            TerminalSessionManager.invalidate(previous, "terminal.atomicdawn.reset");
        }
    }

    public static void notify(ServerPlayer player, String key, ChatFormatting color, Object... args) {
        player.sendSystemMessage(Component.translatable(key, args).withStyle(color), true);
    }
}
