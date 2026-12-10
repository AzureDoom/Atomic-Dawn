package mod.azure.atomicdawn.entity.supermutant;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.registry.ADEntities;
import mod.azure.atomicdawn.registry.ADItems;

@SuppressWarnings("unused")
@EventBusSubscriber(modid = AtomicDawn.MOD_ID)
public final class SuperMutantEvents {

    private static final double COMBAT_NOISE_RANGE = 16.0;

    private SuperMutantEvents() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onSuiciderDrops(LivingDropsEvent event) {
        if (
            !(event.getEntity() instanceof SuperMutantEntity mutant) || !mutant.isSuicider()
                || !(mutant.level() instanceof ServerLevel level)
        ) {
            return;
        }
        if (mutant.detonated()) {
            event.getDrops().clear();
        }
        var stack = new ItemStack(
            mutant.detonated() ? ADItems.JUNK.get("nuclear_material").get() : ADItems.MINI_NUKE.get()
        );
        event.getDrops().add(new ItemEntity(level, mutant.getX(), mutant.getY(), mutant.getZ(), stack));
    }

    @SubscribeEvent
    public static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(ADEntities.SUPER_MUTANT.get(), SuperMutantEntity.createAttributes().build());
    }

    @SubscribeEvent
    public static void onSpawnPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(
            ADEntities.SUPER_MUTANT.get(),
            SpawnPlacementTypes.ON_GROUND,
            Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            SuperMutantSpawning::checkSpawnRules,
            RegisterSpawnPlacementsEvent.Operation.REPLACE
        );
    }

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level) {
            SuperMutantDisturbances.emit(
                level,
                event.getExplosion().center(),
                AtomicDawn.CONFIG.server.entities.mutants.superMutants.behavior.HEARING_RANGE * 1.5,
                null
            );
        }
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        var victim = event.getEntity();
        var attacker = event.getSource().getEntity();
        if (victim instanceof Player || attacker instanceof Player || !(attacker instanceof LivingEntity)) {
            return;
        }
        var config = AtomicDawn.CONFIG.server.entities.mutants.superMutants.combat;
        if (victim instanceof SuperMutantEntity && !(attacker instanceof SuperMutantEntity)) {
            event.setAmount(event.getAmount() * (float) config.MOB_DAMAGE_TAKEN_MULTIPLIER);
        } else if (attacker instanceof SuperMutantEntity && !(victim instanceof SuperMutantEntity)) {
            event.setAmount(event.getAmount() * (float) config.MOB_DAMAGE_DEALT_MULTIPLIER);
        }
    }

    @SubscribeEvent
    public static void onDamaged(LivingDamageEvent.Post event) {
        var victim = event.getEntity();
        if (victim instanceof SuperMutantEntity || !(victim.level() instanceof ServerLevel level)) {
            return;
        }
        SuperMutantDisturbances.emit(level, victim.position(), COMBAT_NOISE_RANGE, event.getSource().getEntity());
    }
}
