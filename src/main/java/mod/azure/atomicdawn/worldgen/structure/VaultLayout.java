package mod.azure.atomicdawn.worldgen.structure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.Locale;

import mod.azure.atomicdawn.worldgen.layout.LayoutDoor;
import mod.azure.atomicdawn.worldgen.layout.LayoutFacing;
import mod.azure.atomicdawn.worldgen.layout.LayoutPiece;
import mod.azure.atomicdawn.worldgen.layout.LayoutRoom;
import mod.azure.atomicdawn.worldgen.layout.LayoutRules;
import mod.azure.atomicdawn.worldgen.layout.LayoutVec;

public record VaultLayout(
    Piece entrance,
    Piece stairwell,
    Piece hub,
    List<Room> rooms,
    List<Room> caps,
    int minRooms,
    int maxRooms
) {

    private static final Codec<LayoutFacing> FACING = Codec.STRING.comapFlatMap(
        name -> {
            try {
                return DataResult.success(LayoutFacing.valueOf(name.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException exception) {
                return DataResult.error(() -> "Unknown facing " + name);
            }
        },
        facing -> facing.name().toLowerCase(Locale.ROOT)
    );

    private static final Codec<LayoutVec> VEC = BlockPos.CODEC.xmap(
        pos -> new LayoutVec(pos.getX(), pos.getY(), pos.getZ()),
        vec -> new BlockPos(vec.x(), vec.y(), vec.z())
    );

    private static final Codec<LayoutDoor> DOOR = RecordCodecBuilder.create(
        instance -> instance.group(
            VEC.fieldOf("pos").forGetter(LayoutDoor::pos),
            FACING.fieldOf("facing").forGetter(LayoutDoor::facing)
        ).apply(instance, LayoutDoor::new)
    );

    public static final Codec<Piece> PIECE = RecordCodecBuilder.create(
        instance -> instance.group(
            Identifier.CODEC.fieldOf("template").forGetter(Piece::template),
            VEC.fieldOf("size").forGetter(Piece::size),
            DOOR.listOf().fieldOf("doors").forGetter(Piece::doors)
        ).apply(instance, Piece::new)
    );

    public static final Codec<Room> ROOM = RecordCodecBuilder.create(
        instance -> instance.group(
            PIECE.fieldOf("piece").forGetter(Room::piece),
            Codec.intRange(0, 1000).optionalFieldOf("weight", 1).forGetter(Room::weight),
            Codec.intRange(0, 16).optionalFieldOf("min", 0).forGetter(Room::min),
            Codec.intRange(-1, 64).optionalFieldOf("max", -1).forGetter(Room::max)
        ).apply(instance, Room::new)
    );

    public static final Codec<VaultLayout> CODEC = RecordCodecBuilder.create(
        instance -> instance.group(
            PIECE.fieldOf("entrance").forGetter(VaultLayout::entrance),
            PIECE.fieldOf("stairwell").forGetter(VaultLayout::stairwell),
            PIECE.fieldOf("hub").forGetter(VaultLayout::hub),
            ROOM.listOf().fieldOf("rooms").forGetter(VaultLayout::rooms),
            ROOM.listOf().fieldOf("caps").forGetter(VaultLayout::caps),
            Codec.intRange(0, 64).optionalFieldOf("min_rooms", 4).forGetter(VaultLayout::minRooms),
            Codec.intRange(1, 64).optionalFieldOf("max_rooms", 12).forGetter(VaultLayout::maxRooms)
        ).apply(instance, VaultLayout::new)
    );

    public LayoutRules rules() {
        return new LayoutRules(
            entrance.toLayout(),
            stairwell.toLayout(),
            hub.toLayout(),
            rooms.stream().map(Room::toLayout).toList(),
            caps.stream().map(Room::toLayout).toList(),
            minRooms,
            maxRooms
        );
    }

    public record Piece(
        Identifier template,
        LayoutVec size,
        List<LayoutDoor> doors
    ) {

        public LayoutPiece toLayout() {
            return new LayoutPiece(template.toString(), size, doors);
        }
    }

    public record Room(
        Piece piece,
        int weight,
        int min,
        int max
    ) {

        public LayoutRoom toLayout() {
            return new LayoutRoom(piece.toLayout(), weight, min, max);
        }
    }
}
