package mod.azure.atomicdawn.npc.wasteland;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.List;

import mod.azure.atomicdawn.registry.ADAttachments;

public record VaultPopulationLog(List<Long> processed) {

    public static final VaultPopulationLog EMPTY = new VaultPopulationLog(List.of());

    public static final MapCodec<VaultPopulationLog> MAP_CODEC = RecordCodecBuilder.mapCodec(
        instance -> instance.group(
            Codec.LONG.listOf().optionalFieldOf("processed", List.of()).forGetter(VaultPopulationLog::processed)
        ).apply(instance, VaultPopulationLog::new)
    );

    public VaultPopulationLog {
        processed = List.copyOf(processed);
    }

    public boolean has(long vault) {
        return processed.contains(vault);
    }

    public VaultPopulationLog with(long vault) {
        if (has(vault)) {
            return this;
        }
        var copy = new ArrayList<>(processed);
        copy.add(vault);
        return new VaultPopulationLog(copy);
    }

    public static VaultPopulationLog get(ServerLevel level) {
        return level.hasData(ADAttachments.VAULT_POPULATION.get())
            ? level.getData(ADAttachments.VAULT_POPULATION.get())
            : EMPTY;
    }

    public static void mark(ServerLevel level, long vault) {
        var current = get(level);
        var updated = current.with(vault);
        if (updated != current) {
            level.setData(ADAttachments.VAULT_POPULATION.get(), updated);
        }
    }
}
