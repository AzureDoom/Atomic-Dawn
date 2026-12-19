package mod.azure.atomicdawn.worldgen.structure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

public record LandmarkPart(
    Identifier template,
    BlockPos offset
) {

    public static final Codec<LandmarkPart> CODEC = RecordCodecBuilder.create(
        instance -> instance.group(
            Identifier.CODEC.fieldOf("template").forGetter(LandmarkPart::template),
            BlockPos.CODEC.fieldOf("offset").forGetter(LandmarkPart::offset)
        ).apply(instance, LandmarkPart::new)
    );
}
