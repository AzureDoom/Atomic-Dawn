package mod.azure.atomicdawn.legendary;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.registry.ADDamageTypes;

@SuppressWarnings("unused")
@EventBusSubscriber(modid = AtomicDawn.MOD_ID)
public final class LegendaryEvents {

    private LegendaryEvents() {}

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof Mob mob) {
            LegendaryService.onJoin(mob, level, event.loadedFromDisk());
        }
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        var victim = event.getEntity();
        if (victim.level().isClientSide()) {
            return;
        }
        var source = event.getSource();
        if (source.is(ADDamageTypes.RADIATION) && LegendaryAbility.EPIC_RADIOACTIVE.has(victim)) {
            event.setCanceled(true);
            return;
        }
        if (source.getEntity() instanceof LivingEntity attacker && attacker != victim) {
            var rank = LegendaryService.rank(attacker);
            if (rank.legendary()) {
                event.setAmount(event.getAmount() * (float) rank.damageMultiplier());
            }
        }
    }

    @SubscribeEvent
    public static void onDamaged(LivingDamageEvent.Post event) {
        var victim = event.getEntity();
        if (victim.level().isClientSide() || event.getInflictedDamage() <= 0F || !victim.isAlive()) {
            return;
        }
        var source = event.getSource();
        if (
            source.getEntity() instanceof LivingEntity attacker && attacker != victim
                && LegendaryAbility.EPIC_POISON.has(attacker)
        ) {
            victim.addEffect(
                new MobEffectInstance(
                    MobEffects.POISON,
                    AtomicDawn.CONFIG.server.legendaryEnemies.abilities.POISON_TICKS,
                    0
                ),
                attacker
            );
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        var entity = event.getEntity();
        if (event.isCanceled() || !(entity.level() instanceof ServerLevel level)) {
            return;
        }
        LegendaryBossBars.untrack(entity);
        if (LegendaryAbility.EPIC_EXPLODE.has(entity)) {
            LegendaryExplosions.schedule(level, entity);
        }
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        var victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }
        var data = LegendaryService.data(victim);
        if (data.rank() <= 0 || data.rewardClaimed()) {
            return;
        }
        if (
            AtomicDawn.CONFIG.server.legendaryEnemies.loot.REQUIRE_PLAYER_KILL && !(event.getSource()
                .getEntity() instanceof Player)
        ) {
            return;
        }
        LegendaryService.claimReward(victim);
        var stack = LegendaryLoot.roll(level, data.rank(), victim.getRandom());
        if (!stack.isEmpty()) {
            event.getDrops().add(new ItemEntity(level, victim.getX(), victim.getY(), victim.getZ(), stack));
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        var server = event.getServer();
        LegendaryBossBars.tick(server);
        for (var level : server.getAllLevels()) {
            LegendaryExplosions.tick(level);
        }
    }

    @SubscribeEvent
    public static void onTagsUpdated(TagsUpdatedEvent event) {
        LegendaryProfiles.invalidate();
        LegendaryLoot.invalidate();
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        LegendaryLoot.validate(event.getServer().overworld());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        LegendaryBossBars.clear();
        LegendaryLoot.invalidate();
        LegendaryProfiles.invalidate();
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        LegendaryCommands.register(event.getDispatcher());
    }
}
