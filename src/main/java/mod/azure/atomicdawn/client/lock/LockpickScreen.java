package mod.azure.atomicdawn.client.lock;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import mod.azure.atomicdawn.client.helper.ADGuiGraphics;
import mod.azure.atomicdawn.client.helper.ADGuiInput;
import mod.azure.atomicdawn.client.helper.ADScreen;
import mod.azure.atomicdawn.client.pipboy.PipBoyDraw;
import mod.azure.atomicdawn.lock.BobbyPins;
import mod.azure.atomicdawn.lock.LockLevel;
import mod.azure.atomicdawn.network.LockpickActionPayload;
import mod.azure.atomicdawn.network.LockpickStatePayload;

public final class LockpickScreen extends ADScreen {

    private static final int GREEN = 0xFF8DFF67;

    private static final int DIM_GREEN = 0xFF72B75D;

    private static final int WARNING = 0xFFFFB45F;

    private final BlockPos pos;

    private final RandomSource random = RandomSource.create();

    private int pins;

    private float pinHealth = 1F;

    private float pinAngle;

    private float turn;

    private float prevTurn;

    private float maxTurn = -1F;

    private boolean turning;

    private boolean openSent;

    private boolean straining;

    private boolean finished;

    private boolean closed;

    private int ticks;

    private int strainTicks;

    private int brokenTicks;

    private int finishTicks;

    public LockpickScreen(BlockPos pos, LockLevel level, int pins) {
        super(Component.translatable("screen.atomicdawn.lockpick.title", level.component()));
        this.pos = pos;
        this.pins = pins;
    }

    public void onState(LockpickStatePayload payload) {
        if (finished || closed) {
            return;
        }
        pins = payload.pins();
        pinHealth = payload.pinHealth();
        switch (payload.status()) {
            case PROBE -> {
                if (turning && maxTurn < 0F) {
                    maxTurn = payload.maxTurn();
                }
            }
            case STRAIN -> {}
            case PIN_BROKEN -> {
                release();
                brokenTicks = 20;
                turn = 0F;
                prevTurn = 0F;
            }
            case REJECTED -> release();
            case SUCCESS -> {
                finished = true;
                turning = false;
                straining = false;
            }
            case FAILED -> {
                closed = true;
                onClose();
            }
        }
    }

    private void release() {
        turning = false;
        straining = false;
        openSent = false;
        maxTurn = -1F;
        strainTicks = 0;
    }

    private int centerX() {
        return width / 2;
    }

    private int centerY() {
        return Math.round(height * 0.43F);
    }

    private int radius() {
        return Math.clamp(Math.min(width / 5, (height - 65) / 3), 18, 120);
    }

    private float angleFrom(double mouseX, double mouseY) {
        var dx = mouseX - centerX();
        var dy = mouseY - centerY();
        if (dx * dx + dy * dy < 4.0) {
            return pinAngle;
        }
        return Math.clamp((float) Math.toDegrees(Math.atan2(dx, -dy)), -90F, 90F);
    }

    private void playUi(SoundEvent sound, float pitch, float volume) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(Holder.direct(sound), pitch, volume));
    }

    @Override
    public void tick() {
        super.tick();
        ticks++;
        prevTurn = turn;
        if (minecraft.player == null) {
            onClose();
            return;
        }
        if (minecraft.player.distanceToSqr(Vec3.atCenterOf(pos)) > 8.0 * 8.0) {
            onClose();
            return;
        }
        if (brokenTicks > 0) {
            brokenTicks--;
        }
        if (finished) {
            turn = Math.min(1F, turn + 0.08F);
            if (++finishTicks >= 16) {
                onClose();
            }
            return;
        }
        if (turning && maxTurn >= 0F) {
            if (turn < maxTurn) {
                straining = false;
                turn = Math.min(maxTurn, turn + 0.08F);
                if (ticks % 3 == 0) {
                    playUi(SoundEvents.TRIPWIRE_CLICK_ON, 1.8F + random.nextFloat() * 0.2F, 0.25F);
                }
            } else if (maxTurn >= 1F) {
                straining = false;
                if (!openSent) {
                    openSent = true;
                    LockpickClient.send(LockpickActionPayload.Action.OPEN, pinAngle);
                }
            } else {
                straining = true;
                if (strainTicks % 4 == 0) {
                    LockpickClient.send(LockpickActionPayload.Action.STRAIN, pinAngle);
                }
                if (strainTicks % 6 == 0) {
                    playUi(SoundEvents.CHEST_LOCKED, 1.7F, 0.2F);
                }
                strainTicks++;
            }
        } else if (!turning) {
            straining = false;
            strainTicks = 0;
            turn = Math.max(0F, turn - 0.15F);
        }
    }

    @Override
    public boolean mouseClicked(ADGuiInput.Mouse event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            if (!turning && !finished && brokenTicks == 0 && turn <= 0.05F) {
                pinAngle = angleFrom(event.x(), event.y());
                turning = true;
                openSent = false;
                maxTurn = -1F;
                strainTicks = 0;
                LockpickClient.send(LockpickActionPayload.Action.PROBE, pinAngle);
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(ADGuiInput.Mouse event) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            if (turning && !openSent) {
                release();
            }
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public void removed() {
        if (!finished && !closed) {
            closed = true;
            LockpickClient.send(LockpickActionPayload.Action.CANCEL, 0F);
        }
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void drawBackground(ADGuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.drawBackground(graphics, mouseX, mouseY, partialTick);
        if (!turning && !finished && brokenTicks == 0) {
            pinAngle = angleFrom(mouseX, mouseY);
        }
        graphics.fill(0, 0, width, height, 0x22000000);
        var cx = centerX();
        var cy = centerY();
        var r = radius();
        var progress = Mth.lerp(partialTick, prevTurn, turn);
        var shake = straining ? Mth.sin((ticks + partialTick) * 2.6F) * 2.2F : 0F;
        var rotation = progress * 90F + shake;

        drawLock(graphics, cx, cy, r, rotation);
        drawScrewdriver(graphics, cx, cy, r, rotation);
        if (brokenTicks == 0) {
            drawPin(graphics, cx, cy, r, rotation);
        }
        drawText(graphics, cx, cy, r);
    }

    private void drawLock(ADGuiGraphics graphics, int cx, int cy, int r, float rotation) {
        PipBoyDraw.disc(graphics, cx + 2, cy + 4, r + 2, 0x99000000);
        metalDisc(graphics, cx, cy, r, 0x62645F, 0x161918, 0x898B83, 17);
        var inner = Math.round(r * 0.76F);
        PipBoyDraw.disc(graphics, cx, cy, inner + 2, 0xFF111311);
        PipBoyDraw.disc(graphics, cx, cy, inner, 0xFF050605);
        graphics.push();
        graphics.translate(cx, cy);
        graphics.rotate(rotation * Mth.DEG_TO_RAD);
        var plug = inner - Math.max(2, r / 23);
        metalDisc(graphics, 0, 0, plug, 0x77776D, 0x292C29, 0x92938A, 83);
        var recess = Math.max(4, Math.round(r * 0.29F));
        metalDisc(graphics, 0, -r / 25, recess, 0x20221F, 0x101210, 0x55574E, 31);
        var slot = Math.max(2, r / 11);
        graphics.fill(-slot - 1, -r / 3, slot + 2, r / 2, 0xFF55564D);
        graphics.fill(-slot, -r / 3, slot, r / 2, 0xFF080908);
        graphics.fill(-slot, -r / 3, -slot + 1, r / 2, 0xFF1B1D19);
        graphics.pop();
    }

    private static void metalDisc(
        ADGuiGraphics graphics,
        int cx,
        int cy,
        int radius,
        int light,
        int dark,
        int edge,
        int seed
    ) {
        for (var y = -radius; y <= radius; y++) {
            var half = (int) Math.sqrt(radius * radius - y * y);
            var shade = (y + radius) / (2F * radius);
            var color = PipBoyDraw.blend(light, dark, shade);
            graphics.fill(cx - half, cy + y, cx + half + 1, cy + y + 1, 0xFF000000 | color);
        }
        for (var i = 0; i < 240; i++) {
            var x = Math.floorMod(i * 173 + seed * 31, radius * 2 + 1) - radius;
            var y = Math.floorMod(i * i * 37 + seed * 13, radius * 2 + 1) - radius;
            if (x * x + y * y >= (radius - 3) * (radius - 3)) {
                continue;
            }
            var length = 1 + i % Math.max(2, radius / 13);
            if ((x + length) * (x + length) + y * y < (radius - 2) * (radius - 2)) {
                graphics.fill(
                    cx + x,
                    cy + y,
                    cx + x + length,
                    cy + y + 1,
                    i % 3 == 0 ? 0x557F8378 : 0x44080A08
                );
            }
        }
        PipBoyDraw.ring(graphics, cx, cy, radius, 1, 0xFF000000 | edge);
        PipBoyDraw.ring(graphics, cx, cy, radius - 1, 1, 0xFF292C28);
    }

    private void drawScrewdriver(ADGuiGraphics graphics, int cx, int cy, int r, float rotation) {
        graphics.push();
        graphics.translate(cx, cy);
        graphics.rotate((112F + rotation - 90F) * Mth.DEG_TO_RAD);
        graphics.scale(r / 64F, r / 64F);
        graphics.fill(0, -5, 23, 6, 0xFF252824);
        graphics.fill(1, -4, 22, 1, 0xFF777B74);
        graphics.fill(22, -3, 104, 4, 0xFF424741);
        graphics.fill(22, -3, 104, -1, 0xFFB6BAB0);
        graphics.fill(22, 1, 104, 3, 0xFF242823);
        for (var x = 100; x < 200; x++) {
            var t = (x - 100) / 100F;
            var half = Math.round(8 + 8 * Mth.sin(t * (float) Math.PI) + 4 * t);
            graphics.fill(x, -half, x + 1, half + 1, 0xFF37120E);
            graphics.fill(x, -half + 1, x + 1, half - 3, 0xFF8C271B);
            graphics.fill(x, -half + 2, x + 1, -half / 3, 0xFFC74A32);
            if (x > 116 && x < 193) {
                graphics.fill(x, 2, x + 1, 5, 0xFF521810);
                graphics.fill(x, 5, x + 1, 6, 0xFFAA3927);
            }
        }
        graphics.pop();
    }

    private void drawPin(ADGuiGraphics graphics, int cx, int cy, int r, float rotation) {
        var jitter = straining ? Mth.sin(ticks * 2.7F) * 2.4F : 0F;
        graphics.push();
        graphics.translate(cx, cy);
        graphics.rotate((pinAngle + rotation + jitter) * Mth.DEG_TO_RAD);
        graphics.scale(r / 64F, r / 64F);
        var brass = 0xFF000000 | PipBoyDraw.blend(0xA97C37, 0x78503A, 1F - pinHealth);
        graphics.fill(-3, -120, 3, -5, 0xFF372818);
        graphics.fill(-2, -119, 2, -5, brass);
        graphics.fill(-2, -119, -1, -7, 0xFFD9B66A);
        graphics.fill(1, -114, 2, -10, 0xFF61451F);
        graphics.fill(-2, -120, 2, -116, 0xFFE1C38A);
        graphics.fill(-2, -8, 3, -4, brass);
        graphics.pop();
    }

    private void drawText(ADGuiGraphics graphics, int cx, int cy, int r) {
        var y = Math.max(cy + r + 10, height - 67);
        centered(graphics, Component.literal(title.getString().toUpperCase(java.util.Locale.ROOT)), y, GREEN);
        var pinsText = Component.literal(pins == BobbyPins.INFINITE ? "\u221E" : Integer.toString(pins));
        centered(graphics, Component.translatable("screen.atomicdawn.lockpick.pins", pinsText), y + 12, GREEN);
        if (finished || brokenTicks > 0 || straining) {
            var key = finished ? "unlocked" : brokenTicks > 0 ? "broken" : "strain";
            centered(
                graphics,
                Component.translatable("screen.atomicdawn.lockpick." + key),
                y - 12,
                finished ? GREEN : WARNING
            );
        }
        if (pinHealth < 0.999F && !finished && brokenTicks == 0) {
            var barWidth = 48;
            var left = cx - barWidth / 2;
            graphics.fill(left, y + 23, left + barWidth, y + 25, 0xAA182A14);
            graphics.fill(
                left,
                y + 23,
                left + Math.round(barWidth * pinHealth),
                y + 25,
                pinHealth < 0.35F ? WARNING : DIM_GREEN
            );
        }
        if (height >= 170) {
            hint(graphics, "pin", height - 34);
            hint(graphics, "turn", height - 24);
        }
        centered(graphics, Component.translatable("screen.atomicdawn.lockpick.hint.exit"), height - 12, GREEN);
    }

    private void hint(ADGuiGraphics graphics, String key, int y) {
        centered(graphics, Component.translatable("screen.atomicdawn.lockpick.hint." + key), y, DIM_GREEN);
    }

    private void centered(ADGuiGraphics graphics, Component text, int y, int color) {
        graphics.text(font, text, width / 2 - font.width(text) / 2, y, color, true);
    }
}
