package mod.azure.atomicdawn.legendary;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public record PendingExplosions(List<Entry> entries) {

    public static final int MAX_ENTRIES = 256;

    public static final PendingExplosions EMPTY = new PendingExplosions(List.of());

    public static final MapCodec<PendingExplosions> MAP_CODEC = RecordCodecBuilder.mapCodec(
        instance -> instance.group(
            Entry.CODEC.listOf().optionalFieldOf("entries", List.of()).forGetter(PendingExplosions::entries)
        ).apply(instance, PendingExplosions::new)
    );

    public PendingExplosions {
        entries = List.copyOf(entries);
    }

    public PendingExplosions with(Entry entry) {
        var list = new ArrayList<>(entries);
        list.add(entry);
        while (list.size() > MAX_ENTRIES) {
            list.removeFirst();
        }
        return new PendingExplosions(list);
    }

    public record Entry(
        Vec3 position,
        long detonateAt,
        int rank
    ) {

        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(
            instance -> instance.group(
                Vec3.CODEC.fieldOf("position").forGetter(Entry::position),
                Codec.LONG.fieldOf("detonate_at").forGetter(Entry::detonateAt),
                Codec.intRange(0, LegendaryRank.MAX_STARS).optionalFieldOf("rank", 1).forGetter(Entry::rank)
            ).apply(instance, Entry::new)
        );
    }
}
