package mod.azure.atomicdawn.client.sound;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.HashMap;
import java.util.Map;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.powerarmor.PowerArmorEntity;

@EventBusSubscriber(
    modid = AtomicDawn.MOD_ID,
    value = Dist.CLIENT
)
public final class PowerArmorSoundHandler {

    private static final Map<PowerArmorEntity, PowerArmorJetpackSound> ACTIVE_SOUNDS = new HashMap<>();

    private PowerArmorSoundHandler() {}

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        var soundManager = minecraft.getSoundManager();

        if (minecraft.level == null) {
            ACTIVE_SOUNDS.values().forEach(soundManager::stop);
            ACTIVE_SOUNDS.clear();
            return;
        }

        ACTIVE_SOUNDS.entrySet().removeIf(entry -> {
            var armor = entry.getKey();
            var sound = entry.getValue();

            if (
                armor.isRemoved()
                    || !armor.isAlive()
                    || armor.level() != minecraft.level
                    || !armor.isJetpackActive()
                    || armor.onGround()
                    || armor.getControllingPassenger() == null
                    || sound.isStopped()
                    || !soundManager.isActive(sound)
            ) {

                soundManager.stop(sound);
                return true;
            }

            return false;
        });

        for (var entity : minecraft.level.entitiesForRendering()) {
            if (!(entity instanceof PowerArmorEntity armor)) {
                continue;
            }

            if (
                armor.isPreview()
                    || !armor.isAlive()
                    || armor.onGround()
                    || !armor.isJetpackActive()
                    || armor.getControllingPassenger() == null
                    || ACTIVE_SOUNDS.containsKey(armor)
            ) {

                continue;
            }

            var sound = new PowerArmorJetpackSound(armor);
            ACTIVE_SOUNDS.put(armor, sound);
            soundManager.play(sound);
        }
    }
}
