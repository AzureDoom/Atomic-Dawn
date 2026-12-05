package mod.azure.atomicdawn.terminal.session;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.UUID;

public record TerminalKey(
    UUID id,
    ResourceKey<Level> dimension,
    BlockPos pos
) {

    public static final Codec<TerminalKey> CODEC = RecordCodecBuilder.create(
        instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(TerminalKey::id),
            Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(TerminalKey::dimension),
            BlockPos.CODEC.fieldOf("pos").forGetter(TerminalKey::pos)
        ).apply(instance, TerminalKey::new)
    );

    public TerminalKey {
        pos = pos.immutable();
    }

    public String asString() {
        return id + "@" + dimension.identifier() + "/" + pos.asLong();
    }
}
