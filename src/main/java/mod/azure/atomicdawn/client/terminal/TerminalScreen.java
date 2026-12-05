package mod.azure.atomicdawn.client.terminal;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.client.helper.ADGuiGraphics;
import mod.azure.atomicdawn.client.helper.ADGuiInput;
import mod.azure.atomicdawn.client.helper.ADScreen;
import mod.azure.atomicdawn.client.pipboy.PipBoyDraw;
import mod.azure.atomicdawn.client.pipboy.Rect;
import mod.azure.atomicdawn.network.TerminalClosePayload;
import mod.azure.atomicdawn.network.TerminalHackPayload;
import mod.azure.atomicdawn.network.TerminalOpenPayload;
import mod.azure.atomicdawn.network.TerminalPagePayload;
import mod.azure.atomicdawn.network.TerminalRequestPayload;
import mod.azure.atomicdawn.network.TerminalResultPayload;
import mod.azure.atomicdawn.registry.ADSounds;
import mod.azure.atomicdawn.terminal.definition.TerminalText;
import mod.azure.atomicdawn.terminal.hacking.TerminalHackPuzzle;
import mod.azure.atomicdawn.terminal.hacking.TerminalSecurity;

public final class TerminalScreen extends ADScreen {

    private static final int MARGIN = 8;

    private static final int PADDING = 12;

    private static final int MONITOR_PADDING = 9;

    private static final int MONITOR_SIDE = 16;

    private static final int MONITOR_CHIN = 30;

    private static final int LINE = 10;

    private static final int CELL = 6;

    private static final int BOOT_TICKS = 14;

    private static final int SUCCESS_TICKS = 30;

    private static final int STATUS_TICKS = 100;

    private static final int PROCESSING_TIMEOUT = 100;

    private static final int ADDRESS_CELLS = 7;

    private static final int LOG_CELLS = 18;

    private static final int BACK_ENTRY = -1;

    private enum Mode {
        BOOTING,
        WAITING,
        MENU,
        HACKING,
        LOCKED,
        SUCCESS,
        ERROR
    }

    private record Row(
        String text,
        int entry,
        boolean action
    ) {}

    private record HackLayout(
        float originX,
        float originY,
        float scale,
        int dumpTop
    ) {}

    private final int token;

    private final Component header;

    private final Component terminalTitle;

    private final int securityLevel;

    private final TerminalSounds sounds = new TerminalSounds();

    private Mode mode = Mode.BOOTING;

    private int ticks;

    private int modeTicks;

    private boolean serverClosed;

    private boolean closeSent;

    private Component pageTitle = Component.empty();

    private List<Component> body = List.of();

    private List<TerminalPagePayload.Entry> entries = List.of();

    private boolean canGoBack;

    private List<Row> rows = List.of();

    private int wrapWidth = -1;

    private int selected;

    private int scroll;

    private boolean processing;

    private int processingTicks;

    private int revealStart;

    private boolean revealSkipped = true;

    private int revealTotal;

    private Component status = Component.empty();

    private int statusColor;

    private int statusTicks;

    @Nullable
    private TerminalHackPayload hack;

    private int cursor;

    private int lockoutTicks;

    private int junkErrorTicks;

    @Nullable
    private HackLayout hackLayout;

    @Nullable
    private TerminalPagePayload pendingPage;

    @Nullable
    private TerminalHackPayload pendingHack;

    private Component errorMessage = Component.empty();

    private boolean bypassNoticeShown;

    private double lastMouseX = Double.NaN;

    private double lastMouseY = Double.NaN;

    public TerminalScreen(TerminalOpenPayload payload) {
        super(payload.title().component());
        this.token = payload.token();
        this.header = payload.header().component();
        this.terminalTitle = payload.title().component();
        this.securityLevel = payload.securityLevel();
        if (TerminalTheme.reducedMotion()) {
            mode = Mode.WAITING;
        }
    }

    public int token() {
        return token;
    }

    public void onPage(TerminalPagePayload payload) {
        if (mode == Mode.BOOTING || (mode == Mode.SUCCESS && modeTicks < SUCCESS_TICKS)) {
            pendingPage = payload;
            return;
        }
        applyPage(payload);
    }

    public void onHack(TerminalHackPayload payload) {
        if (mode == Mode.BOOTING) {
            pendingHack = payload;
            return;
        }
        applyHack(payload);
    }

    public void onResult(TerminalResultPayload payload) {
        processing = false;
        var message = payload.argument().isEmpty()
            ? Component.translatable(payload.messageKey())
            : Component.translatable(payload.messageKey(), payload.argument());
        setStatus(message, payload.success() ? TerminalTheme.text() : TerminalTheme.warn());
        sounds.ui(payload.success() ? ADSounds.PIPBOY_SELECT.get() : ADSounds.PIPBOY_ERROR.get(), 1F);
    }

    public void serverClosed(TerminalClosePayload payload) {
        serverClosed = true;
        if (payload.reasonKey().isEmpty()) {
            sounds.stop();
            onClose();
            return;
        }
        sounds.stop();
        errorMessage = Component.translatable(payload.reasonKey());
        setMode(Mode.ERROR);
        sounds.ui(ADSounds.PIPBOY_ERROR.get(), 0.8F);
    }

    private void setMode(Mode next) {
        mode = next;
        modeTicks = 0;
    }

    private void setStatus(Component message, int color) {
        status = message;
        statusColor = color;
        statusTicks = STATUS_TICKS;
    }

    private void applyPage(TerminalPagePayload payload) {
        pendingPage = null;
        pageTitle = payload.title().component();
        body = payload.body().stream().map(TerminalText::component).toList();
        entries = payload.entries();
        canGoBack = payload.canGoBack();
        selected = 0;
        scroll = 0;
        processing = false;
        wrapWidth = -1;
        setMode(Mode.MENU);
        startReveal();
        showBypassNotice();
    }

    private void showBypassNotice() {
        if (bypassNoticeShown || hack != null || securityLevel <= 0) {
            return;
        }
        bypassNoticeShown = true;
        var player = minecraft == null ? null : minecraft.player;
        if (
            player == null || !player.isCreative()
                || !AtomicDawn.CONFIG.common.settlement.terminals.general.TERMINAL_CREATIVE_BYPASS
        ) {
            return;
        }
        var key = AtomicDawn.CONFIG.common.settlement.terminals.general.TERMINAL_CREATIVE_SETUP
            ? "terminal.atomicdawn.screen.creative_bypass_setup"
            : "terminal.atomicdawn.screen.creative_bypass";
        status = Component.translatable(key);
        statusColor = TerminalTheme.warn();
        statusTicks = STATUS_TICKS * 2;
    }

    private void applyHack(TerminalHackPayload payload) {
        pendingHack = null;
        var previous = hack;
        hack = payload;
        switch (payload.status()) {
            case SUCCESS -> {
                setMode(Mode.SUCCESS);
                sounds.ui(ADSounds.PIPBOY_NOTIFICATION.get(), 1.1F);
            }
            case LOCKED_OUT -> {
                lockoutTicks = payload.progress().lockoutSeconds() * 20;
                setMode(Mode.LOCKED);
                sounds.ui(ADSounds.PIPBOY_ERROR.get(), 0.7F);
            }
            case DENIED -> {
                lockoutTicks = 0;
                setMode(Mode.LOCKED);
                sounds.ui(ADSounds.PIPBOY_ERROR.get(), 0.7F);
            }
            case STARTED -> {
                setMode(Mode.HACKING);
                cursor = payload.board().words().isEmpty() ? 0 : payload.board().words().getFirst();
                startReveal();
            }
            case LIKENESS -> {
                setMode(Mode.HACKING);
                sounds.ui(ADSounds.PIPBOY_ERROR.get(), 1.2F);
            }
            case DUD_REMOVED, ATTEMPTS_RESET -> {
                setMode(Mode.HACKING);
                sounds.ui(ADSounds.PIPBOY_SELECT.get(), 1.2F);
            }
            case INVALID -> {
                if (previous == null || mode != Mode.HACKING) {
                    setMode(Mode.HACKING);
                }
            }
        }
    }

    private void startReveal() {
        revealStart = ticks;
        revealSkipped = AtomicDawn.CONFIG.client.terminal.display.TERMINAL_TEXT_SPEED <= 0;
        revealTotal = 0;
    }

    private int revealed(float partialTick) {
        var speed = AtomicDawn.CONFIG.client.terminal.display.TERMINAL_TEXT_SPEED;
        if (revealSkipped || speed <= 0) {
            return Integer.MAX_VALUE;
        }
        return (int) ((ticks - revealStart + partialTick) * speed / 20F);
    }

    private boolean revealing() {
        return (mode == Mode.MENU || mode == Mode.HACKING) && !revealSkipped && revealed(0F) < revealTotal;
    }

    private void skipReveal() {
        revealSkipped = true;
        sounds.stop();
    }

    private void send(TerminalRequestPayload.Action action, int index) {
        TerminalClient.send(token, action, index);
    }

    @Override
    public void tick() {
        super.tick();
        ticks++;
        modeTicks++;
        if (statusTicks > 0) {
            statusTicks--;
        }
        if (junkErrorTicks > 0) {
            junkErrorTicks--;
        }
        if (lockoutTicks > 0) {
            lockoutTicks--;
        }
        if (processing && ++processingTicks > PROCESSING_TIMEOUT) {
            processing = false;
        }
        if (mode == Mode.BOOTING && modeTicks >= BOOT_TICKS) {
            setMode(Mode.WAITING);
            if (pendingHack != null) {
                applyHack(pendingHack);
            }
            if (pendingPage != null) {
                applyPage(pendingPage);
            }
        }
        if (mode == Mode.SUCCESS && modeTicks >= SUCCESS_TICKS && pendingPage != null) {
            applyPage(pendingPage);
        }
        sounds.typing(revealing());
    }

    @Override
    public void removed() {
        sounds.stop();
        if (!serverClosed && !closeSent) {
            closeSent = true;
            send(TerminalRequestPayload.Action.CLOSE, 0);
        }
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean keyPressed(ADGuiInput.Key event) {
        var key = event.key();
        if (key == InputConstants.KEY_ESCAPE) {
            return super.keyPressed(event);
        }
        if (revealing()) {
            skipReveal();
            return true;
        }
        var confirm = key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER
            || key == InputConstants.KEY_SPACE;
        switch (mode) {
            case ERROR -> {
                if (confirm) {
                    onClose();
                    return true;
                }
            }
            case LOCKED -> {
                if (confirm) {
                    retry();
                    return true;
                }
            }
            case MENU -> {
                if (menuKey(key, confirm)) {
                    return true;
                }
            }
            case HACKING -> {
                if (hackKey(key, confirm)) {
                    return true;
                }
            }
            default -> {}
        }
        return super.keyPressed(event);
    }

    private boolean menuKey(int key, boolean confirm) {
        var count = menuEntryCount();
        switch (key) {
            case InputConstants.KEY_UP -> {
                if (count > 0) {
                    selected = Math.floorMod(selected - 1, count);
                    sounds.key();
                    followSelection();
                }
                return true;
            }
            case InputConstants.KEY_DOWN, InputConstants.KEY_TAB -> {
                if (count > 0) {
                    selected = Math.floorMod(selected + 1, count);
                    sounds.key();
                    followSelection();
                }
                return true;
            }
            case InputConstants.KEY_PAGEUP -> {
                scrollBy(-Math.max(1, visibleRows() - 1));
                return true;
            }
            case InputConstants.KEY_PAGEDOWN -> {
                scrollBy(Math.max(1, visibleRows() - 1));
                return true;
            }
            case InputConstants.KEY_HOME -> {
                scroll = 0;
                return true;
            }
            case InputConstants.KEY_END -> {
                scrollBy(rows.size());
                return true;
            }
            case InputConstants.KEY_BACKSPACE, InputConstants.KEY_LEFT -> {
                goBack();
                return true;
            }
            default -> {}
        }
        if (confirm) {
            activate(selected);
            return true;
        }
        return false;
    }

    private boolean hackKey(int key, boolean confirm) {
        var row = (cursor / TerminalHackPuzzle.ROW_WIDTH) % TerminalHackPuzzle.ROWS;
        var column = cursor / (TerminalHackPuzzle.ROW_WIDTH * TerminalHackPuzzle.ROWS);
        var x = cursor % TerminalHackPuzzle.ROW_WIDTH;
        switch (key) {
            case InputConstants.KEY_UP -> row = Math.max(0, row - 1);
            case InputConstants.KEY_DOWN -> row = Math.min(TerminalHackPuzzle.ROWS - 1, row + 1);
            case InputConstants.KEY_LEFT -> {
                var range = highlight();
                var start = range[0];
                if (start > 0) {
                    moveCursor(start - 1);
                }
                return true;
            }
            case InputConstants.KEY_RIGHT -> {
                var range = highlight();
                var end = range[1];
                if (end < TerminalHackPuzzle.SIZE - 1) {
                    moveCursor(end + 1);
                }
                return true;
            }
            default -> {
                if (confirm) {
                    submit();
                    return true;
                }
                return false;
            }
        }
        moveCursor(index(column, row, x));
        return true;
    }

    private static int index(int column, int row, int x) {
        return (column * TerminalHackPuzzle.ROWS + row) * TerminalHackPuzzle.ROW_WIDTH + x;
    }

    private void moveCursor(int next) {
        var clamped = Math.clamp(next, 0, TerminalHackPuzzle.SIZE - 1);
        if (clamped != cursor) {
            cursor = clamped;
            sounds.key();
        }
    }

    @Override
    public boolean mouseClicked(ADGuiInput.Mouse event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }
        if (revealing()) {
            skipReveal();
            return true;
        }
        switch (mode) {
            case ERROR -> onClose();
            case LOCKED -> retry();
            case MENU -> {
                var row = rowAt(event.y());
                if (row != null && row.entry() != Integer.MIN_VALUE) {
                    activateEntry(row.entry());
                }
            }
            case HACKING -> {
                var index = dumpIndexAt(event.x(), event.y());
                if (index >= 0) {
                    cursor = index;
                    submit();
                }
            }
            default -> {}
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mode == Mode.MENU) {
            scrollBy(scrollY > 0 ? -3 : 3);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void retry() {
        if (lockoutTicks > 0) {
            sounds.ui(ADSounds.PIPBOY_ERROR.get(), 0.9F);
            return;
        }
        sounds.key();
        send(TerminalRequestPayload.Action.RETRY, 0);
    }

    private void goBack() {
        if (canGoBack && !processing) {
            sounds.ui(ADSounds.PIPBOY_BACK.get(), 1F);
            send(TerminalRequestPayload.Action.BACK, 0);
        }
    }

    private int menuEntryCount() {
        return entries.size() + (canGoBack ? 1 : 0);
    }

    private int entryIdAt(int selection) {
        if (selection >= 0 && selection < entries.size()) {
            return selection;
        }
        return canGoBack && selection == entries.size() ? BACK_ENTRY : Integer.MIN_VALUE;
    }

    private void activate(int selection) {
        activateEntry(entryIdAt(selection));
    }

    private void activateEntry(int entry) {
        if (entry == Integer.MIN_VALUE || processing) {
            return;
        }
        if (entry == BACK_ENTRY) {
            goBack();
            return;
        }
        selected = entry;
        var value = entries.get(entry);
        sounds.ui(ADSounds.PIPBOY_SELECT.get(), 1F);
        if (value.action()) {
            processing = true;
            processingTicks = 0;
            setStatus(Component.translatable("terminal.atomicdawn.screen.processing"), TerminalTheme.dim());
            send(TerminalRequestPayload.Action.ACTION, entry);
        } else {
            send(TerminalRequestPayload.Action.NAVIGATE, entry);
        }
    }

    private void submit() {
        var board = hack == null ? null : hack.board();
        if (board == null || board.dump().isEmpty()) {
            return;
        }
        for (var start : board.words()) {
            if (cursor >= start && cursor < start + board.wordLength()) {
                send(TerminalRequestPayload.Action.GUESS_WORD, start);
                return;
            }
        }
        var brackets = board.brackets();
        for (var i = 0; i + 1 < brackets.size(); i += 2) {
            if (brackets.get(i) == cursor) {
                send(TerminalRequestPayload.Action.GUESS_BRACKET, cursor);
                return;
            }
        }
        junkErrorTicks = 30;
        sounds.ui(ADSounds.PIPBOY_ERROR.get(), 1.3F);
    }

    private int[] highlight() {
        var board = hack == null ? null : hack.board();
        if (board == null) {
            return new int[] { cursor, cursor };
        }
        for (var start : board.words()) {
            if (cursor >= start && cursor < start + board.wordLength()) {
                return new int[] { start, start + board.wordLength() - 1 };
            }
        }
        var brackets = board.brackets();
        for (var i = 0; i + 1 < brackets.size(); i += 2) {
            if (brackets.get(i) == cursor) {
                return new int[] { brackets.get(i), brackets.get(i + 1) };
            }
        }
        return new int[] { cursor, cursor };
    }

    private static boolean monitorView() {
        return AtomicDawn.CONFIG.client.terminal.display.TERMINAL_MONITOR_VIEW;
    }

    private Rect screenRect() {
        if (!monitorView()) {
            return new Rect(MARGIN, MARGIN, Math.max(0, width - MARGIN * 2), Math.max(0, height - MARGIN * 2));
        }
        var availableHeight = Math.max(80, height - MONITOR_SIDE * 2 - MONITOR_CHIN - MARGIN * 2);
        var availableWidth = Math.max(100, width - MONITOR_SIDE * 2 - MARGIN * 2);
        var glassHeight = Math.min(availableHeight, availableWidth * 3 / 4);
        var glassWidth = Math.min(availableWidth, glassHeight * 4 / 3);
        var x = (width - glassWidth) / 2;
        var y = (height - glassHeight - MONITOR_CHIN) / 2;
        return new Rect(x, y, glassWidth, glassHeight);
    }

    private Rect inner() {
        return screenRect().inset(monitorView() ? MONITOR_PADDING : PADDING);
    }

    private int contentTop() {
        return inner().y() + LINE * 2 + 8;
    }

    private int contentBottom() {
        return inner().bottom() - LINE - 4;
    }

    private int visibleRows() {
        return Math.max(1, (contentBottom() - contentTop()) / LINE);
    }

    private void scrollBy(int amount) {
        scroll = Math.clamp(scroll + amount, 0, Math.max(0, rows.size() - visibleRows()));
    }

    private void followSelection() {
        var target = entryIdAt(selected);
        for (var i = 0; i < rows.size(); i++) {
            if (rows.get(i).entry() == target) {
                if (i < scroll) {
                    scroll = i;
                } else if (i >= scroll + visibleRows()) {
                    scroll = i - visibleRows() + 1;
                }
                return;
            }
        }
    }

    private void layoutRows() {
        var width = inner().width() - 10;
        if (width == wrapWidth) {
            return;
        }
        wrapWidth = width;
        var built = new ArrayList<Row>();
        for (var line : body) {
            for (var part : wrap(line.getString(), width)) {
                built.add(new Row(part, Integer.MIN_VALUE, false));
            }
        }
        if (!body.isEmpty() && (!entries.isEmpty() || canGoBack)) {
            built.add(new Row("", Integer.MIN_VALUE, false));
        }
        for (var i = 0; i < entries.size(); i++) {
            var label = "[" + entries.get(i).label().component().getString() + "]";
            built.add(new Row(font.plainSubstrByWidth(label, width - 12), i, entries.get(i).action()));
        }
        if (canGoBack) {
            var label = "[" + Component.translatable("terminal.atomicdawn.screen.back").getString() + "]";
            built.add(new Row(label, BACK_ENTRY, false));
        }
        rows = List.copyOf(built);
        scroll = Math.clamp(scroll, 0, Math.max(0, rows.size() - visibleRows()));
    }

    private List<String> wrap(String text, int width) {
        var lines = new ArrayList<String>();
        if (text.isEmpty()) {
            lines.add("");
            return lines;
        }
        var current = new StringBuilder();
        for (var word : text.split(" ", -1)) {
            var candidate = current.isEmpty() ? word : current + " " + word;
            if (font.width(candidate) <= width) {
                current.setLength(0);
                current.append(candidate);
                continue;
            }
            if (!current.isEmpty()) {
                lines.add(current.toString());
                current.setLength(0);
            }
            var remaining = word;
            while (font.width(remaining) > width && remaining.length() > 1) {
                var part = font.plainSubstrByWidth(remaining, width);
                if (part.isEmpty()) {
                    part = remaining.substring(0, 1);
                }
                lines.add(part);
                remaining = remaining.substring(part.length());
            }
            current.append(remaining);
        }
        lines.add(current.toString());
        return lines;
    }

    private @Nullable Row rowAt(double mouseY) {
        if (mouseY < contentTop() || mouseY >= contentTop() + visibleRows() * LINE) {
            return null;
        }
        var index = scroll + (int) ((mouseY - contentTop()) / LINE);
        return index >= 0 && index < rows.size() ? rows.get(index) : null;
    }

    private HackLayout computeHackLayout() {
        var area = inner();
        var neededWidth = columnX(TerminalHackPuzzle.COLUMNS) + CELL * (LOG_CELLS + 1);
        var neededHeight = LINE * (TerminalHackPuzzle.ROWS + 3);
        var available = contentBottom() - contentTop();
        var scale = Math.min(1F, Math.min(area.width() / (float) neededWidth, available / (float) neededHeight));
        var originX = area.x() + Math.max(0F, (area.width() - neededWidth * scale) / 2F);
        return new HackLayout(originX, contentTop(), scale, LINE * 3);
    }

    private int columnX(int column) {
        return column * ((ADDRESS_CELLS + TerminalHackPuzzle.ROW_WIDTH) * CELL + CELL * 2);
    }

    private int dumpIndexAt(double mouseX, double mouseY) {
        var layout = hackLayout;
        if (layout == null || layout.scale() <= 0F) {
            return -1;
        }
        var x = (mouseX - layout.originX()) / layout.scale();
        var y = (mouseY - layout.originY()) / layout.scale() - layout.dumpTop();
        if (y < 0) {
            return -1;
        }
        var row = (int) (y / LINE);
        if (row >= TerminalHackPuzzle.ROWS) {
            return -1;
        }
        for (var column = 0; column < TerminalHackPuzzle.COLUMNS; column++) {
            var cellsX = columnX(column) + ADDRESS_CELLS * CELL;
            var local = x - cellsX;
            if (local >= 0 && local < TerminalHackPuzzle.ROW_WIDTH * CELL) {
                return index(column, row, (int) (local / CELL));
            }
        }
        return -1;
    }

    @Override
    protected void drawBackground(ADGuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        var screen = screenRect();
        if (monitorView()) {
            drawMonitor(graphics, screen);
        } else {
            graphics.fill(0, 0, width, height, 0xFF000000);
            graphics.fill(
                screen.x() - 4,
                screen.y() - 4,
                screen.right() + 4,
                screen.bottom() + 4,
                TerminalTheme.bezelEdge()
            );
            graphics.fill(
                screen.x() - 3,
                screen.y() - 3,
                screen.right() + 3,
                screen.bottom() + 3,
                TerminalTheme.bezel()
            );
        }
        graphics.fill(screen.x(), screen.y(), screen.right(), screen.bottom(), TerminalTheme.background());
        if (!TerminalTheme.reducedMotion()) {
            PipBoyDraw.glow(graphics, screen.inset(6), TerminalTheme.rgb(), 0x10, 4);
        }

        var mouseMoved = mouseX != lastMouseX || mouseY != lastMouseY;
        lastMouseX = mouseX;
        lastMouseY = mouseY;

        if (mode != Mode.BOOTING) {
            drawHeader(graphics);
        }
        switch (mode) {
            case BOOTING, WAITING -> drawWaiting(graphics);
            case MENU -> drawMenu(graphics, mouseX, mouseY, mouseMoved, partialTick);
            case HACKING, SUCCESS -> drawHack(graphics, mouseX, mouseY, mouseMoved, partialTick);
            case LOCKED -> drawLocked(graphics);
            case ERROR -> drawError(graphics);
        }
        drawStatus(graphics);
        drawEffects(graphics, screen, partialTick);
        drawFrameOverlay(graphics, screen);
    }

    private void drawMonitor(ADGuiGraphics graphics, Rect glass) {
        graphics.fill(0, 0, width, height, 0x90000000);
        var left = glass.x() - MONITOR_SIDE;
        var top = glass.y() - MONITOR_SIDE;
        var right = glass.right() + MONITOR_SIDE;
        var bottom = glass.bottom() + MONITOR_CHIN;
        graphics.fill(left + 4, top + 5, right + 4, bottom + 6, 0x70000000);
        graphics.fill(left + 2, top, right - 2, bottom, TerminalTheme.casing());
        graphics.fill(left, top + 2, right, bottom - 2, TerminalTheme.casing());
        graphics.fill(left + 2, top, right - 2, top + 1, TerminalTheme.casingLight());
        graphics.fill(left, top + 2, left + 1, bottom - 2, TerminalTheme.casingLight());
        graphics.fill(right - 1, top + 2, right, bottom - 2, TerminalTheme.casingDark());
        graphics.fill(left + 2, bottom - 1, right - 2, bottom, TerminalTheme.casingDark());
        graphics.fill(left + 5, top + 5, right - 5, glass.bottom() + 11, TerminalTheme.casingDark());
        graphics.fill(left + 6, top + 6, right - 6, glass.bottom() + 10, TerminalTheme.casingLight());
        graphics.fill(glass.x() - 6, glass.y() - 6, glass.right() + 6, glass.bottom() + 6, TerminalTheme.casing());
        graphics.fill(glass.x() - 4, glass.y() - 4, glass.right() + 4, glass.bottom() + 4, TerminalTheme.bezelEdge());
        graphics.fill(glass.x() - 3, glass.y() - 3, glass.right() + 3, glass.bottom() + 3, TerminalTheme.bezel());

        var chinTop = glass.bottom() + 12;
        var chinBottom = bottom - 4;
        var plate = "ROBCO";
        var plateX = left + 14;
        var plateY = chinTop + (chinBottom - chinTop - 8) / 2;
        graphics.text(font, plate, plateX + 1, plateY + 1, TerminalTheme.casingLight(), false);
        graphics.text(font, plate, plateX, plateY, TerminalTheme.casingDark(), false);
        var ventX = plateX + font.width(plate) + 10;
        for (var i = 0; i < 6; i++) {
            graphics.fill(ventX + i * 5, plateY, ventX + i * 5 + 2, plateY + 8, TerminalTheme.casingDark());
        }
        var ledX = right - 18;
        var ledY = plateY + 2;
        graphics.fill(ledX - 1, ledY - 1, ledX + 5, ledY + 5, TerminalTheme.casingDark());
        graphics.fill(ledX, ledY, ledX + 4, ledY + 4, TerminalTheme.text());
        if (!TerminalTheme.reducedMotion()) {
            graphics.fill(ledX - 2, ledY - 2, ledX + 6, ledY + 6, (0x30 << 24) | TerminalTheme.rgb());
        }
        var knobX = ledX - 18;
        graphics.fill(knobX, plateY, knobX + 8, plateY + 8, TerminalTheme.casingDark());
        graphics.fill(knobX + 1, plateY + 1, knobX + 7, plateY + 7, TerminalTheme.bezel());
        graphics.fill(knobX + 3, plateY + 1, knobX + 5, plateY + 4, TerminalTheme.casingLight());
    }

    private void drawGlassCorners(ADGuiGraphics graphics, Rect glass) {
        var radius = 5;
        for (var i = 0; i < radius; i++) {
            var inset = radius - (int) Math.round(Math.sqrt(radius * radius - (radius - i) * (radius - i)));
            if (inset <= 0) {
                continue;
            }
            var color = TerminalTheme.bezel();
            graphics.fill(glass.x(), glass.y() + i, glass.x() + inset, glass.y() + i + 1, color);
            graphics.fill(glass.right() - inset, glass.y() + i, glass.right(), glass.y() + i + 1, color);
            graphics.fill(glass.x(), glass.bottom() - i - 1, glass.x() + inset, glass.bottom() - i, color);
            graphics.fill(glass.right() - inset, glass.bottom() - i - 1, glass.right(), glass.bottom() - i, color);
        }
    }

    private void drawHeader(ADGuiGraphics graphics) {
        var area = inner();
        centered(graphics, header, area.y(), TerminalTheme.text());
        centered(graphics, terminalTitle, area.y() + LINE, TerminalTheme.dim());
        graphics.fill(area.x(), area.y() + LINE * 2 + 3, area.right(), area.y() + LINE * 2 + 4, TerminalTheme.faint());
    }

    private void drawWaiting(ADGuiGraphics graphics) {
        if (mode == Mode.BOOTING) {
            return;
        }
        var area = inner();
        if (cursorVisible()) {
            graphics.fill(area.x(), contentTop(), area.x() + 5, contentTop() + 8, TerminalTheme.text());
        }
    }

    private boolean cursorVisible() {
        return TerminalTheme.reducedMotion() || (ticks / 6) % 2 == 0;
    }

    private void drawMenu(ADGuiGraphics graphics, int mouseX, int mouseY, boolean mouseMoved, float partialTick) {
        layoutRows();
        var area = inner();
        var top = contentTop();
        text(graphics, "> " + pageTitle.getString(), area.x(), top - LINE - 1, TerminalTheme.text());
        if (mouseMoved && !processing) {
            var hovered = rowAt(mouseY);
            if (hovered != null && hovered.entry() != Integer.MIN_VALUE) {
                var selection = hovered.entry() == BACK_ENTRY ? entries.size() : hovered.entry();
                if (selection != selected) {
                    selected = selection;
                    sounds.key();
                }
            }
        }
        var budget = revealed(partialTick);
        var visible = visibleRows();
        var selectedId = entryIdAt(selected);
        var cursorX = area.x();
        var cursorY = top;
        var shown = 0;
        var total = 0;
        for (var i = 0; i < visible && scroll + i < rows.size(); i++) {
            total += rows.get(scroll + i).text().length();
        }
        revealTotal = total;
        for (var i = 0; i < visible && scroll + i < rows.size(); i++) {
            var row = rows.get(scroll + i);
            var y = top + i * LINE;
            var count = Math.min(row.text().length(), Math.max(0, budget - shown));
            shown += row.text().length();
            var part = row.text().substring(0, count);
            var x = area.x() + (row.entry() == Integer.MIN_VALUE ? 0 : 6);
            if (row.entry() != Integer.MIN_VALUE && row.entry() == selectedId && count == row.text().length()) {
                graphics.fill(x - 2, y - 1, x + font.width(part) + 2, y + LINE - 1, TerminalTheme.text());
                graphics.text(font, part, x, y, TerminalTheme.background(), false);
            } else {
                text(graphics, part, x, y, TerminalTheme.text());
            }
            if (count > 0 || i == 0) {
                cursorX = x + font.width(part) + 1;
                cursorY = y;
            }
            if (count < row.text().length()) {
                break;
            }
        }
        if (revealing() || (cursorVisible() && !processing && rows.isEmpty())) {
            graphics.fill(cursorX, cursorY, cursorX + 5, cursorY + 8, TerminalTheme.text());
        }
        if (rows.size() > visible) {
            var trackTop = top;
            var trackHeight = visible * LINE;
            var thumb = Math.max(8, trackHeight * visible / rows.size());
            var maxScroll = Math.max(1, rows.size() - visible);
            var thumbTop = trackTop + (trackHeight - thumb) * scroll / maxScroll;
            graphics.fill(area.right() - 3, trackTop, area.right() - 2, trackTop + trackHeight, TerminalTheme.faint());
            graphics.fill(area.right() - 4, thumbTop, area.right() - 1, thumbTop + thumb, TerminalTheme.dim());
        }
    }

    private void drawHack(ADGuiGraphics graphics, int mouseX, int mouseY, boolean mouseMoved, float partialTick) {
        var payload = hack;
        if (payload == null) {
            return;
        }
        var board = payload.board();
        var progress = payload.progress();
        var layout = computeHackLayout();
        hackLayout = layout;
        if (mouseMoved && mode == Mode.HACKING) {
            var hovered = dumpIndexAt(mouseX, mouseY);
            if (hovered >= 0 && hovered != cursor) {
                cursor = hovered;
                sounds.key();
            }
        }
        graphics.push();
        graphics.translate(layout.originX(), layout.originY());
        graphics.scale(layout.scale(), layout.scale());

        var budget = revealed(partialTick);
        var prompt = Component.translatable("terminal.atomicdawn.hack.password_required").getString();
        text(graphics, prompt.substring(0, Math.min(prompt.length(), budget)), 0, 0, TerminalTheme.text());
        var attempts = Component.translatable("terminal.atomicdawn.hack.attempts", progress.attemptsLeft())
            .getString();
        var attemptsColor = progress.attemptsLeft() <= 1 ? TerminalTheme.warn() : TerminalTheme.text();
        text(graphics, attempts, 0, LINE, attemptsColor);
        var boxX = font.width(attempts) + 4;
        for (var i = 0; i < progress.attemptsLeft(); i++) {
            graphics.fill(boxX + i * 9, LINE, boxX + i * 9 + 6, LINE + 7, attemptsColor);
        }

        var dump = board.dump();
        var range = mode == Mode.HACKING ? highlight() : new int[] { -1, -1 };
        var reveal = Math.max(0, budget - prompt.length());
        for (var column = 0; column < TerminalHackPuzzle.COLUMNS; column++) {
            var x0 = columnX(column);
            for (var row = 0; row < TerminalHackPuzzle.ROWS; row++) {
                var y = layout.dumpTop() + row * LINE;
                var rowStart = index(column, row, 0);
                var address = String.format(Locale.ROOT, "0x%04X", (board.address() + rowStart) & 0xFFFF);
                text(graphics, address, x0, y, TerminalTheme.dim());
                for (var c = 0; c < TerminalHackPuzzle.ROW_WIDTH; c++) {
                    var i = rowStart + c;
                    if (i >= dump.length() || i >= reveal) {
                        continue;
                    }
                    var ch = String.valueOf(dump.charAt(i));
                    var cx = x0 + ADDRESS_CELLS * CELL + c * CELL;
                    var cellX = cx + (CELL - font.width(ch)) / 2;
                    if (i >= range[0] && i <= range[1]) {
                        graphics.fill(cx, y - 1, cx + CELL, y + LINE - 1, TerminalTheme.text());
                        graphics.text(font, ch, cellX, y, TerminalTheme.background(), false);
                    } else {
                        text(graphics, ch, cellX, y, TerminalTheme.text());
                    }
                }
            }
        }
        revealTotal = prompt.length() + dump.length();

        var logX = columnX(TerminalHackPuzzle.COLUMNS) + CELL;
        var logWidth = LOG_CELLS * CELL;
        var lines = logLines(payload);
        var maxLines = TerminalHackPuzzle.ROWS - 1;
        var start = Math.max(0, lines.size() - maxLines);
        var bottom = layout.dumpTop() + (TerminalHackPuzzle.ROWS - 1) * LINE;
        for (var i = start; i < lines.size(); i++) {
            var y = bottom - (lines.size() - i) * LINE;
            text(graphics, font.plainSubstrByWidth(lines.get(i), logWidth), logX, y, TerminalTheme.text());
        }
        var input = ">" + selectionText(board, range);
        if (junkErrorTicks > 0) {
            input = ">" + Component.translatable("terminal.atomicdawn.hack.error").getString();
        }
        text(graphics, font.plainSubstrByWidth(input, logWidth - 6), logX, bottom, TerminalTheme.text());
        if (mode == Mode.HACKING && cursorVisible()) {
            var cx = logX + font.width(font.plainSubstrByWidth(input, logWidth - 6)) + 1;
            graphics.fill(cx, bottom, cx + 5, bottom + 8, TerminalTheme.text());
        }
        graphics.pop();
    }

    private String selectionText(TerminalHackPayload.Board board, int[] range) {
        if (mode != Mode.HACKING || range[0] < 0 || range[1] >= board.dump().length()) {
            return "";
        }
        return board.dump().substring(range[0], range[1] + 1);
    }

    private List<String> logLines(TerminalHackPayload payload) {
        var lines = new ArrayList<String>();
        for (var entry : payload.log()) {
            lines.add(">" + entry.text());
            switch (entry.kind()) {
                case TerminalHackPuzzle.LogLine.GUESS -> {
                    lines.add(">" + Component.translatable("terminal.atomicdawn.hack.denied").getString());
                    lines.add(
                        ">" + Component.translatable("terminal.atomicdawn.hack.likeness", entry.value()).getString()
                    );
                }
                case TerminalHackPuzzle.LogLine.DUD -> lines.add(
                    ">" + Component.translatable("terminal.atomicdawn.hack.dud").getString()
                );
                case TerminalHackPuzzle.LogLine.RESET -> lines.add(
                    ">" + Component.translatable("terminal.atomicdawn.hack.reset").getString()
                );
                case TerminalHackPuzzle.LogLine.SUCCESS -> {
                    lines.add(">" + Component.translatable("terminal.atomicdawn.hack.match").getString());
                    lines.add(">" + Component.translatable("terminal.atomicdawn.hack.wait").getString());
                }
                default -> {}
            }
        }
        return lines;
    }

    private void drawLocked(ADGuiGraphics graphics) {
        var progress = hack == null ? null : hack.progress();
        var denied = hack != null && hack.status() == TerminalHackPayload.Status.DENIED;
        var y = contentTop() + (contentBottom() - contentTop()) / 2 - LINE * 2;
        centered(graphics, Component.translatable("terminal.atomicdawn.hack.locked"), y, TerminalTheme.warn());
        if (denied) {
            var tier = progress == null ? securityLevel : progress.requiredTier();
            centered(
                graphics,
                Component.translatable(
                    "terminal.atomicdawn.hack.requires",
                    Component.translatable(TerminalSecurity.translationKey(tier)),
                    tier
                ),
                y + LINE * 2,
                TerminalTheme.text()
            );
            centered(
                graphics,
                Component.translatable("terminal.atomicdawn.hack.contact"),
                y + LINE * 3,
                TerminalTheme.dim()
            );
            return;
        }
        if (lockoutTicks > 0) {
            centered(
                graphics,
                Component.translatable("terminal.atomicdawn.hack.lockout", Mth.ceil(lockoutTicks / 20F)),
                y + LINE * 2,
                TerminalTheme.text()
            );
        } else {
            centered(
                graphics,
                Component.translatable("terminal.atomicdawn.hack.retry"),
                y + LINE * 2,
                TerminalTheme.text()
            );
        }
    }

    private void drawError(ADGuiGraphics graphics) {
        var y = contentTop() + (contentBottom() - contentTop()) / 2 - LINE;
        centered(graphics, Component.translatable("terminal.atomicdawn.screen.error"), y, TerminalTheme.warn());
        centered(graphics, errorMessage, y + LINE * 2, TerminalTheme.text());
        centered(
            graphics,
            Component.translatable("terminal.atomicdawn.screen.exit"),
            y + LINE * 4,
            TerminalTheme.dim()
        );
    }

    private void drawStatus(ADGuiGraphics graphics) {
        var area = inner();
        var y = area.bottom() - LINE + 1;
        if (statusTicks > 0 && mode == Mode.MENU) {
            text(graphics, "> " + status.getString(), area.x(), y, statusColor);
            return;
        }
        var key = switch (mode) {
            case MENU -> canGoBack
                ? "terminal.atomicdawn.screen.hint.menu_back"
                : "terminal.atomicdawn.screen.hint.menu";
            case HACKING -> "terminal.atomicdawn.screen.hint.hack";
            default -> "terminal.atomicdawn.screen.hint.exit";
        };
        var hint = Component.translatable(key);
        graphics.text(font, hint, area.right() - font.width(hint), y, TerminalTheme.faint(), false);
    }

    private void drawEffects(ADGuiGraphics graphics, Rect screen, float partialTick) {
        if (!TerminalTheme.reducedMotion()) {
            for (var y = screen.y(); y < screen.bottom(); y += 2) {
                graphics.fill(screen.x(), y, screen.right(), y + 1, 0x1A000000);
            }
            var flicker = 0.5F + 0.5F * Mth.sin((ticks + partialTick) * 0.9F);
            graphics.fill(screen.x(), screen.y(), screen.right(), screen.bottom(), Math.round(6 * flicker) << 24);
            var band = (int) (((ticks + partialTick) * 1.5F) % Math.max(1, screen.height()));
            graphics.fill(
                screen.x(),
                screen.y() + band,
                screen.right(),
                Math.min(screen.bottom(), screen.y() + band + 3),
                (0x0C << 24) | TerminalTheme.rgb()
            );
            PipBoyDraw.vignette(graphics, screen, monitorView() ? 18 : 14, monitorView() ? 0x90 : 0x70);
            if (mode == Mode.BOOTING) {
                PipBoyDraw.crtMask(graphics, screen, Math.clamp((modeTicks + partialTick) / BOOT_TICKS, 0F, 1F));
            }
        }
    }

    private void drawFrameOverlay(ADGuiGraphics graphics, Rect screen) {
        if (monitorView()) {
            drawGlassCorners(graphics, screen);
            graphics.fill(screen.x() + 6, screen.y() + 2, screen.x() + screen.width() / 3, screen.y() + 3, 0x14FFFFFF);
        }
    }

    private void text(ADGuiGraphics graphics, String text, int x, int y, int color) {
        if (text.isEmpty()) {
            return;
        }
        if (!TerminalTheme.reducedMotion()) {
            graphics.text(font, text, x, y + 1, TerminalTheme.glow(), false);
        }
        graphics.text(font, text, x, y, color, false);
    }

    private void centered(ADGuiGraphics graphics, Component text, int y, int color) {
        var x = width / 2 - font.width(text) / 2;
        if (!TerminalTheme.reducedMotion()) {
            graphics.text(font, text, x, y + 1, TerminalTheme.glow(), false);
        }
        graphics.text(font, text, x, y, color, false);
    }
}
