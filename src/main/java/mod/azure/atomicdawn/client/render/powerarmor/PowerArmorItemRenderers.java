package mod.azure.atomicdawn.client.render.powerarmor;

import mod.azure.azurelib.model.AzBakedModel;
import mod.azure.azurelib.render.item.AzItemRenderer;
import mod.azure.azurelib.render.item.AzItemRendererConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.UUID;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.client.powerarmor.PowerArmorFirstPerson;
import mod.azure.atomicdawn.client.render.FirstPersonArmLayer;
import mod.azure.atomicdawn.powerarmor.PowerArmorEntity;
import mod.azure.atomicdawn.powerarmor.PowerArmorPaint;
import mod.azure.atomicdawn.powerarmor.PowerArmorPieceItem;
import mod.azure.atomicdawn.powerarmor.PowerArmorSlot;
import mod.azure.atomicdawn.registry.ADDataComponents;

public final class PowerArmorItemRenderers {

    public static final Identifier FIST_MODEL = AtomicDawn.id("geo/item/power_armor_fist.geo.json");

    private PowerArmorItemRenderers() {}

    public static final class Station extends AzItemRenderer {

        public Station() {
            super(
                AzItemRendererConfig.builder(PowerArmorStationRenderer.MODEL, PowerArmorStationRenderer.TEXTURE)
                    .disableAnimationInAllContexts()
                    .build()
            );
        }
    }

    public static final class Armor extends AzItemRenderer {

        public static final Identifier MODEL = AtomicDawn.id("geo/item/power_armor_chassis.geo.json");

        public Armor() {
            super(
                AzItemRendererConfig.builder(ignored -> MODEL, Armor::texture)
                    .disableAnimationInAllContexts()
                    .setPrerenderEntry(context -> {
                        visibility(context.bakedModel(), context.animatable());
                        return context;
                    })
                    .addRenderLayer(new PowerArmorSetLayer<UUID, ItemStack>(Armor::sets, Armor::colors))
                    .addRenderLayer(
                        new PowerArmorJetpackLayer<UUID, ItemStack>(
                            stack -> contents(stack)[PowerArmorSlot.TORSO.ordinal()]
                        )
                    )
                    .build()
            );
        }

        private static ItemStack[] contents(ItemStack stack) {
            var list = NonNullList.withSize(PowerArmorEntity.SLOT_COUNT, ItemStack.EMPTY);
            var container = stack.get(DataComponents.CONTAINER);
            if (container != null) {
                container.copyInto(list);
            }
            return list.toArray(new ItemStack[0]);
        }

        private static String[] installed(ItemStack[] items) {
            var installed = new String[PowerArmorSlot.COUNT];
            for (var slot : PowerArmorSlot.all()) {
                installed[slot.ordinal()] = items[slot.ordinal()].getItem() instanceof PowerArmorPieceItem piece
                    ? piece.set()
                    : null;
            }
            return installed;
        }

        private static Collection<String> sets(ItemStack stack) {
            var sets = new LinkedHashSet<String>();
            for (var set : installed(contents(stack))) {
                if (set != null) {
                    sets.add(set);
                }
            }
            return sets;
        }

        private static int[] colors(ItemStack stack) {
            var frame = Objects.requireNonNullElse(
                stack.get(ADDataComponents.POWER_ARMOR_PAINT.get()),
                PowerArmorPaint.NONE
            );
            return PowerArmorPaint.colors(contents(stack), frame);
        }

        private static Identifier texture(ItemStack stack) {
            return PowerArmorTextures.texture(PowerArmorTextures.FRAME, colors(stack));
        }

        private static void visibility(AzBakedModel model, ItemStack stack) {
            var items = contents(stack);
            PowerArmorModelParts.applyItem(model, installed(items), !items[PowerArmorEntity.CORE_SLOT].isEmpty());
        }
    }

    public static final class Fist extends AzItemRenderer {

        public Fist() {
            super(
                AzItemRendererConfig.builder(ignored -> FIST_MODEL, ignored -> currentTexture())
                    .disableAnimationInAllContexts()
                    .addRenderLayer(new FirstPersonArmLayer(true))
                    .setPrerenderEntry(context -> {
                        applyVisibility(context.bakedModel());
                        return context;
                    })
                    .build()
            );
        }

        private static void applyVisibility(AzBakedModel model) {
            var player = Minecraft.getInstance().player;
            var armor = player != null && player.getVehicle() instanceof PowerArmorEntity entity ? entity : null;
            var mainArm = player == null ? HumanoidArm.RIGHT : player.getMainArm();
            for (var arm : HumanoidArm.values()) {
                var slot = PowerArmorFirstPerson.slot(arm);
                var frame = model.getBoneOrNull("fist_" + slot.getSerializedName());
                if (frame == null) {
                    continue;
                }
                frame.setHidden(arm != mainArm);
                var installed = armor != null && armor.getPiece(slot).getItem() instanceof PowerArmorPieceItem piece
                    ? piece.set()
                    : null;
                for (var set : PowerArmorModelParts.sets()) {
                    var bone = model.getBoneOrNull("fist_" + PowerArmorModelParts.bone(slot, set));
                    if (bone != null) {
                        bone.setHidden(!set.equals(installed));
                    }
                }
            }
        }

        private static Identifier currentTexture() {
            var player = Minecraft.getInstance().player;
            return PowerArmorTextures.texture(
                player != null && player.getVehicle() instanceof PowerArmorEntity armor ? armor : null
            );
        }
    }
}
