package mod.azure.atomicdawn.client.powerarmor;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderHudLayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaHudLayers;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.client.input.ADKeyMappings;
import mod.azure.atomicdawn.client.render.powerarmor.PowerArmorFirstPersonArms;
import mod.azure.atomicdawn.client.render.powerarmor.PowerArmorTextures;
import mod.azure.atomicdawn.network.PowerArmorActionPayload;
import mod.azure.atomicdawn.network.PowerArmorLandingPayload;
import mod.azure.atomicdawn.powerarmor.PowerArmorEntity;
import mod.azure.atomicdawn.powerarmor.PowerArmorPieceItem;
import mod.azure.atomicdawn.powerarmor.PowerArmorSets;
import mod.azure.atomicdawn.powerarmor.PowerCoreItem;
import mod.azure.atomicdawn.powerarmor.upgrade.PowerArmorBonuses;
import mod.azure.atomicdawn.powerarmor.upgrade.PowerArmorEffectType;
import mod.azure.atomicdawn.powerarmor.upgrade.PowerArmorLegendary;
import mod.azure.atomicdawn.powerarmor.upgrade.PowerArmorMod;
import mod.azure.atomicdawn.powerarmor.upgrade.PowerArmorUpgrades;
import mod.azure.atomicdawn.weapon.action.VatsActions;

@EventBusSubscriber(modid = AtomicDawn.MOD_ID, value = Dist.CLIENT)
public final class PowerArmorClient {

    private static int shakeTicks;

    private static int jumpCooldown;

    private static int shakeTotal;

    private static float shakeIntensity;

    private static int flightToggleWindow;

    private static boolean jumpWasDown;

    private static long lastJetPackTime = Long.MIN_VALUE / 2;

    private PowerArmorClient() {}

    @Nullable
    public static PowerArmorEntity current() {
        var player = Minecraft.getInstance().player;
        return player != null && player.getVehicle() instanceof PowerArmorEntity armor ? armor : null;
    }

    public static boolean inPowerArmor() {
        return current() != null;
    }

    public static void onLanding(PowerArmorLandingPayload payload) {
        shakeIntensity = payload.intensity();
        shakeTotal = Math.max(8, payload.ticks());
        shakeTicks = shakeTotal;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (shakeTicks > 0) {
            shakeTicks--;
        }
        if (jumpCooldown > 0) {
            jumpCooldown--;
        }
        if (flightToggleWindow > 0) {
            flightToggleWindow--;
        }
        var minecraft = Minecraft.getInstance();
        var armor = current();
        while (ADKeyMappings.EXIT_POWER_ARMOR.consumeClick()) {
            if (armor != null) {
                ClientPacketDistributor.sendToServer(
                    PowerArmorActionPayload.slot(PowerArmorActionPayload.Action.EXIT, armor.getId(), -1)
                );
            }
        }
        if (armor == null || minecraft.gui.screen() != null) {
            jumpWasDown = false;
            return;
        }
        armor.updateRiderMovement(
            minecraft.options.keyShift.isDown(),
            minecraft.options.keyUp.isDown(),
            minecraft.options.keySprint.isDown()
        );
        var jumpDown = minecraft.options.keyJump.isDown();
        var jumpPressed = jumpDown && !jumpWasDown;
        jumpWasDown = jumpDown;
        if (tickFlight(minecraft, armor, jumpPressed)) {
            return;
        }

        if (
            jumpDown && !armor.onGround() && jumpCooldown <= 12 - 6
                && armor.canJetPack()
        ) {
            if (hasJetPackAp(minecraft)) {
                lastJetPackTime = armor.level().getGameTime();
                applyJetpackThrust(minecraft, armor);
                return;
            }
        }
        if (jumpCooldown > 0) {
            return;
        }
        if (
            jumpDown && armor.onGround() && armor.canMove()
                && armor.getPose() != Pose.CROUCHING
        ) {
            var motion = armor.getDeltaMovement();
            var boost = (float) Math.sqrt(1F + PowerArmorBonuses.of(armor).get(PowerArmorEffectType.JUMP));
            armor.setDeltaMovement(motion.x, 0.42 * boost, motion.z);
            armor.setOnGround(false);
            jumpCooldown = 12;
        }
    }

    private static void applyJetpackThrust(Minecraft minecraft, PowerArmorEntity armor) {
        var player = minecraft.player;
        if (player == null) {
            return;
        }
        var options = minecraft.options;
        var forward = (options.keyUp.isDown() ? 1 : 0) - (options.keyDown.isDown() ? 1 : 0);
        var strafe = (options.keyLeft.isDown() ? 1 : 0) - (options.keyRight.isDown() ? 1 : 0);
        var direction = new Vec3(strafe, 0, forward);
        var moving = direction.lengthSqr() > 0;
        var target = moving
            ? direction.normalize().yRot(-player.getYRot() * Mth.DEG_TO_RAD).scale(0.32)
            : Vec3.ZERO;
        var motion = armor.getDeltaMovement();
        var response = moving ? 0.30 : 0.35;
        var thrust = PowerArmorBonuses.of(armor).get(PowerArmorEffectType.JET_PACK);
        armor.setDeltaMovement(
            Mth.lerp(response, motion.x, target.x),
            Math.min(0.35, motion.y + thrust),
            Mth.lerp(response, motion.z, target.z)
        );
        armor.resetFallDistance();
    }

    public static long lastJetPackTime() {
        return lastJetPackTime;
    }

    private static boolean hasJetPackAp(Minecraft minecraft) {
        var player = minecraft.player;
        if (player == null) {
            return false;
        }
        var cost = (float) AtomicDawn.CONFIG.common.equipment.powerArmor.movement.POWER_ARMOR_JETPACK_AP_COST;
        return player.hasInfiniteMaterials() || cost <= 0F || VatsActions.actionPoints(player).points() >= cost;
    }

    private static boolean tickFlight(Minecraft minecraft, PowerArmorEntity armor, boolean jumpPressed) {
        if (jumpPressed && armor.canFly()) {
            if (flightToggleWindow > 0) {
                flightToggleWindow = 0;
                var start = !armor.isFlying();
                setFlying(armor, start);
                if (!start) {
                    return false;
                }
                var motion = armor.getDeltaMovement();
                armor.setDeltaMovement(motion.x, 0.3, motion.z);
                return true;
            }
            flightToggleWindow = 7;
        }
        if (!armor.isFlying()) {
            return false;
        }
        var up = minecraft.options.keyJump.isDown();
        var down = minecraft.options.keyShift.isDown();
        if (down && !up && armor.onGround()) {
            setFlying(armor, false);
            return false;
        }
        var motion = armor.getDeltaMovement();
        var speed = 0.3;
        var vertical = up == down ? motion.y * 0.6 : up ? speed : -speed;
        armor.setDeltaMovement(motion.x, vertical, motion.z);
        return true;
    }

    private static void setFlying(PowerArmorEntity armor, boolean flying) {
        armor.setFlying(flying);
        ClientPacketDistributor.sendToServer(PowerArmorActionPayload.flying(armor.getId(), flying));
    }

    @SubscribeEvent
    public static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isAttack()) {
            return;
        }
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        var armor = current();
        if (player == null || armor == null || !player.getMainHandItem().isEmpty()) {
            return;
        }
        var hit = minecraft.hitResult;
        if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(false);
        if (armor.canPunch()) {
            ClientPacketDistributor.sendToServer(
                PowerArmorActionPayload.slot(PowerArmorActionPayload.Action.PUNCH, armor.getId(), -1)
            );
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        var player = event.getEntity();
        if (!player.level().isClientSide() || !(player.getVehicle() instanceof PowerArmorEntity armor)) {
            return;
        }
        var from = armor.riderWalk();
        var to = player.walkAnimation;
        to.speedOld = from.speedOld;
        to.speed = from.speed;
        to.position = from.position;
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (shakeTicks <= 0) {
            return;
        }
        var progress = (shakeTicks - event.getPartialTick()) / shakeTotal;
        var amplitude = shakeIntensity * Math.max(0F, progress) * progress;
        var time = (shakeTotal - shakeTicks + event.getPartialTick()) * 2.7F;
        event.setPitch(event.getPitch() + Mth.sin(time * 3.1F) * amplitude * 6F + amplitude * 4F);
        event.setYaw(event.getYaw() + Mth.sin(time * 2.3F) * amplitude * 2F);
        event.setRoll(event.getRoll() + Mth.cos(time * 2.9F) * amplitude * 3F);
    }

    @SubscribeEvent
    public static void onGuiLayer(RenderHudLayerEvent.Pre event) {
        if (!inPowerArmor()) {
            return;
        }
        var name = event.getName();
        if (
            name.equals(VanillaHudLayers.PLAYER_HEALTH)
                || name.equals(VanillaHudLayers.ARMOR_LEVEL)
                || name.equals(VanillaHudLayers.VEHICLE_HEALTH)
                || name.equals(VanillaHudLayers.FOOD_LEVEL)
        ) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getItemStack().isEmpty() || !inPowerArmor()) {
            return;
        }
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null) {
            return;
        }
        event.setCanceled(true);
        var armor = current();
        if (armor == null) {
            return;
        }
        var pose = event.getPoseStack();
        var arm = player.getMainArm();
        pose.pushPose();
        try {
            var punch = armor.punchSeconds(event.getPartialTick());
            var step = armor.punchStep();
            if (punch >= 0F && step == 1) {
                PowerArmorFirstPersonArms.applyEmptyHandPose(pose, arm, event.getEquipProgress(), 0F);
                PowerArmorFirstPersonArms.submit(
                    pose,
                    event.getSubmitNodeCollector(),
                    armor,
                    arm,
                    event.getPackedLight()
                );
                pose.popPose();
                pose.pushPose();
                arm = arm.getOpposite();
                PowerArmorFirstPersonArms.applyPunchPose(pose, arm, event.getEquipProgress(), punch);
            } else if (punch >= 0F) {
                var seconds = step == 2
                    ? punch / 1.2F
                    : punch;
                PowerArmorFirstPersonArms.applyPunchPose(pose, arm, event.getEquipProgress(), seconds);
            } else {
                PowerArmorFirstPersonArms.applyEmptyHandPose(
                    pose,
                    arm,
                    event.getEquipProgress(),
                    event.getSwingProgress()
                );
            }
            PowerArmorFirstPersonArms.submit(pose, event.getSubmitNodeCollector(), armor, arm, event.getPackedLight());
        } finally {
            pose.popPose();
        }
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        if (stack.getItem() instanceof PowerCoreItem) {
            event.getToolTip()
                .add(
                    Component.translatable(
                        "power_armor.atomicdawn.tooltip.charge",
                        Math.round(PowerCoreItem.fraction(stack) * 100F)
                    )
                        .withStyle(ChatFormatting.GREEN)
                );
        } else if (stack.getItem() instanceof PowerArmorPieceItem piece) {
            event.getToolTip()
                .add(
                    Component.translatable(
                        "power_armor.atomicdawn.tooltip.slot",
                        Component.translatable(piece.slot().translationKey())
                    )
                        .withStyle(ChatFormatting.GRAY)
                );
            event.getToolTip()
                .add(
                    Component.translatable(
                        "power_armor.atomicdawn.tooltip.condition",
                        Math.round(PowerArmorPieceItem.condition(stack) * 100F)
                    ).withStyle(PowerArmorPieceItem.isBroken(stack) ? ChatFormatting.RED : ChatFormatting.GRAY)
                );
            addUpgradeLines(event, stack);
            var paint = PowerArmorPieceItem.paint(stack);
            if (paint != PowerArmorPieceItem.NO_PAINT) {
                event.getToolTip()
                    .add(
                        Component.translatable("power_armor.atomicdawn.tooltip.painted")
                            .withStyle(style -> style.withColor(paint))
                    );
            }
            if (PowerArmorSets.EXCAVATOR.equals(PowerArmorSets.set(stack))) {
                event.getToolTip()
                    .add(
                        Component.translatable("power_armor.atomicdawn.tooltip.set_bonus.excavator")
                            .withStyle(ChatFormatting.GOLD)
                    );
            }
            var trim = PowerArmorPieceItem.trim(stack);
            if (trim != PowerArmorPieceItem.NO_PAINT) {
                event.getToolTip()
                    .add(
                        Component.translatable("power_armor.atomicdawn.tooltip.trim_painted")
                            .withStyle(style -> style.withColor(trim))
                    );
            }
        }
    }

    private static void addUpgradeLines(ItemTooltipEvent event, ItemStack stack) {
        var upgrades = PowerArmorUpgrades.of(stack);
        var level = Minecraft.getInstance().level;
        if (upgrades.isEmpty() || level == null) {
            return;
        }
        var access = level.registryAccess();
        var tooltip = event.getToolTip();
        for (var star = 1; star <= 4; star++) {
            var id = upgrades.legendary(access, star);
            if (id != null) {
                tooltip.add(
                    Component.literal("★".repeat(star) + " ")
                        .append(Component.translatable(PowerArmorLegendary.translationKey(id)))
                        .withStyle(ChatFormatting.GOLD)
                );
            }
        }
        for (var id : upgrades.mods().values()) {
            tooltip.add(
                Component.literal("+ ")
                    .append(Component.translatable(PowerArmorMod.translationKey(id)))
                    .withStyle(ChatFormatting.AQUA)
            );
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        shakeTicks = 0;
        PowerArmorTextures.clear();
    }
}
