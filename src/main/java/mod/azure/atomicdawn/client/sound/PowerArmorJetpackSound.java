package mod.azure.atomicdawn.client.sound;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

import mod.azure.atomicdawn.powerarmor.PowerArmorEntity;
import mod.azure.atomicdawn.registry.ADSounds;

public final class PowerArmorJetpackSound extends AbstractTickableSoundInstance {

    private final PowerArmorEntity armor;

    public PowerArmorJetpackSound(PowerArmorEntity armor) {
        super(
            ADSounds.POWER_ARMOR_JETPACK.get(),
            SoundSource.PLAYERS,
            SoundInstance.createUnseededRandom()
        );

        this.armor = armor;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.45F;
        this.pitch = 1.0F;
        this.relative = false;
        this.attenuation = SoundInstance.Attenuation.LINEAR;

        updatePosition();
    }

    @Override
    public void tick() {
        if (
            !armor.isAlive()
                || armor.isRemoved()
                || !armor.isJetpackActive()
                || armor.onGround()
                || armor.getControllingPassenger() == null
        ) {

            stop();
            return;
        }

        updatePosition();
    }

    private void updatePosition() {
        this.x = armor.getX();
        this.y = armor.getY() + 1.0;
        this.z = armor.getZ();
    }
}
