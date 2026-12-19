package mod.azure.atomicdawn.worldgen.structure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

import mod.azure.atomicdawn.registry.ADStructureTypes;

public class LandmarkComplexExtension extends Structure {

    public static final MapCodec<LandmarkComplexExtension> CODEC = RecordCodecBuilder.mapCodec(
        instance -> instance.group(
            settingsCodec(instance),
            Identifier.CODEC.fieldOf("primary").forGetter(structure -> structure.primary),
            Identifier.CODEC.fieldOf("primary_set").forGetter(structure -> structure.primarySet),
            Codec.intRange(-16, 16).fieldOf("chunk_offset_x").forGetter(structure -> structure.chunkOffsetX),
            Codec.intRange(-16, 16).fieldOf("chunk_offset_z").forGetter(structure -> structure.chunkOffsetZ)
        ).apply(instance, LandmarkComplexExtension::new)
    );

    private final Identifier primary;

    private final Identifier primarySet;

    private final int chunkOffsetX;

    private final int chunkOffsetZ;

    public LandmarkComplexExtension(
        StructureSettings settings,
        Identifier primary,
        Identifier primarySet,
        int chunkOffsetX,
        int chunkOffsetZ
    ) {
        super(settings);
        this.primary = primary;
        this.primarySet = primarySet;
        this.chunkOffsetX = chunkOffsetX;
        this.chunkOffsetZ = chunkOffsetZ;
    }

    @Override
    protected @NotNull Optional<GenerationStub> findGenerationPoint(@NotNull GenerationContext context) {
        var access = context.registryAccess();
        var structure = access.get(ResourceKey.create(Registries.STRUCTURE, primary)).map(Holder::value).orElse(null);
        if (!(structure instanceof LandmarkComplexStructure complex)) {
            return Optional.empty();
        }
        var set = access.get(ResourceKey.create(Registries.STRUCTURE_SET, primarySet)).map(Holder::value).orElse(null);
        if (set == null || !(set.placement() instanceof RandomSpreadStructurePlacement spread)) {
            return Optional.empty();
        }
        var chunk = context.chunkPos();
        var chunkX = SectionPos.blockToSectionCoord(chunk.getMinBlockX());
        var chunkZ = SectionPos.blockToSectionCoord(chunk.getMinBlockZ());
        for (var rotation : Rotation.values()) {
            var shift = new BlockPos(chunkOffsetX, 0, chunkOffsetZ).rotate(rotation);
            var origin = new ChunkPos(chunkX - shift.getX(), chunkZ - shift.getZ());
            var potential = spread.getPotentialStructureChunk(
                context.seed(),
                chunkX - shift.getX(),
                chunkZ - shift.getZ()
            );
            if (!potential.equals(origin) || complex.rotationFor(context.seed(), origin) != rotation) {
                continue;
            }
            var plan = complex.plan(context, origin);
            if (plan.isEmpty()) {
                return Optional.empty();
            }
            var found = plan.get();
            var exclude = LandmarkComplexStructure.reach(context, origin);
            var clip = LandmarkComplexStructure.reach(context, chunk);
            return Optional.of(
                new GenerationStub(
                    found.center(),
                    builder -> complex.addPieces(builder, context, found, clip, exclude, shift)
                )
            );
        }
        return Optional.empty();
    }

    @Override
    public @NotNull StructureType<?> type() {
        return ADStructureTypes.LANDMARK_COMPLEX_EXTENSION.get();
    }
}
