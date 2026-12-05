package mod.azure.atomicdawn.legendary;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record LegendaryData(
    int rank,
    boolean initialized,
    boolean rewardClaimed
) {

    public static final LegendaryData NONE = new LegendaryData(0, false, false);

    public static final MapCodec<LegendaryData> MAP_CODEC = RecordCodecBuilder.mapCodec(
        instance -> instance.group(
            Codec.intRange(0, LegendaryRank.MAX_STARS).optionalFieldOf("rank", 0).forGetter(LegendaryData::rank),
            Codec.BOOL.optionalFieldOf("initialized", false).forGetter(LegendaryData::initialized),
            Codec.BOOL.optionalFieldOf("reward_claimed", false).forGetter(LegendaryData::rewardClaimed)
        ).apply(instance, LegendaryData::new)
    );

    public static final StreamCodec<ByteBuf, LegendaryData> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT,
        LegendaryData::rank,
        ByteBufCodecs.BOOL,
        LegendaryData::initialized,
        ByteBufCodecs.BOOL,
        LegendaryData::rewardClaimed,
        LegendaryData::new
    );

    public LegendaryData {
        rank = Math.clamp(rank, 0, LegendaryRank.MAX_STARS);
    }

    public LegendaryRank legendaryRank() {
        return LegendaryRank.of(rank);
    }

    public LegendaryData withRank(LegendaryRank value) {
        return new LegendaryData(value.stars(), true, rewardClaimed);
    }

    public LegendaryData claimed() {
        return new LegendaryData(rank, initialized, true);
    }
}
