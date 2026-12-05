package mod.azure.atomicdawn.terminal.session;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.List;

public record TerminalRecord(
    List<TerminalKey> unlocked,
    List<String> fired
) {

    public static final int MAX_UNLOCKED = 2048;

    public static final int MAX_FIRED = 4096;

    public static final TerminalRecord EMPTY = new TerminalRecord(List.of(), List.of());

    public static final MapCodec<TerminalRecord> MAP_CODEC = RecordCodecBuilder.mapCodec(
        instance -> instance.group(
            TerminalKey.CODEC.listOf().optionalFieldOf("unlocked", List.of()).forGetter(TerminalRecord::unlocked),
            Codec.STRING.listOf().optionalFieldOf("fired", List.of()).forGetter(TerminalRecord::fired)
        ).apply(instance, TerminalRecord::new)
    );

    public TerminalRecord {
        unlocked = List.copyOf(unlocked);
        fired = List.copyOf(fired);
    }

    public boolean isUnlocked(TerminalKey key) {
        return unlocked.contains(key);
    }

    public boolean hasFired(String key) {
        return fired.contains(key);
    }

    public TerminalRecord withUnlocked(TerminalKey key) {
        if (isUnlocked(key)) {
            return this;
        }
        var copy = new ArrayList<>(unlocked);
        copy.add(key);
        while (copy.size() > MAX_UNLOCKED) {
            copy.removeFirst();
        }
        return new TerminalRecord(copy, fired);
    }

    public TerminalRecord withFired(String key) {
        if (hasFired(key)) {
            return this;
        }
        var copy = new ArrayList<>(fired);
        copy.add(key);
        while (copy.size() > MAX_FIRED) {
            copy.removeFirst();
        }
        return new TerminalRecord(unlocked, copy);
    }

    public TerminalRecord without(TerminalKey key) {
        var prefix = key.asString() + "#";
        var keptUnlocked = unlocked.stream().filter(existing -> !existing.equals(key)).toList();
        var keptFired = fired.stream().filter(existing -> !existing.startsWith(prefix)).toList();
        if (keptUnlocked.size() == unlocked.size() && keptFired.size() == fired.size()) {
            return this;
        }
        return new TerminalRecord(keptUnlocked, keptFired);
    }
}
