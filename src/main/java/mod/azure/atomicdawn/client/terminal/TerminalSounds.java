package mod.azure.atomicdawn.client.terminal;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.registry.ADSounds;

public final class TerminalSounds {

    private final RandomSource random = RandomSource.create();

    @Nullable
    private SoundInstance typing;

    private static float volume() {
        return (float) AtomicDawn.CONFIG.client.terminal.display.TERMINAL_SOUND_VOLUME;
    }

    public void key() {
        play(ADSounds.TERMINAL_CHAR_SINGLE.get(), 0.95F + random.nextFloat() * 0.1F, volume());
    }

    public void ui(SoundEvent sound, float pitch) {
        play(sound, pitch, Math.max(0.05F, volume()));
    }

    public void typing(boolean active) {
        var minecraft = Minecraft.getInstance();
        if (!active || volume() <= 0F) {
            stop();
            return;
        }
        if (typing == null || !minecraft.getSoundManager().isActive(typing)) {
            typing = SimpleSoundInstance.forUI(
                ADSounds.TERMINAL_CHAR_MULTIPLE,
                0.95F + random.nextFloat() * 0.1F,
                volume()
            );
            minecraft.getSoundManager().play(typing);
        }
    }

    public void stop() {
        if (typing != null) {
            Minecraft.getInstance().getSoundManager().stop(typing);
        }
        typing = null;
    }

    private static void play(SoundEvent sound, float pitch, float volume) {
        if (volume <= 0F) {
            return;
        }
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(Holder.direct(sound), pitch, volume));
    }
}
