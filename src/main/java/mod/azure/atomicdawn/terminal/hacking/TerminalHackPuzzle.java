package mod.azure.atomicdawn.terminal.hacking;

import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class TerminalHackPuzzle {

    public static final int COLUMNS = 2;

    public static final int ROWS = 17;

    public static final int ROW_WIDTH = 12;

    public static final int SIZE = COLUMNS * ROWS * ROW_WIDTH;

    public static final int MAX_LOG = 32;

    private static final String JUNK = "!\"#$%&'*+,-./:;=?@\\^_|`~([{<)]}>";

    private static final String OPENERS = "([{<";

    private static final String CLOSERS = ")]}>";

    public enum Result {
        LIKENESS,
        SUCCESS,
        FAILED,
        DUD_REMOVED,
        ATTEMPTS_RESET,
        INVALID
    }

    public record LogLine(
        int kind,
        String text,
        int value
    ) {

        public static final int GUESS = 0;

        public static final int DUD = 1;

        public static final int RESET = 2;

        public static final int SUCCESS = 3;
    }

    private final String secret;

    private final List<String> words;

    private final int[] starts;

    private final boolean[] removed;

    private final Set<Integer> guessed = new HashSet<>();

    private final List<int[]> brackets;

    private final boolean[] usedBrackets;

    private final char[] dump;

    private final int address;

    private final int maxAttempts;

    private final List<LogLine> log = new ArrayList<>();

    private int attemptsLeft;

    private TerminalHackPuzzle(
        String secret,
        List<String> words,
        int[] starts,
        char[] dump,
        List<int[]> brackets,
        int address,
        int maxAttempts
    ) {
        this.secret = secret;
        this.words = List.copyOf(words);
        this.starts = starts;
        this.removed = new boolean[words.size()];
        this.dump = dump;
        this.brackets = brackets;
        this.usedBrackets = new boolean[brackets.size()];
        this.address = address;
        this.maxAttempts = maxAttempts;
        this.attemptsLeft = maxAttempts;
    }

    public static TerminalHackPuzzle generate(
        RandomSource random,
        int securityLevel,
        int candidates,
        int attempts,
        int duds
    ) {
        var length = pickLength(random, securityLevel, candidates);
        var pool = new ArrayList<>(TerminalWords.ofLength(length));
        shuffle(pool, random);
        var secret = pool.removeFirst();
        var count = Math.min(candidates - 1, pool.size());
        var similar = new ArrayList<>(pool);
        similar.sort(Comparator.comparingInt((String word) -> -likeness(word, secret)));
        var chosen = new ArrayList<String>();
        var close = Math.max(1, count / 3);
        for (var i = 0; i < close && i < similar.size(); i++) {
            chosen.add(similar.get(i));
        }
        for (var word : pool) {
            if (chosen.size() >= count) {
                break;
            }
            if (!chosen.contains(word)) {
                chosen.add(word);
            }
        }
        chosen.add(secret);
        shuffle(chosen, random);

        var dump = new char[SIZE];
        for (var i = 0; i < SIZE; i++) {
            dump[i] = JUNK.charAt(random.nextInt(JUNK.length()));
        }
        var starts = new int[chosen.size()];
        var segment = SIZE / chosen.size();
        for (var i = 0; i < chosen.size(); i++) {
            var slack = Math.max(1, segment - length - 1);
            var start = i * segment + random.nextInt(slack);
            starts[i] = start;
            var word = chosen.get(i);
            for (var c = 0; c < length; c++) {
                dump[start + c] = word.charAt(c);
            }
        }
        var puzzle = new TerminalHackPuzzle(
            secret,
            chosen,
            starts,
            dump,
            findBrackets(dump),
            0xF000 + random.nextInt((0x0FFF - SIZE) / 4) * 4,
            attempts
        );
        for (var i = 0; i < duds; i++) {
            puzzle.removeDud(random);
        }
        return puzzle;
    }

    private static int pickLength(RandomSource random, int securityLevel, int candidates) {
        var min = TerminalSecurity.minLength(securityLevel);
        var max = TerminalSecurity.maxLength(securityLevel);
        var options = new ArrayList<Integer>();
        for (var length = min; length <= max; length++) {
            if (TerminalWords.ofLength(length).size() > candidates) {
                options.add(length);
            }
        }
        if (options.isEmpty()) {
            return min;
        }
        return options.get(random.nextInt(options.size()));
    }

    private static <T> void shuffle(List<T> list, RandomSource random) {
        for (var i = list.size() - 1; i > 0; i--) {
            var j = random.nextInt(i + 1);
            var swap = list.get(i);
            list.set(i, list.get(j));
            list.set(j, swap);
        }
    }

    private static List<int[]> findBrackets(char[] dump) {
        var found = new ArrayList<int[]>();
        for (var row = 0; row < SIZE / ROW_WIDTH; row++) {
            var rowStart = row * ROW_WIDTH;
            var rowEnd = rowStart + ROW_WIDTH;
            for (var i = rowStart; i < rowEnd; i++) {
                var open = OPENERS.indexOf(dump[i]);
                if (open < 0) {
                    continue;
                }
                for (var j = i + 1; j < rowEnd; j++) {
                    if (Character.isLetter(dump[j])) {
                        break;
                    }
                    if (dump[j] == CLOSERS.charAt(open)) {
                        found.add(new int[] { i, j });
                        break;
                    }
                }
            }
        }
        return found;
    }

    public static int likeness(String guess, String secret) {
        var matches = 0;
        var length = Math.min(guess.length(), secret.length());
        for (var i = 0; i < length; i++) {
            if (guess.charAt(i) == secret.charAt(i)) {
                matches++;
            }
        }
        return matches;
    }

    public Result guess(int offset) {
        var index = wordAt(offset);
        if (index < 0 || removed[index] || guessed.contains(index) || attemptsLeft <= 0) {
            return Result.INVALID;
        }
        var word = words.get(index);
        if (word.equals(secret)) {
            log(new LogLine(LogLine.SUCCESS, word, word.length()));
            return Result.SUCCESS;
        }
        guessed.add(index);
        attemptsLeft--;
        log(new LogLine(LogLine.GUESS, word, likeness(word, secret)));
        return attemptsLeft <= 0 ? Result.FAILED : Result.LIKENESS;
    }

    public Result bracket(int offset, RandomSource random) {
        if (attemptsLeft <= 0) {
            return Result.INVALID;
        }
        var index = -1;
        for (var i = 0; i < brackets.size(); i++) {
            if (!usedBrackets[i] && brackets.get(i)[0] == offset) {
                index = i;
                break;
            }
        }
        if (index < 0) {
            return Result.INVALID;
        }
        var range = brackets.get(index);
        usedBrackets[index] = true;
        var text = new String(dump, range[0], range[1] - range[0] + 1);
        for (var i = range[0]; i <= range[1]; i++) {
            dump[i] = '.';
        }
        var canReset = attemptsLeft < maxAttempts;
        if ((canReset && random.nextFloat() < 0.25F) || !removeDud(random)) {
            if (canReset) {
                attemptsLeft = maxAttempts;
            }
            log(new LogLine(LogLine.RESET, text, maxAttempts));
            return Result.ATTEMPTS_RESET;
        }
        log(new LogLine(LogLine.DUD, text, 0));
        return Result.DUD_REMOVED;
    }

    private boolean removeDud(RandomSource random) {
        var options = new ArrayList<Integer>();
        for (var i = 0; i < words.size(); i++) {
            if (!removed[i] && !words.get(i).equals(secret)) {
                options.add(i);
            }
        }
        if (options.isEmpty()) {
            return false;
        }
        var index = options.get(random.nextInt(options.size()));
        removed[index] = true;
        var start = starts[index];
        for (var c = 0; c < words.get(index).length(); c++) {
            dump[start + c] = '.';
        }
        return true;
    }

    private int wordAt(int offset) {
        for (var i = 0; i < starts.length; i++) {
            if (starts[i] == offset) {
                return i;
            }
        }
        return -1;
    }

    private void log(LogLine line) {
        log.add(line);
        while (log.size() > MAX_LOG) {
            log.removeFirst();
        }
    }

    public String dump() {
        return new String(dump);
    }

    public int wordLength() {
        return secret.length();
    }

    public List<Integer> activeWordStarts() {
        var active = new ArrayList<Integer>();
        for (var i = 0; i < starts.length; i++) {
            if (!removed[i]) {
                active.add(starts[i]);
            }
        }
        return active;
    }

    public List<Integer> activeBrackets() {
        var active = new ArrayList<Integer>();
        for (var i = 0; i < brackets.size(); i++) {
            if (!usedBrackets[i]) {
                active.add(brackets.get(i)[0]);
                active.add(brackets.get(i)[1]);
            }
        }
        return active;
    }

    public List<LogLine> log() {
        return List.copyOf(log);
    }

    public int address() {
        return address;
    }

    public int attemptsLeft() {
        return attemptsLeft;
    }

    public int maxAttempts() {
        return maxAttempts;
    }
}
