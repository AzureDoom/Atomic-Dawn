package mod.azure.atomicdawn.client.hud;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

import java.util.Locale;

import mod.azure.atomicdawn.ammunition.AmmoInventory;
import mod.azure.atomicdawn.client.ClientWeaponState;
import mod.azure.atomicdawn.client.helper.ADGuiGraphics;
import mod.azure.atomicdawn.client.helper.ADGuiRenderUtil;
import mod.azure.atomicdawn.client.helper.ADHudLayer;
import mod.azure.atomicdawn.client.hud.fallout.FalloutHud;
import mod.azure.atomicdawn.client.hud.layout.HudElement;
import mod.azure.atomicdawn.client.hud.layout.HudLayout;
import mod.azure.atomicdawn.client.powerarmor.PowerArmorGauges;
import mod.azure.atomicdawn.client.weapon.ScopeClient;
import mod.azure.atomicdawn.weapon.action.WeaponActions;
import mod.azure.atomicdawn.weapon.combat.SpreadModel;
import mod.azure.atomicdawn.weapon.definition.WeaponDefinition;
import mod.azure.atomicdawn.weapon.instance.Weapons;

public final class WeaponHud implements ADHudLayer {

    private static final int COLOR = 0xFF7CFC9A;

    private static final int COLOR_DIM = 0xB07CFC9A;

    private static final int COLOR_WARN = 0xFFFFB347;

    private static final int COLOR_BACKGROUND = 0x80000000;

    private static final int COLOR_BAR_BG = 0x60FFFFFF;

    private static final int COLOR_BROKEN = 0xFFFF5050;

    @Override
    public void draw(ADGuiGraphics graphics, DeltaTracker deltaTracker) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        var hudHidden = ADGuiRenderUtil.isHudHidden();
        if (player == null || minecraft.level == null || hudHidden || player.isSpectator()) {
            return;
        }
        var stack = player.getMainHandItem();
        var definition = Weapons.definition(minecraft.level, stack);
        if (definition == null) {
            return;
        }

        var window = minecraft.getWindow();
        var width = window.getGuiScaledWidth();
        var height = window.getGuiScaledHeight();
        var font = minecraft.font;
        var state = Weapons.state(stack, definition);

        var modeText = Component.translatable(state.fireMode().translationKey());
        Component ammoText = Component.empty();
        Component reserveText = Component.empty();
        var lowAmmo = false;
        if (definition.usesAmmo()) {
            var loaded = state.loadedAmmo();
            var reserve = AmmoInventory.hasInfiniteAmmo(player)
                ? "\u221E"
                : Integer.toString(AmmoInventory.count(player, definition.ammo().item()));
            lowAmmo = lowAmmo(loaded, definition.ammo().magazineSize());
            ammoText = Component.literal(Integer.toString(loaded));
            reserveText = Component.literal(" / " + reserve);
        }
        var condition = Weapons.condition(stack, definition);
        var showCondition = definition.condition().enabled();

        var ammoWidth = font.width(ammoText) + font.width(reserveText);
        var blockWidth = Math.max(Math.max(ammoWidth, font.width(modeText)), showCondition ? 40 : 0) + 8;
        var lines = definition.usesAmmo() ? 2 : 1;
        var blockHeight = font.lineHeight * lines + 8 + (showCondition ? 5 : 0);
        var x = width - blockWidth - 8;
        var y = height - blockHeight - 8;

        var gauges = PowerArmorGauges.active();
        if (!gauges && FalloutHud.weapon()) {
            drawFallout(
                graphics,
                font,
                player,
                width,
                height,
                definition.usesAmmo(),
                state.loadedAmmo(),
                reserveCount(player, definition),
                lowAmmo,
                modeText,
                showCondition,
                condition.fraction(),
                condition.isBroken()
            );
        } else if (!gauges && HudLayout.push(graphics, HudElement.WEAPON, x, y, blockWidth, blockHeight)) {
            graphics.fill(x, y, x + blockWidth, y + blockHeight, COLOR_BACKGROUND);
            var lineY = y + 4;
            if (definition.usesAmmo()) {
                var textX = x + blockWidth - 4 - ammoWidth;
                graphics.text(font, ammoText, textX, lineY, lowAmmo ? COLOR_WARN : COLOR, true);
                graphics.text(font, reserveText, textX + font.width(ammoText), lineY, COLOR_DIM, true);
                lineY += font.lineHeight + 2;
            }
            graphics.text(font, modeText, x + blockWidth - 4 - font.width(modeText), lineY, COLOR_DIM, true);
            if (showCondition) {
                var barY = y + blockHeight - 6;
                var barWidth = blockWidth - 8;
                var fill = Math.round(barWidth * condition.fraction());
                var color = condition.isBroken() ? COLOR_BROKEN : condition.fraction() < 0.25F ? COLOR_WARN : COLOR;
                graphics.fill(x + 4, barY, x + 4 + barWidth, barY + 2, COLOR_BAR_BG);
                graphics.fill(x + 4, barY, x + 4 + fill, barY + 2, color);
            }
            HudLayout.pop(graphics);
        }

        if (!minecraft.options.getCameraType().isFirstPerson()) {
            return;
        }

        var centerX = width / 2;
        var centerY = height / 2;

        var progress = ClientWeaponState.reloadProgress();
        if (progress >= 0F) {
            var barWidth = 40;
            var barX = centerX - barWidth / 2;
            var barY = centerY + 12;
            graphics.fill(barX - 1, barY - 1, barX + barWidth + 1, barY + 3, COLOR_BACKGROUND);
            graphics.fill(barX, barY, barX + Math.round(barWidth * progress), barY + 2, COLOR);
            return;
        }

        var held = ClientWeaponState.triggerHeldTicks(ClientWeaponState.now());
        if (held > 0) {
            var total = switch (state.fireMode()) {
                case CHARGED -> definition.firing().charge().ticks();
                case SPIN_UP -> Math.max(1, definition.firing().spinUpTicks());
                default -> 1;
            };
            var fraction = (float) Math.min(1.0, held / total);
            var barWidth = 40;
            var barX = centerX - barWidth / 2;
            var barY = centerY + 12;
            graphics.fill(barX - 1, barY - 1, barX + barWidth + 1, barY + 3, COLOR_BACKGROUND);
            graphics.fill(
                barX,
                barY,
                barX + Math.round(barWidth * fraction),
                barY + 2,
                fraction >= 1F ? COLOR_WARN : COLOR
            );
        }

        if (definition.isMelee() || ScopeClient.scoped()) {
            return;
        }

        var aiming = WeaponActions.isAiming(player, stack);
        var cone = SpreadModel.coneDegrees(player, definition, ClientWeaponState.bloom(), aiming);
        var fov = Math.toRadians(minecraft.options.fov().get());
        var gap = (int) Math.round((height / 2.0) * Math.tan(Math.toRadians(cone)) / Math.tan(fov / 2.0));
        gap = Math.clamp(gap, 3, height / 4);
        drawBrackets(graphics, centerX, centerY, gap);
    }

    public static boolean lowAmmo(int loaded, int magazine) {
        return loaded < magazine && loaded <= Math.max(1, magazine / 4);
    }

    private static String reserveCount(LocalPlayer player, WeaponDefinition definition) {
        if (!definition.usesAmmo()) {
            return "";
        }
        return AmmoInventory.hasInfiniteAmmo(player)
            ? "\u221E"
            : String.format(Locale.ROOT, "%03d", AmmoInventory.count(player, definition.ammo().item()));
    }

    private static void drawFallout(
        ADGuiGraphics graphics,
        Font font,
        LocalPlayer player,
        int screenWidth,
        int screenHeight,
        boolean usesAmmo,
        int loaded,
        String reserve,
        boolean lowAmmo,
        Component modeText,
        boolean showCondition,
        float condition,
        boolean broken
    ) {
        var ammo = usesAmmo
            ? Component.literal(String.format(Locale.ROOT, "%03d", loaded))
            : Component.empty();
        var reserveText = usesAmmo ? Component.literal(" / " + reserve) : Component.empty();
        var ammoWidth = font.width(ammo) + font.width(reserveText);
        var modeWidth = font.width(modeText);
        var blockWidth = Math.max(40, modeWidth + (usesAmmo ? 6 + ammoWidth : 0));
        var rect = FalloutHud.weaponRect(screenWidth, screenHeight, blockWidth, player);
        var x = rect.x();
        var y = rect.y();
        if (!HudLayout.push(graphics, HudElement.WEAPON, x, y, rect.width(), rect.height())) {
            return;
        }
        var right = rect.right();
        if (usesAmmo) {
            var reserveX = right - font.width(reserveText);
            FalloutHud.text(graphics, font, reserveText, reserveX, y, FalloutHud.dim());
            var ammoColor = lowAmmo
                ? FalloutHud.flash(FalloutHud.warn(), FalloutHud.primary(), FalloutHud.blink(player))
                : FalloutHud.primary();
            FalloutHud.text(graphics, font, ammo, reserveX - font.width(ammo), y, ammoColor);
            FalloutHud.textRight(graphics, font, modeText, right - ammoWidth - 6, y, FalloutHud.dim());
        } else {
            FalloutHud.textRight(graphics, font, modeText, right, y, FalloutHud.dim());
        }
        if (showCondition) {
            var color = broken ? COLOR_BROKEN : condition < 0.25F ? FalloutHud.warn() : FalloutHud.dim();
            var barWidth = Math.min(rect.width(), 48);
            FalloutHud.thin(graphics, right - barWidth, y + font.lineHeight + 2, barWidth, condition, color);
        }
        HudLayout.pop(graphics);
    }

    private static void drawBrackets(ADGuiGraphics graphics, int cx, int cy, int gap) {
        var length = 3;
        graphics.fill(cx - gap - length, cy, cx - gap, cy + 1, COLOR_DIM);
        graphics.fill(cx + gap + 1, cy, cx + gap + 1 + length, cy + 1, COLOR_DIM);
        graphics.fill(cx, cy - gap - length, cx + 1, cy - gap, COLOR_DIM);
        graphics.fill(cx, cy + gap + 1, cx + 1, cy + gap + 1 + length, COLOR_DIM);
    }
}
