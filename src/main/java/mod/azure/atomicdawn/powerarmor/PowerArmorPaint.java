package mod.azure.atomicdawn.powerarmor;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;
import java.util.Locale;

import mod.azure.atomicdawn.registry.ADDataComponents;

@SuppressWarnings("unused")
public final class PowerArmorPaint {

    public static final int NONE = -1;

    public static final int FRAME_ZONE = PowerArmorSlot.COUNT * 2;

    public static final int ZONE_COUNT = FRAME_ZONE + 1;

    public enum Layer {

        PLATE,
        TRIM;

        public String translationKey() {
            return "power_armor.atomicdawn.paint." + name().toLowerCase(Locale.ROOT);
        }

        DataComponentType<Integer> component() {
            return this == PLATE
                ? ADDataComponents.POWER_ARMOR_PAINT.get()
                : ADDataComponents.POWER_ARMOR_TRIM_PAINT.get();
        }
    }

    private PowerArmorPaint() {}

    public static int zone(PowerArmorSlot slot, Layer layer) {
        return layer.ordinal() * PowerArmorSlot.COUNT + slot.ordinal();
    }

    public static boolean isPieceZone(int zone) {
        return zone >= 0 && zone < FRAME_ZONE;
    }

    public static boolean isValidZone(int zone) {
        return zone >= 0 && zone < ZONE_COUNT;
    }

    public static PowerArmorSlot slot(int zone) {
        return PowerArmorSlot.byIndex(zone % PowerArmorSlot.COUNT);
    }

    public static Layer layer(int zone) {
        return zone >= PowerArmorSlot.COUNT ? Layer.TRIM : Layer.PLATE;
    }

    public static int color(ItemStack piece, Layer layer) {
        if (piece.isEmpty()) {
            return NONE;
        }
        var value = piece.get(layer.component());
        return value == null ? NONE : value & 0xFFFFFF;
    }

    public static boolean has(ItemStack piece, Layer layer) {
        return !piece.isEmpty() && piece.has(layer.component());
    }

    public static ItemStack with(ItemStack piece, Layer layer, int color) {
        var copy = piece.copy();
        if (color == NONE) {
            copy.remove(layer.component());
        } else {
            copy.set(layer.component(), color & 0xFFFFFF);
        }
        return copy;
    }

    public static int color(PowerArmorEntity armor, int zone) {
        if (zone == FRAME_ZONE) {
            return armor.framePaint();
        }
        return color(armor.getPiece(slot(zone)), layer(zone));
    }

    public static int[] colors(ItemStack[] pieces, int frame) {
        var colors = new int[ZONE_COUNT];
        Arrays.fill(colors, NONE);
        for (var slot : PowerArmorSlot.all()) {
            var piece = pieces[slot.ordinal()];
            if (piece == null) {
                continue;
            }
            for (var layer : Layer.values()) {
                colors[zone(slot, layer)] = color(piece, layer);
            }
        }
        colors[FRAME_ZONE] = frame;
        return colors;
    }

    public static int[] colors(PowerArmorEntity armor) {
        var colors = new int[ZONE_COUNT];
        Arrays.fill(colors, NONE);
        for (var slot : PowerArmorSlot.all()) {
            var piece = armor.getPiece(slot);
            for (var layer : Layer.values()) {
                colors[zone(slot, layer)] = color(piece, layer);
            }
        }
        colors[FRAME_ZONE] = armor.framePaint();
        return colors;
    }
}
