package mod.azure.atomicdawn.worldgen.structure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import mod.azure.azurelib.platform.Services;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.helper.ADWorldgenUtil;
import mod.azure.atomicdawn.registry.ADStructureTypes;

public class LandmarkComplexStructure extends Structure {

    public static final int REFERENCE_RADIUS = 8;

    public static final MapCodec<LandmarkComplexStructure> CODEC = RecordCodecBuilder.mapCodec(
        instance -> instance.group(
            settingsCodec(instance),
            LandmarkPart.CODEC.listOf().fieldOf("parts").forGetter(structure -> structure.parts),
            BlockPos.CODEC.fieldOf("size").forGetter(structure -> structure.size),
            BlockPos.CODEC.fieldOf("anchor").forGetter(structure -> structure.anchor),
            Codec.intRange(-64, 64).optionalFieldOf("y_offset", 0).forGetter(structure -> structure.yOffset),
            Codec.intRange(0, 64).optionalFieldOf("max_variation", 8).forGetter(structure -> structure.maxVariation),
            Codec.intRange(4, 64).optionalFieldOf("sample_spacing", 16).forGetter(structure -> structure.sampleSpacing),
            LandmarkFoundation.CODEC.optionalFieldOf("foundation", LandmarkFoundation.NONE)
                .forGetter(structure -> structure.foundation),
            Codec.BOOL.optionalFieldOf("random_rotation", true).forGetter(structure -> structure.randomRotation),
            Codec.floatRange(0.0F, 1.0F)
                .optionalFieldOf("max_water_ratio", 0.0F)
                .forGetter(structure -> structure.maxWaterRatio),
            Codec.intRange(0, 64).optionalFieldOf("site_search", 0).forGetter(structure -> structure.siteSearch)
        ).apply(instance, LandmarkComplexStructure::new)
    );

    private static final int[][] SEARCH_OFFSETS = {
        { 0, 0 },
        { 1, 0 },
        { -1, 0 },
        { 0, 1 },
        { 0, -1 },
        { 1, 1 },
        { -1, -1 },
        { 1, -1 },
        { -1, 1 }
    };

    private static final Set<Identifier> WARNED = ConcurrentHashMap.newKeySet();

    private final List<LandmarkPart> parts;

    private final BlockPos size;

    private final BlockPos anchor;

    private final int yOffset;

    private final int maxVariation;

    private final int sampleSpacing;

    private final LandmarkFoundation foundation;

    private final boolean randomRotation;

    private final float maxWaterRatio;

    private final int siteSearch;

    public LandmarkComplexStructure(
        StructureSettings settings,
        List<LandmarkPart> parts,
        BlockPos size,
        BlockPos anchor,
        int yOffset,
        int maxVariation,
        int sampleSpacing,
        LandmarkFoundation foundation,
        boolean randomRotation,
        float maxWaterRatio,
        int siteSearch
    ) {
        super(settings);
        this.parts = List.copyOf(parts);
        this.size = size;
        this.anchor = anchor;
        this.yOffset = yOffset;
        this.maxVariation = maxVariation;
        this.sampleSpacing = sampleSpacing;
        this.foundation = foundation;
        this.randomRotation = randomRotation;
        this.maxWaterRatio = maxWaterRatio;
        this.siteSearch = siteSearch;
    }

    @Override
    protected @NotNull Optional<GenerationStub> findGenerationPoint(@NotNull GenerationContext context) {
        var chunk = context.chunkPos();
        return plan(context, chunk).map(
            plan -> new GenerationStub(
                plan.center(),
                builder -> addPieces(builder, context, plan, reach(context, chunk), null, BlockPos.ZERO)
            )
        );
    }

    public Optional<Plan> plan(GenerationContext context, ChunkPos chunk) {
        var rotation = rotationFor(context.seed(), chunk);
        var origin = new BlockPos(chunk.getMiddleBlockX(), 0, chunk.getMiddleBlockZ());
        for (var offset : SEARCH_OFFSETS) {
            if (siteSearch == 0 && (offset[0] != 0 || offset[1] != 0)) {
                break;
            }
            var center = origin.offset(offset[0] * siteSearch, 0, offset[1] * siteSearch);
            var found = tryCenter(context, chunk, center, rotation);
            if (found.isPresent()) {
                return found;
            }
        }
        return Optional.empty();
    }

    private Optional<Plan> tryCenter(GenerationContext context, ChunkPos chunk, BlockPos center, Rotation rotation) {
        var middle = ADWorldgenUtil.firstFreeHeight(
            context,
            center.getX(),
            center.getZ(),
            Heightmap.Types.WORLD_SURFACE_WG
        );
        var biome = ADWorldgenUtil.noiseBiome(context, center.getX(), middle, center.getZ());
        if (!biomes().contains(biome)) {
            return reject(chunk, "biome");
        }
        var first = toWorld(center, rotation, 0, 0, 0);
        var last = toWorld(center, rotation, size.getX() - 1, 0, size.getZ() - 1);
        var minX = Math.min(first.getX(), last.getX());
        var maxX = Math.max(first.getX(), last.getX());
        var minZ = Math.min(first.getZ(), last.getZ());
        var maxZ = Math.max(first.getZ(), last.getZ());
        var survey = new Survey(middle);
        var coarse = survey.sample(context, minX, minZ, maxX, maxZ, 2);
        if (coarse != null) {
            return reject(chunk, coarse);
        }
        var fine = survey.sample(context, minX, minZ, maxX, maxZ, 0);
        if (fine != null) {
            return reject(chunk, fine);
        }
        var baseY = survey.average() + yOffset;
        var world = context.heightAccessor();
        if (baseY <= world.getMinY() || baseY + size.getY() - 1 > world.getMaxY()) {
            return reject(chunk, "height " + baseY);
        }
        return Optional.of(new Plan(center.atY(baseY), rotation));
    }

    private Optional<Plan> reject(ChunkPos chunk, String reason) {
        if (AtomicDawn.LOGGER.isDebugEnabled() && Services.PLATFORM.isDevelopmentEnvironment()) {
            AtomicDawn.LOGGER.debug(
                "[Atomic Dawn landmarks] Rejected site at {},{}: {}",
                chunk.getMiddleBlockX(),
                chunk.getMiddleBlockZ(),
                reason
            );
        }
        return Optional.empty();
    }

    private final class Survey {

        private int lowest;

        private int highest;

        private long total;

        private int count;

        private int samples;

        private int wet;

        private Survey(int seed) {
            this.lowest = seed;
            this.highest = seed;
        }

        private @Nullable String sample(
            GenerationContext context,
            int minX,
            int minZ,
            int maxX,
            int maxZ,
            int fixedSteps
        ) {
            var stepsX = fixedSteps > 0 ? fixedSteps : Math.max(1, Math.ceilDiv(maxX - minX, sampleSpacing));
            var stepsZ = fixedSteps > 0 ? fixedSteps : Math.max(1, Math.ceilDiv(maxZ - minZ, sampleSpacing));
            for (var i = 0; i <= stepsX; i++) {
                var x = i == stepsX ? maxX : minX + (maxX - minX) * i / stepsX;
                for (var j = 0; j <= stepsZ; j++) {
                    var z = j == stepsZ ? maxZ : minZ + (maxZ - minZ) * j / stepsZ;
                    var surface = ADWorldgenUtil.firstFreeHeight(context, x, z, Heightmap.Types.WORLD_SURFACE_WG);
                    var floor = ADWorldgenUtil.firstFreeHeight(context, x, z, Heightmap.Types.OCEAN_FLOOR_WG);
                    samples++;
                    if (surface != floor) {
                        wet++;
                        if (maxWaterRatio <= 0.0F) {
                            return "water " + wet + "/" + samples;
                        }
                        continue;
                    }
                    lowest = Math.min(lowest, surface);
                    highest = Math.max(highest, surface);
                    if (highest - lowest > maxVariation) {
                        return "variation " + (highest - lowest);
                    }
                    if (fixedSteps == 0) {
                        total += surface;
                        count++;
                    }
                }
            }
            if (fixedSteps == 0 && wet > samples * maxWaterRatio) {
                return "water " + wet + "/" + samples;
            }
            return null;
        }

        private int average() {
            return count == 0 ? lowest : (int) Math.floorDiv(total, count);
        }
    }

    public void addPieces(
        StructurePiecesBuilder builder,
        GenerationContext context,
        Plan plan,
        BoundingBox clip,
        @Nullable BoundingBox exclude,
        BlockPos direction
    ) {
        var templates = context.structureTemplateManager();
        var rotation = plan.rotation();
        for (var part : parts) {
            var loaded = templates.get(part.template());
            if (loaded.isEmpty()) {
                if (WARNED.add(part.template())) {
                    AtomicDawn.LOGGER.warn(
                        "[Atomic Dawn landmarks] Missing template {}; part skipped",
                        part.template()
                    );
                }
                continue;
            }
            var extent = loaded.get().getSize();
            var offset = part.offset();
            var origin = toWorld(plan.center(), rotation, offset.getX(), offset.getY(), offset.getZ());
            var far = origin.offset(
                new BlockPos(extent.getX() - 1, extent.getY() - 1, extent.getZ() - 1).rotate(rotation)
            );
            var bounds = BoundingBox.fromCorners(origin, far);
            var grounded = new BoundingBox(
                bounds.minX(),
                Math.min(bounds.minY(), plan.center().getY()),
                bounds.minZ(),
                bounds.maxX(),
                bounds.maxY(),
                bounds.maxZ()
            );
            var box = intersect(grounded, clip);
            if (box != null && exclude != null) {
                box = trim(box, exclude, direction);
            }
            if (box == null) {
                continue;
            }
            var base = offset.getY() == 0;
            builder.addPiece(new LandmarkPartPiece(part.template(), origin, rotation, box, base, foundation));
        }
    }

    public BlockPos toWorld(BlockPos center, Rotation rotation, int x, int y, int z) {
        return center.offset(new BlockPos(x - anchor.getX(), y, z - anchor.getZ()).rotate(rotation));
    }

    public Rotation rotationFor(long seed, ChunkPos chunk) {
        if (!randomRotation) {
            return Rotation.NONE;
        }
        var chunkX = (long) SectionPos.blockToSectionCoord(chunk.getMinBlockX());
        var chunkZ = (long) SectionPos.blockToSectionCoord(chunk.getMinBlockZ());
        return Rotation.getRandom(RandomSource.create(seed ^ (chunkX * 341873128712L + chunkZ * 132897987541L)));
    }

    public static BoundingBox reach(GenerationContext context, ChunkPos chunk) {
        var world = context.heightAccessor();
        var radius = REFERENCE_RADIUS * 16;
        return new BoundingBox(
            chunk.getMinBlockX() - radius,
            world.getMinY(),
            chunk.getMinBlockZ() - radius,
            chunk.getMaxBlockX() + radius,
            world.getMaxY(),
            chunk.getMaxBlockZ() + radius
        );
    }

    public static @Nullable BoundingBox intersect(BoundingBox a, BoundingBox b) {
        var minX = Math.max(a.minX(), b.minX());
        var minY = Math.max(a.minY(), b.minY());
        var minZ = Math.max(a.minZ(), b.minZ());
        var maxX = Math.min(a.maxX(), b.maxX());
        var maxY = Math.min(a.maxY(), b.maxY());
        var maxZ = Math.min(a.maxZ(), b.maxZ());
        if (minX > maxX || minY > maxY || minZ > maxZ) {
            return null;
        }
        return new BoundingBox(minX, minY, minZ, maxX, maxY, maxZ);
    }

    private static @Nullable BoundingBox trim(BoundingBox box, BoundingBox exclude, BlockPos direction) {
        var minX = direction.getX() > 0 ? Math.max(box.minX(), exclude.maxX() + 1) : box.minX();
        var maxX = direction.getX() < 0 ? Math.min(box.maxX(), exclude.minX() - 1) : box.maxX();
        var minZ = direction.getZ() > 0 ? Math.max(box.minZ(), exclude.maxZ() + 1) : box.minZ();
        var maxZ = direction.getZ() < 0 ? Math.min(box.maxZ(), exclude.minZ() - 1) : box.maxZ();
        if (minX > maxX || minZ > maxZ) {
            return null;
        }
        return new BoundingBox(minX, box.minY(), minZ, maxX, box.maxY(), maxZ);
    }

    @Override
    public @NotNull StructureType<?> type() {
        return ADStructureTypes.LANDMARK_COMPLEX.get();
    }

    public record Plan(
        BlockPos center,
        Rotation rotation
    ) {}
}
