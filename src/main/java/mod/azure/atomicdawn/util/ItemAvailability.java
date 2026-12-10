package mod.azure.atomicdawn.util;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.EnumSet;

import mod.azure.atomicdawn.armor.ArmorPieceItem;
import mod.azure.atomicdawn.armor.ArmorSet;

public final class ItemAvailability {

    private static final EnumSet<ArmorSet> AVAILABLE_ARMOR = EnumSet.noneOf(ArmorSet.class);

    static {
        for (var set : ArmorSet.values()) {
            var name = set.getSerializedName();
            if (set == ArmorSet.NCR_RANGER) {
                if (exists("geo/armor/ncr_ranger_armor.geo.json") && exists("textures/armor/ncr_ranger.png")) {
                    AVAILABLE_ARMOR.add(set);
                }
            } else if (
                exists("equipment/" + name + ".json")
                    && exists("textures/entity/equipment/humanoid/" + name + ".png")
                    && exists("textures/entity/equipment/humanoid_leggings/" + name + ".png")
            ) {
                AVAILABLE_ARMOR.add(set);
            }
        }
    }

    private ItemAvailability() {}

    private static boolean exists(String path) {
        return ItemAvailability.class.getResource("/assets/atomicdawn/" + path) != null;
    }

    public static boolean available(ArmorSet set) {
        return AVAILABLE_ARMOR.contains(set);
    }

    public static boolean available(Item item) {
        return !(item instanceof ArmorPieceItem armor) || available(armor.set());
    }

    public static boolean available(ItemStack stack) {
        return stack.isEmpty() || available(stack.getItem());
    }
}
