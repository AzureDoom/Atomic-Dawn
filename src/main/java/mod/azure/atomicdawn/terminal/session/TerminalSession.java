package mod.azure.atomicdawn.terminal.session;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

import mod.azure.atomicdawn.terminal.TerminalSetup;

public final class TerminalSession {

    public static final int MAX_HISTORY = 16;

    public enum State {
        LOCKED,
        HACKING,
        MENU
    }

    private final int token;

    private final UUID player;

    private final TerminalKey key;

    private final Identifier definitionId;

    private final int generation;

    private final Deque<String> history = new ArrayDeque<>();

    private State state;

    private String page = "";

    private long lastActivity;

    private long windowStart;

    private int windowCount;

    private boolean setup;

    private boolean forced;

    private List<TerminalSetup.Option> setupOptions = List.of();

    TerminalSession(
        int token,
        UUID player,
        TerminalKey key,
        Identifier definitionId,
        int generation,
        State state,
        long now
    ) {
        this.token = token;
        this.player = player;
        this.key = key;
        this.definitionId = definitionId;
        this.generation = generation;
        this.state = state;
        this.lastActivity = now;
        this.windowStart = now;
    }

    public int token() {
        return token;
    }

    public UUID player() {
        return player;
    }

    public TerminalKey key() {
        return key;
    }

    public ResourceKey<Level> dimension() {
        return key.dimension();
    }

    public BlockPos pos() {
        return key.pos();
    }

    public Identifier definitionId() {
        return definitionId;
    }

    public int generation() {
        return generation;
    }

    public State state() {
        return state;
    }

    public void setState(State state) {
        this.state = state;
    }

    public String page() {
        return page;
    }

    public void showPage(String page) {
        this.page = page;
        history.clear();
    }

    public void navigate(String target) {
        if (!page.isEmpty()) {
            history.push(page);
            while (history.size() > MAX_HISTORY) {
                history.removeLast();
            }
        }
        page = target;
    }

    public boolean back() {
        if (history.isEmpty()) {
            return false;
        }
        page = history.pop();
        return true;
    }

    public boolean canGoBack() {
        return !history.isEmpty();
    }

    public boolean setup() {
        return setup;
    }

    public void markSetup() {
        this.setup = true;
    }

    public boolean forced() {
        return forced;
    }

    public void markForced() {
        this.forced = true;
    }

    public List<TerminalSetup.Option> setupOptions() {
        return setupOptions;
    }

    public void setSetupOptions(List<TerminalSetup.Option> setupOptions) {
        this.setupOptions = List.copyOf(setupOptions);
    }

    public long lastActivity() {
        return lastActivity;
    }

    public boolean allow(long now, int maxPerSecond) {
        if (now - windowStart >= 20L) {
            windowStart = now;
            windowCount = 0;
        }
        if (++windowCount > maxPerSecond) {
            return false;
        }
        lastActivity = now;
        return true;
    }
}
