package mod.azure.atomicdawn.terminal.hacking;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.terminal.definition.TerminalDefinition;
import mod.azure.atomicdawn.terminal.integration.TerminalPerkAccess;
import mod.azure.atomicdawn.terminal.session.TerminalKey;

public final class TerminalHackService {

    private static final UUID SHARED = new UUID(0L, 0L);

    private static final long GUESS_COOLDOWN = 3L;

    private static final long IDLE_TICKS = 20L * 60L * 30L;

    private static final int MAX_STATES = 4096;

    public enum Status {
        STARTED,
        LIKENESS,
        DUD_REMOVED,
        ATTEMPTS_RESET,
        INVALID,
        LOCKED_OUT,
        SUCCESS,
        DENIED
    }

    public record Outcome(
        Status status,
        @Nullable TerminalHackPuzzle puzzle,
        int lockoutSeconds
    ) {}

    private record StateKey(
        UUID player,
        TerminalKey terminal
    ) {}

    private static final class State {

        @Nullable
        TerminalHackPuzzle puzzle;

        long lockedUntil = Long.MIN_VALUE;

        long lastGuess = Long.MIN_VALUE;

        long touched;
    }

    private static final Map<StateKey, State> STATES = new ConcurrentHashMap<>();

    private TerminalHackService() {}

    private static long now(ServerPlayer player) {
        return player.level().getServer().getTickCount();
    }

    private static StateKey key(ServerPlayer player, TerminalKey terminal, TerminalDefinition definition) {
        return new StateKey(definition.sharedLockout() ? SHARED : player.getUUID(), terminal);
    }

    private static int attempts(TerminalDefinition definition) {
        return definition.attempts().orElse(AtomicDawn.CONFIG.common.settlement.terminals.hacking.TERMINAL_ATTEMPTS);
    }

    private static long lockoutTicks(TerminalDefinition definition) {
        return 20L * definition.lockoutSeconds()
            .orElse(AtomicDawn.CONFIG.common.settlement.terminals.hacking.TERMINAL_LOCKOUT_SECONDS);
    }

    private static int secondsLeft(State state, long now) {
        return (int) Math.max(1L, (state.lockedUntil - now + 19L) / 20L);
    }

    public static Outcome begin(ServerPlayer player, TerminalKey terminal, TerminalDefinition definition) {
        var now = now(player);
        if (STATES.size() >= MAX_STATES) {
            sweep(now);
        }
        var state = STATES.computeIfAbsent(key(player, terminal, definition), ignored -> new State());
        state.touched = now;
        if (state.lockedUntil > now) {
            return new Outcome(Status.LOCKED_OUT, null, secondsLeft(state, now));
        }
        if (state.puzzle == null) {
            var config = AtomicDawn.CONFIG.common.settlement.terminals.hacking;
            var level = TerminalSecurity.clamp(definition.securityLevel());
            var bonuses = TerminalPerkAccess.getBonuses(player, level);
            state.puzzle = TerminalHackPuzzle.generate(
                player.getRandom(),
                level,
                config.TERMINAL_CANDIDATES,
                attempts(definition),
                config.TERMINAL_PERK_DUDS ? bonuses.extraTiers() : 0
            );
        }
        return new Outcome(Status.STARTED, state.puzzle, 0);
    }

    public static Outcome guess(
        ServerPlayer player,
        TerminalKey terminal,
        TerminalDefinition definition,
        int offset,
        boolean bracket
    ) {
        var now = now(player);
        var state = STATES.get(key(player, terminal, definition));
        if (state == null) {
            return new Outcome(Status.INVALID, null, 0);
        }
        state.touched = now;
        if (state.lockedUntil > now) {
            return new Outcome(Status.LOCKED_OUT, null, secondsLeft(state, now));
        }
        var puzzle = state.puzzle;
        if (puzzle == null) {
            return new Outcome(Status.INVALID, null, 0);
        }
        if (state.lastGuess != Long.MIN_VALUE && now - state.lastGuess < GUESS_COOLDOWN) {
            return new Outcome(Status.INVALID, puzzle, 0);
        }
        state.lastGuess = now;
        if (bracket && !AtomicDawn.CONFIG.common.settlement.terminals.hacking.TERMINAL_BRACKETS) {
            return new Outcome(Status.INVALID, puzzle, 0);
        }
        var result = bracket ? puzzle.bracket(offset, player.getRandom()) : puzzle.guess(offset);
        return switch (result) {
            case LIKENESS -> new Outcome(Status.LIKENESS, puzzle, 0);
            case DUD_REMOVED -> new Outcome(Status.DUD_REMOVED, puzzle, 0);
            case ATTEMPTS_RESET -> new Outcome(Status.ATTEMPTS_RESET, puzzle, 0);
            case INVALID -> new Outcome(Status.INVALID, puzzle, 0);
            case SUCCESS -> {
                STATES.remove(key(player, terminal, definition));
                yield new Outcome(Status.SUCCESS, puzzle, 0);
            }
            case FAILED -> {
                state.puzzle = null;
                state.lockedUntil = now + lockoutTicks(definition);
                yield new Outcome(Status.LOCKED_OUT, puzzle, secondsLeft(state, now));
            }
        };
    }

    public static void forget(TerminalKey terminal) {
        STATES.keySet().removeIf(key -> key.terminal().equals(terminal));
    }

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 1200 == 0) {
            sweep(server.getTickCount());
        }
    }

    private static void sweep(long now) {
        STATES.values().removeIf(state -> state.lockedUntil <= now && now - state.touched > IDLE_TICKS);
    }

    public static void clear() {
        STATES.clear();
    }
}
