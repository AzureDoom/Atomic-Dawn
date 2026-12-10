package mod.azure.atomicdawn.worldgen.settlement.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.helper.ADSerialization;
import mod.azure.atomicdawn.worldgen.settlement.planning.Bounds;

public final class SettlementPieceData {

    public static final int PIECE_VERSION = 1;

    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    private SettlementPieceData() {}

    public static void putBounds(CompoundTag tag, String prefix, Bounds bounds) {
        tag.putInt(prefix + "MinX", bounds.minX());
        tag.putInt(prefix + "MinZ", bounds.minZ());
        tag.putInt(prefix + "MaxX", bounds.maxX());
        tag.putInt(prefix + "MaxZ", bounds.maxZ());
    }

    public static Bounds getBounds(CompoundTag tag, String prefix) {
        return Bounds.of(
            ADSerialization.getInt(tag, prefix + "MinX", 0),
            ADSerialization.getInt(tag, prefix + "MinZ", 0),
            ADSerialization.getInt(tag, prefix + "MaxX", 0),
            ADSerialization.getInt(tag, prefix + "MaxZ", 0)
        );
    }

    public static Rotation rotation(int degrees) {
        return switch (Math.floorMod(degrees / 90, 4)) {
            case 1 -> Rotation.CLOCKWISE_90;
            case 2 -> Rotation.CLOCKWISE_180;
            case 3 -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    public static boolean fillable(BlockState state) {
        return state.isAir() || state.canBeReplaced() || !state.getFluidState().isEmpty();
    }

    public static void set(WorldGenLevel level, BoundingBox box, BlockPos pos, BlockState state) {
        if (box.isInside(pos)) {
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }
    }

    public static void warnOnce(String key, String message, Object... args) {
        if (WARNED.add(key)) {
            AtomicDawn.LOGGER.warn("[Atomic Dawn settlements] {}, {}", message, args);
        }
    }
}
