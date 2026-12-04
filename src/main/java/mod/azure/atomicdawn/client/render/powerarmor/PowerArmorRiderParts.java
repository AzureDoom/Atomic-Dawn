package mod.azure.atomicdawn.client.render.powerarmor;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;

import java.util.Map;
import java.util.WeakHashMap;

import mod.azure.atomicdawn.powerarmor.PowerArmorEntity;
import mod.azure.atomicdawn.powerarmor.PowerArmorTransition;

public final class PowerArmorRiderParts {

    public static final float ENTER_SEALED_SECONDS = 3.7F;

    public static final float EXIT_UNSEALED_SECONDS = 0.2F;

    private static final float HIDDEN_SCALE = 1.0E-4F;

    private static final Map<PlayerModel, Boolean> HIDDEN = new WeakHashMap<>();

    private PowerArmorRiderParts() {}

    private static ModelPart[] parts(PlayerModel model) {
        return new ModelPart[] { model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg };
    }

    public static void restore(PlayerModel model) {
        if (HIDDEN.remove(model) == null) {
            return;
        }
        for (var part : parts(model)) {
            part.visible = true;
            part.xScale = 1F;
            part.yScale = 1F;
            part.zScale = 1F;
        }
    }

    public static void hide(PlayerModel model) {
        for (var part : parts(model)) {
            part.visible = false;
        }
        for (var arm : new ModelPart[] { model.rightArm, model.leftArm }) {
            arm.xScale = HIDDEN_SCALE;
            arm.yScale = HIDDEN_SCALE;
            arm.zScale = HIDDEN_SCALE;
        }
        HIDDEN.put(model, Boolean.TRUE);
    }

    public static boolean sealed(PowerArmorEntity armor, float partialTick) {
        var transition = armor.transition();
        if (transition == PowerArmorTransition.ENTERING) {
            return armor.transitionSeconds(partialTick) >= ENTER_SEALED_SECONDS;
        }
        if (transition == PowerArmorTransition.EXITING) {
            return armor.transitionSeconds(partialTick) < EXIT_UNSEALED_SECONDS;
        }
        return true;
    }
}
