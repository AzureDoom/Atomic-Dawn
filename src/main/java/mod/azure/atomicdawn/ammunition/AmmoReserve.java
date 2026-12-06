package mod.azure.atomicdawn.ammunition;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;

import java.util.HashMap;
import java.util.Map;

public record AmmoReserve(Map<Item, Integer> rounds) {

    public static final AmmoReserve EMPTY = new AmmoReserve(Map.of());

    public static final StreamCodec<RegistryFriendlyByteBuf, AmmoReserve> STREAM_CODEC = ByteBufCodecs
        .<RegistryFriendlyByteBuf, Item, Integer, Map<Item, Integer>>map(
            HashMap::new,
            ByteBufCodecs.registry(Registries.ITEM),
            ByteBufCodecs.VAR_INT,
            256
        )
        .map(AmmoReserve::new, AmmoReserve::rounds);

    public AmmoReserve {
        rounds = Map.copyOf(rounds);
    }

    public int get(Item ammo) {
        return rounds.getOrDefault(ammo, 0);
    }
}
