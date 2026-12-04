package mod.azure.atomicdawn.powerarmor;

import net.minecraft.world.item.ItemStack;

public final class PowerArmorSets {

    public static final String T45 = "t45";

    public static final String EXCAVATOR = "excavator";

    private PowerArmorSets() {}

    public static String set(ItemStack stack) {
        return stack.getItem() instanceof PowerArmorPieceItem piece ? piece.set() : null;
    }

    public static boolean isFullSet(PowerArmorEntity armor, String set) {
        for (var slot : PowerArmorSlot.all()) {
            var piece = armor.getPiece(slot);
            if (!set.equals(set(piece)) || PowerArmorPieceItem.isBroken(piece)) {
                return false;
            }
        }
        return true;
    }
}
