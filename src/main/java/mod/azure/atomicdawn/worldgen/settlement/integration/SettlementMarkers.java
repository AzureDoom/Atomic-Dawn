package mod.azure.atomicdawn.worldgen.settlement.integration;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import mod.azure.atomicdawn.registry.ADAttachments;

public record SettlementMarkers(Map<String, List<Integer>> processed) {

    public static final SettlementMarkers EMPTY = new SettlementMarkers(Map.of());

    public static final MapCodec<SettlementMarkers> MAP_CODEC = RecordCodecBuilder.mapCodec(
        instance -> instance.group(
            Codec.unboundedMap(Codec.STRING, Codec.INT.listOf())
                .optionalFieldOf("processed", Map.of())
                .forGetter(SettlementMarkers::processed)
        ).apply(instance, SettlementMarkers::new)
    );

    public SettlementMarkers {
        var copy = new HashMap<String, List<Integer>>();
        processed.forEach((key, value) -> copy.put(key, List.copyOf(value)));
        processed = Map.copyOf(copy);
    }

    public boolean has(String settlement, int marker) {
        var list = processed.get(settlement);
        return list != null && list.contains(marker);
    }

    public int count(String settlement) {
        var list = processed.get(settlement);
        return list == null ? 0 : list.size();
    }

    public SettlementMarkers with(String settlement, int marker) {
        if (has(settlement, marker)) {
            return this;
        }
        var copy = new HashMap<>(processed);
        var list = new ArrayList<>(copy.getOrDefault(settlement, List.of()));
        list.add(marker);
        copy.put(settlement, list);
        return new SettlementMarkers(copy);
    }

    public SettlementMarkers without(String settlement) {
        if (!processed.containsKey(settlement)) {
            return this;
        }
        var copy = new HashMap<>(processed);
        copy.remove(settlement);
        return new SettlementMarkers(copy);
    }

    public static SettlementMarkers get(ServerLevel level) {
        return level.hasData(ADAttachments.SETTLEMENT_MARKERS.get())
            ? level.getData(ADAttachments.SETTLEMENT_MARKERS.get())
            : EMPTY;
    }

    public static void mark(ServerLevel level, String settlement, int marker) {
        var current = get(level);
        var updated = current.with(settlement, marker);
        if (updated != current) {
            level.setData(ADAttachments.SETTLEMENT_MARKERS.get(), updated);
        }
    }

    public static void reset(ServerLevel level, String settlement) {
        var current = get(level);
        var updated = current.without(settlement);
        if (updated != current) {
            level.setData(ADAttachments.SETTLEMENT_MARKERS.get(), updated);
        }
    }
}
