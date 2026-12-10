package mod.azure.atomicdawn.weapon.legendary;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.helper.ADEntityUtil;
import mod.azure.atomicdawn.limb.LimbService;
import mod.azure.atomicdawn.party.PartyService;
import mod.azure.atomicdawn.registry.ADAttachments;
import mod.azure.atomicdawn.registry.ADDamageTypes;
import mod.azure.atomicdawn.vats.BodyPart;
import mod.azure.atomicdawn.weapon.action.VatsActions;
import mod.azure.atomicdawn.weapon.definition.WeaponDefinition;
import mod.azure.atomicdawn.weapon.instance.Weapons;
import mod.azure.atomicdawn.weapon.legendary.behavior.FourthStarBehavior;

@EventBusSubscriber(modid = AtomicDawn.MOD_ID)
public final class FourthStarCombat {

    private static final Map<ServerPlayer, State> STATES = new WeakHashMap<>();

    private static final Map<LivingEntity, Long> STUNNED = new WeakHashMap<>();

    private static final TagKey<EntityType<?>> STUN_IMMUNE = TagKey.create(
        Registries.ENTITY_TYPE,
        AtomicDawn.id("fourth_star_stun_immune")
    );

    private static final class State {

        ItemStack weapon = ItemStack.EMPTY;

        UUID target;

        int streak;

        long lastHit = Long.MIN_VALUE / 2;

        int charges;

        int kills;

        long lastKill = Long.MIN_VALUE / 2;

        long retaliateUntil;

        long conductorReady;

        long electricianReady;
    }

    private FourthStarCombat() {}

    private static State state(ServerPlayer player) {
        var state = STATES.computeIfAbsent(player, ignored -> new State());
        var held = player.getMainHandItem();
        if (state.weapon != held) {
            state.weapon = held;
            state.target = null;
            state.streak = 0;
            state.charges = 0;
            state.kills = 0;
            state.retaliateUntil = 0;
            if (player.getData(ADAttachments.FOURTH_STAR_SPEED.get()) != 0F) {
                player.setData(ADAttachments.FOURTH_STAR_SPEED.get(), 0F);
            }
        }
        return state;
    }

    public static boolean has(Level level, ItemStack weapon, String effect) {
        return LegendaryHooks.behaviors(level, weapon)
            .stream()
            .anyMatch(behavior -> behavior instanceof FourthStarBehavior(String effect1) && effect1.equals(effect));
    }

    public static float speed(Player player, ItemStack weapon) {
        return has(player.level(), weapon, "thrill_seekers")
            ? player.getData(ADAttachments.FOURTH_STAR_SPEED.get())
            : 0F;
    }

    public static float heavyBonus(ServerPlayer player, ItemStack weapon, float chargeMultiplier) {
        if (chargeMultiplier <= 1F || !has(player.level(), weapon, "charged")) {
            return 1F;
        }
        var state = state(player);
        var multiplier = 1F + state.charges * 0.15F;
        state.charges = 0;
        return multiplier;
    }

    public static float pounderBonus(LegendaryContext context) {
        var state = state(context.attacker());
        var count = context.target().getUUID().equals(state.target) && context.level().getGameTime()
            - state.lastHit <= 100
                ? state.streak
                : 0;
        return 1F + Math.min(10, count + 1) * 0.1F;
    }

    public static float retaliatorBonus(LegendaryContext context) {
        return context.level().getGameTime() < state(context.attacker()).retaliateUntil ? 1.5F : 1F;
    }

    public static void onHit(LegendaryContext context, String effect) {
        if (context.weapon() != context.attacker().getMainHandItem()) {
            return;
        }
        var state = state(context.attacker());
        var now = context.level().getGameTime();
        switch (effect) {
            case "charged" -> {
                if (context.shooter().chargeMultiplier() <= 1F) {
                    state.charges = Math.min(3, state.charges + 1);
                }
            }
            case "pounders" -> {
                var target = context.target().getUUID();
                state.streak = target.equals(state.target) && now - state.lastHit <= 100
                    ? Math.min(10, state.streak + 1)
                    : 1;
                state.target = target;
                state.lastHit = now;
            }
            case "retaliators" -> state.retaliateUntil = 0;
            default -> {}
        }
    }

    public static void onKill(LegendaryContext context) {
        var player = context.attacker();
        var held = player.getMainHandItem();
        if (held != context.weapon()) {
            return;
        }
        var state = state(player);
        var now = context.level().getGameTime();
        state.kills = now - state.lastKill <= 200 ? Math.min(10, state.kills + 1) : 1;
        state.lastKill = now;
        player.setData(ADAttachments.FOURTH_STAR_SPEED.get(), 0.02F * state.kills);
    }

    public static boolean conductor(ServerPlayer player, ItemStack weapon) {
        if (!has(player.level(), weapon, "conductors")) {
            return false;
        }
        var state = state(player);
        var now = player.level().getGameTime();
        if (now < state.conductorReady) {
            return false;
        }
        state.conductorReady = now + 100;
        player.heal(2F);
        for (var mate : PartyService.onlineMates(player)) {
            if (
                mate != player && mate.isAlive() && mate.level() == player.level() && mate.distanceToSqr(player) <= 225
            ) {
                mate.heal(2F);
                FourthStarEquipment.recoverAp(mate, VatsActions.maxActionPoints(mate) * 0.05F);
            }
        }
        return true;
    }

    public static boolean comboBreaker(ServerPlayer player, ItemStack weapon, WeaponDefinition definition) {
        return definition.isMelee() && has(player.level(), weapon, "combo_breakers")
            && player.getRandom().nextFloat() < (Weapons.state(weapon, definition).fireMode().repeatsWhileHeld()
                ? 0.1F
                : 0.5F);
    }

    public static void onReload(ServerPlayer player, ItemStack weapon) {
        if (!has(player.level(), weapon, "electricians")) {
            return;
        }
        var state = state(player);
        var level = player.level();
        var now = level.getGameTime();
        if (now < state.electricianReady) {
            return;
        }
        state.electricianReady = now + 200;
        for (
            var target : level.getEntitiesOfClass(
                LivingEntity.class,
                player.getBoundingBox().inflate(4),
                e -> e instanceof Enemy && e.isAlive() && !LegendaryHooks.friendly(player, e) && e.distanceToSqr(
                    player
                ) <= 16
                    && !ADEntityUtil.isIn(e, STUN_IMMUNE)
            )
        ) {
            STUNNED.put(target, now + 60);
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 6), player);
        }
        level.sendParticles(
            ParticleTypes.ELECTRIC_SPARK,
            player.getX(),
            player.getY() + 0.5,
            player.getZ(),
            20,
            2,
            0.5,
            2,
            0.1
        );
    }

    private static boolean stunned(LivingEntity entity) {
        return entity.level().getGameTime() < STUNNED.getOrDefault(entity, Long.MIN_VALUE);
    }

    @SubscribeEvent
    public static void tickEntity(EntityTickEvent.Post event) {
        if (
            !(event.getEntity() instanceof LivingEntity living) || living.level().isClientSide() || !STUNNED
                .containsKey(living)
        ) {
            return;
        }
        if (!stunned(living) || !living.isAlive()) {
            STUNNED.remove(living);
            return;
        }
        if (living instanceof Mob mob) {
            mob.getNavigation().stop();
        }
        var velocity = living.getDeltaMovement();
        living.setDeltaMovement(0, velocity.y, 0);
    }

    @SubscribeEvent
    public static void preventStunnedAttacks(LivingIncomingDamageEvent event) {
        if (
            event.getSource().getEntity() instanceof LivingEntity attacker && !attacker.level().isClientSide()
                && stunned(attacker)
        ) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void retaliate(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getInflictedDamage() <= 0F) {
            return;
        }
        var source = event.getSource();
        if (
            source.getEntity() instanceof LivingEntity attacker && source.getDirectEntity() == attacker
                && attacker != player
                && !source.is(DamageTypeTags.IS_PROJECTILE) && !source.is(DamageTypes.THORNS)
                && !source.is(ADDamageTypes.LEGENDARY_EXPLOSION) && !LegendaryHooks.friendly(player, attacker)
                && has(player.level(), player.getMainHandItem(), "retaliators")
        ) {
            state(player).retaliateUntil = player.level().getGameTime() + 100;
        }
    }

    @SubscribeEvent
    public static void tickPlayer(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!STATES.containsKey(player)) {
            return;
        }
        var state = state(player);
        if (
            !player.isAlive() || player.level().getGameTime() - state.lastKill > 200
                || !has(player.level(), player.getMainHandItem(), "thrill_seekers")
        ) {
            state.kills = 0;
            if (player.getData(ADAttachments.FOURTH_STAR_SPEED.get()) != 0F) {
                player.setData(ADAttachments.FOURTH_STAR_SPEED.get(), 0F);
            }
        }
    }

    public static int crippleMask(Entity entity) {
        if (!(entity instanceof LivingEntity living)) {
            return 0;
        }
        var mask = 0;
        for (var part : BodyPart.values()) {
            if (LimbService.crippled(living, part)) {
                mask |= 1 << part.ordinal();
            }
        }
        return mask;
    }

    public static void fracture(LegendaryContext context, int before) {
        if ((crippleMask(context.target()) & ~before) == 0) {
            return;
        }
        var level = context.level();
        var pos = context.hitPosition();
        for (
            var entity : level.getEntitiesOfClass(
                LivingEntity.class,
                new AABB(pos, pos).inflate(3),
                e -> e != context.attacker() && e != context.attacker().getVehicle() && e.isAlive()
                    && !LegendaryHooks.friendly(context.attacker(), e) && e.position().distanceToSqr(pos) <= 9 + e
                        .getBbWidth()
            )
        ) {
            entity.setInvulnerableTime(0);
            ADEntityUtil.hurt(
                entity,
                level,
                ADDamageTypes.source(level, ADDamageTypes.LEGENDARY_EXPLOSION, context.attacker()),
                6F
            );
        }
        level.sendParticles(ParticleTypes.EXPLOSION, pos.x, pos.y, pos.z, 1, 0, 0, 0, 0);
        level.playSound(
            null,
            pos.x,
            pos.y,
            pos.z,
            SoundEvents.GENERIC_EXPLODE.value(),
            SoundSource.PLAYERS,
            0.35F,
            1.6F
        );
    }
}
