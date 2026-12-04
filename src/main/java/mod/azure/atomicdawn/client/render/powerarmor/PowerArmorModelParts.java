package mod.azure.atomicdawn.client.render.powerarmor;

import mod.azure.azurelib.model.AzBakedModel;
import mod.azure.azurelib.model.AzBone;
import mod.azure.azurelib.render.AzRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.WeakHashMap;

import mod.azure.atomicdawn.powerarmor.PowerArmorEntity;
import mod.azure.atomicdawn.powerarmor.PowerArmorPieceItem;
import mod.azure.atomicdawn.powerarmor.PowerArmorSlot;

public final class PowerArmorModelParts {

    public static final String ROOT_BONE = "root";

    public static final String CORE_BONE = "core";

    public record PieceBone(
        PowerArmorSlot slot,
        String set
    ) {}

    private record Binding(
        AzBone bone,
        PieceBone piece
    ) {}

    private static final Map<AzBakedModel, List<Binding>> BINDINGS = Collections.synchronizedMap(new WeakHashMap<>());

    private static Set<String> sets;

    private PowerArmorModelParts() {}

    public static String bone(PowerArmorSlot slot, String set) {
        return slot.getSerializedName() + "_" + set;
    }

    public static Set<String> sets() {
        if (sets == null) {
            var found = new TreeSet<String>();
            for (var item : BuiltInRegistries.ITEM) {
                if (item instanceof PowerArmorPieceItem piece) {
                    found.add(piece.set());
                }
            }
            sets = found;
        }
        return sets;
    }

    @Nullable
    public static PieceBone piece(String name) {
        for (var slot : PowerArmorSlot.all()) {
            for (var set : sets()) {
                var prefix = bone(slot, set);
                if (name.equals(prefix) || name.startsWith(prefix + "_")) {
                    return new PieceBone(slot, set);
                }
            }
        }
        return null;
    }

    public static boolean isFirstPersonRider(PowerArmorEntity armor) {
        var minecraft = Minecraft.getInstance();
        return minecraft.player != null && armor.hasPassenger(minecraft.player)
            && minecraft.options.getCameraType().isFirstPerson();
    }

    private static List<Binding> bindings(AzBakedModel model) {
        return BINDINGS.computeIfAbsent(model, ignored -> {
            var list = new ArrayList<Binding>();
            for (var bone : model.getBonesByName().values()) {
                var piece = piece(bone.getName());
                if (piece != null) {
                    list.add(new Binding(bone, piece));
                }
            }
            return list;
        });
    }

    @Nullable
    private static String installedSet(PowerArmorEntity armor, PowerArmorSlot slot) {
        return armor.getPiece(slot).getItem() instanceof PowerArmorPieceItem piece ? piece.set() : null;
    }

    private static void showAll(AzBakedModel model) {
        for (var bone : model.getBonesByName().values()) {
            bone.setHidden(false);
        }
    }

    public static void applyItem(AzBakedModel model, String[] installed, boolean core) {
        for (var bone : model.getBonesByName().values()) {
            var piece = piece(bone.getName());
            bone.setHidden(piece != null && !piece.set().equals(installed[piece.slot().ordinal()]));
        }
        var coreBone = model.getBoneOrNull(CORE_BONE);
        if (coreBone != null) {
            coreBone.setHidden(!core);
        }
    }

    public static void apply(PowerArmorEntity armor, AzBakedModel model) {
        showAll(model);
        var hideAll = !AzRenderContext.isGuiRender() && isFirstPersonRider(armor);
        var root = model.getBoneOrNull(ROOT_BONE);
        if (root != null) {
            root.setHidden(hideAll);
        }
        if (hideAll) {
            return;
        }
        var installed = new String[PowerArmorSlot.COUNT];
        for (var slot : PowerArmorSlot.all()) {
            installed[slot.ordinal()] = installedSet(armor, slot);
        }
        for (var binding : bindings(model)) {
            var piece = binding.piece();
            binding.bone().setHidden(!piece.set().equals(installed[piece.slot().ordinal()]));
        }
        var core = model.getBoneOrNull(CORE_BONE);
        if (core != null) {
            core.setHidden(armor.getCore().isEmpty());
        }
    }
}
