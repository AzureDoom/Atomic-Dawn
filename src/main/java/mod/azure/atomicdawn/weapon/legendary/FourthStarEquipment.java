package mod.azure.atomicdawn.weapon.legendary;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.ammunition.AmmoInventory;
import mod.azure.atomicdawn.armor.upgrade.ArmorBonuses;
import mod.azure.atomicdawn.armor.upgrade.ArmorEffectType;
import mod.azure.atomicdawn.helper.ADEntityUtil;
import mod.azure.atomicdawn.party.PartyService;
import mod.azure.atomicdawn.powerarmor.PowerArmorEntity;
import mod.azure.atomicdawn.powerarmor.upgrade.PowerArmorBonuses;
import mod.azure.atomicdawn.powerarmor.upgrade.PowerArmorEffectType;
import mod.azure.atomicdawn.radiation.RadiationService;
import mod.azure.atomicdawn.registry.ADAttachments;
import mod.azure.atomicdawn.registry.ADDamageTypes;
import mod.azure.atomicdawn.registry.ADMobEffects;
import mod.azure.atomicdawn.weapon.action.VatsActions;
import mod.azure.atomicdawn.weapon.action.WeaponActions;
import mod.azure.atomicdawn.weapon.instance.Weapons;

@EventBusSubscriber(modid = AtomicDawn.MOD_ID)
public final class FourthStarEquipment {

    private static final Map<UUID, State> STATES = new HashMap<>();

    private static boolean secondary;

    private static final class State {

        long ragingUntil;

        long tankyUntil;

        long tankyReady;

        long stillSince;

        long miasmaUntil;

        long miasmaReady;

        double x;

        double y;

        double z;

        final Map<UUID, Long> collisions = new HashMap<>();
    }

    private FourthStarEquipment() {}

    private static State state(Player player) {
        return STATES.computeIfAbsent(player.getUUID(), ignored -> new State());
    }

    public static float powered(Player player, PowerArmorEffectType type) {
        return player.getVehicle() instanceof PowerArmorEntity armor && armor.isFunctioning()
            ? PowerArmorBonuses.of(armor).get(type)
            : 0F;
    }

    public static float shared(Player player, ArmorEffectType normal, PowerArmorEffectType power) {
        return ArmorBonuses.of(player).get(normal) + powered(player, power);
    }

    private static float aura(Player player, PowerArmorEffectType type, boolean requiresPower) {
        var strongest = 0F;
        if (player.getVehicle() instanceof PowerArmorEntity armor && (!requiresPower || armor.isFunctioning())) {
            strongest = PowerArmorBonuses.of(armor).get(type);
        }
        for (
            var other : player.level()
                .getEntitiesOfClass(
                    Player.class,
                    player.getBoundingBox().inflate(15),
                    candidate -> candidate != player && candidate.isAlive() && candidate.distanceToSqr(player) <= 225
                        && (PartyService.sameParty(player, candidate) || player.isAlliedTo(candidate))
                )
        ) {
            if (other.getVehicle() instanceof PowerArmorEntity armor && (!requiresPower || armor.isFunctioning())) {
                strongest = Math.max(strongest, PowerArmorBonuses.of(armor).get(type));
            }
        }
        return strongest;
    }

    public static float stalwarts(PowerArmorEntity armor) {
        if (armor.getControllingPassenger() instanceof Player player) {
            return aura(player, PowerArmorEffectType.FOURTH_DURABILITY, false);
        }
        return PowerArmorBonuses.of(armor).get(PowerArmorEffectType.FOURTH_DURABILITY);
    }

    public static float outgoing(Player player, boolean melee) {
        var bonus = melee
            ? shared(player, ArmorEffectType.FOURTH_MELEE_DAMAGE, PowerArmorEffectType.FOURTH_MELEE_DAMAGE)
            : shared(player, ArmorEffectType.FOURTH_RANGED_DAMAGE, PowerArmorEffectType.FOURTH_RANGED_DAMAGE);
        var state = STATES.get(player.getUUID());
        if (state != null && player.level().getGameTime() < state.ragingUntil) {
            bonus += shared(player, ArmorEffectType.FOURTH_RAGING, PowerArmorEffectType.FOURTH_RAGING);
        }
        return 1F + bonus;
    }

    @SubscribeEvent
    public static void incoming(LivingIncomingDamageEvent event) {
        if (secondary || event.getEntity().level().isClientSide()) {
            return;
        }
        var source = event.getSource();
        if (
            source.getEntity() instanceof ServerPlayer attacker && source.is(DamageTypes.PLAYER_ATTACK)
                && !mod.azure.atomicdawn.perks.PerkCombat.inWeaponHit()
        ) {
            event.setAmount(event.getAmount() * outgoing(attacker, true));
        }
        if (!(event.getEntity() instanceof ServerPlayer victim) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        var reduction = 0F;
        var state = STATES.get(victim.getUUID());
        if (state != null && victim.level().getGameTime() < state.tankyUntil) {
            reduction += shared(victim, ArmorEffectType.FOURTH_TANKYS, PowerArmorEffectType.FOURTH_TANKYS);
        }
        var aegis = aura(victim, PowerArmorEffectType.FOURTH_AEGIS, true);
        if (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypes.MAGIC) || source.is(DamageTypes.FREEZE)) {
            reduction += aegis * 0.4F;
        } else if (source.getEntity() != null || source.is(DamageTypeTags.IS_EXPLOSION)) {
            reduction += aegis;
        }
        if (reduction > 0F) {
            event.setAmount(event.getAmount() * (1F - Math.min(0.5F, reduction)));
        }
    }

    @SubscribeEvent
    public static void damaged(LivingDamageEvent.Post event) {
        if (secondary || event.getInflictedDamage() <= 0F) {
            return;
        }
        var source = event.getSource();
        if (source.is(DamageTypes.THORNS) || source.is(ADDamageTypes.LEGENDARY_EXPLOSION)) {
            return;
        }
        if (
            source.getEntity() instanceof ServerPlayer attacker && source.is(DamageTypes.PLAYER_ATTACK)
                && !mod.azure.atomicdawn.perks.PerkCombat.inWeaponHit()
        ) {
            battleLoad(attacker);
        }
        if (!(event.getEntity() instanceof ServerPlayer victim) || !victim.isAlive()) {
            return;
        }
        var now = victim.level().getGameTime();
        var state = state(victim);
        if (shared(victim, ArmorEffectType.FOURTH_RAGING, PowerArmorEffectType.FOURTH_RAGING) > 0F) {
            state.ragingUntil = now + 200;
        }
        if (
            shared(victim, ArmorEffectType.FOURTH_MIASMA, PowerArmorEffectType.FOURTH_MIASMA) > 0F
                && now >= state.miasmaReady
        ) {
            state.miasmaUntil = now + 200;
            state.miasmaReady = now + 400;
        }
        var fraction = powered(victim, PowerArmorEffectType.FOURTH_REFLECTIVE);
        if (
            fraction > 0F && source.getEntity() instanceof LivingEntity attacker && attacker != victim
                && attacker != victim.getVehicle() && !LegendaryHooks.friendly(victim, attacker)
                && victim.level() instanceof ServerLevel level
        ) {
            secondary = true;
            try {
                ADEntityUtil.hurt(
                    attacker,
                    level,
                    level.damageSources().thorns(victim),
                    event.getInflictedDamage() * fraction
                );
            } finally {
                secondary = false;
            }
        }
    }

    private static void battleLoad(ServerPlayer player) {
        var chance = shared(player, ArmorEffectType.FOURTH_BATTLE_LOADERS, PowerArmorEffectType.FOURTH_BATTLE_LOADERS);
        if (chance <= 0F || player.getRandom().nextFloat() >= chance || WeaponActions.shooter(player).isReloading()) {
            return;
        }
        var stack = player.getMainHandItem();
        var definition = Weapons.definition(player.level(), stack);
        if (definition == null || !definition.usesAmmo() || Weapons.condition(stack, definition).isBroken()) {
            return;
        }
        var state = Weapons.ensureState(stack, definition);
        var rounds = AmmoInventory.take(
            player,
            definition.ammo().item(),
            definition.ammo().magazineSize() - state.loadedAmmo()
        );
        if (rounds > 0) {
            Weapons.setState(stack, state.withLoadedAmmo(state.loadedAmmo() + rounds));
        }
    }

    public static void recoverAp(ServerPlayer player, float amount) {
        var ap = VatsActions.actionPoints(player);
        player.setData(
            ADAttachments.ACTION_POINTS.get(),
            ap.withPoints(ap.points() + amount, VatsActions.maxActionPoints(player))
        );
    }

    private static boolean hostile(ServerPlayer player, LivingEntity entity) {
        return entity instanceof Enemy && entity.isAlive() && entity != player.getVehicle()
            && !LegendaryHooks.friendly(player, entity);
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()) {
            return;
        }
        var level = player.level();
        var now = level.getGameTime();
        var state = state(player);
        var tanky = shared(player, ArmorEffectType.FOURTH_TANKYS, PowerArmorEffectType.FOURTH_TANKYS);
        var moved = Math.abs(player.getX() - state.x) + Math.abs(player.getY() - state.y) + Math.abs(
            player.getZ() - state.z
        ) > 0.01;
        state.x = player.getX();
        state.y = player.getY();
        state.z = player.getZ();
        if (moved || tanky <= 0F || state.stillSince == 0) {
            state.stillSince = now;
        }
        if (tanky <= 0F) {
            state.tankyUntil = 0;
        } else if (now - state.stillSince >= 40 && now >= state.tankyReady && now >= state.tankyUntil) {
            state.tankyUntil = now + 200;
            state.tankyReady = now + 400;
        }
        if (shared(player, ArmorEffectType.FOURTH_RAGING, PowerArmorEffectType.FOURTH_RAGING) <= 0F) {
            state.ragingUntil = 0;
        }
        var choo = powered(player, PowerArmorEffectType.FOURTH_CHOO_CHOO);
        if (choo > 0F && player.getVehicle() instanceof PowerArmorEntity armor && armor.isSprinting() && moved) {
            for (
                var target : level.getEntitiesOfClass(
                    LivingEntity.class,
                    armor.getBoundingBox().inflate(0.15),
                    e -> hostile(player, e)
                )
            ) {
                if (now < state.collisions.getOrDefault(target.getUUID(), 0L)) {
                    continue;
                }
                state.collisions.put(target.getUUID(), now + 60);
                if (player.getRandom().nextFloat() >= choo) {
                    continue;
                }
                secondary = true;
                try {
                    ADEntityUtil.hurt(target, level, ADDamageTypes.source(level, ADDamageTypes.MELEE, player), 8F);
                    target.addEffect(new MobEffectInstance(ADMobEffects.BLEEDING, 100, 0), player);
                    target.push(target.getX() - armor.getX(), 0.35, target.getZ() - armor.getZ());
                    armor.drain(1F);
                    armor.playSound(SoundEvents.IRON_GOLEM_HURT, 1F, 0.65F);
                } finally {
                    secondary = false;
                }
            }
        }
        if (now % 20 != 0) {
            return;
        }
        state.collisions.values().removeIf(expiration -> expiration <= now);
        var sawbones = shared(player, ArmorEffectType.SAWBONES, PowerArmorEffectType.SAWBONES);
        var rejuvenator = aura(player, PowerArmorEffectType.FOURTH_REJUVENATOR, true);
        if (sawbones + rejuvenator > 0F && player.getHealth() < player.getMaxHealth()) {
            player.heal(sawbones + rejuvenator * 0.2F);
        }
        if (rejuvenator > 0F) {
            recoverAp(player, rejuvenator);
            if (
                player.getVehicle() instanceof PowerArmorEntity armor && armor.isFunctioning()
                    && powered(player, PowerArmorEffectType.FOURTH_REJUVENATOR) > 0F
            ) {
                armor.drain(0.1F);
            }
        }
        var radioactive = powered(player, PowerArmorEffectType.FOURTH_RADIOACTIVE);
        if (radioactive > 0F && VatsActions.actionPoints(player).points() < VatsActions.maxActionPoints(player)) {
            recoverAp(player, radioactive);
            RadiationService.expose(player, radioactive * 0.5F);
        }
        var miasma = shared(player, ArmorEffectType.FOURTH_MIASMA, PowerArmorEffectType.FOURTH_MIASMA);
        if (miasma > 0F && now < state.miasmaUntil) {
            level.sendParticles(
                ParticleTypes.WITCH,
                player.getX(),
                player.getY() + 0.5,
                player.getZ(),
                12,
                1.4,
                0.5,
                1.4,
                0
            );
            secondary = true;
            try {
                for (
                    var target : level.getEntitiesOfClass(
                        LivingEntity.class,
                        player.getBoundingBox().inflate(3),
                        e -> hostile(player, e) && e.distanceToSqr(player) <= 9
                    )
                ) {
                    if (target.canBeAffected(new MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 20))) {
                        ADEntityUtil.hurt(target, level, level.damageSources().magic(), miasma);
                    }
                }
            } finally {
                secondary = false;
            }
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        STATES.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void clone(PlayerEvent.Clone event) {
        STATES.remove(event.getOriginal().getUUID());
    }
}
