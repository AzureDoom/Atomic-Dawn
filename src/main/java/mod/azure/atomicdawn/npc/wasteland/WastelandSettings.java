package mod.azure.atomicdawn.npc.wasteland;

import mod.azure.atomicdawn.AtomicDawn;

public record WastelandSettings(
    double maxHealth,
    double armor,
    double speed,
    double meleeDamage,
    double damageMultiplier,
    double aimSpread,
    int alertRadius,
    int wanderRadius,
    double gunChance,
    double meleeWeaponChance,
    double armorPieceChance,
    double equipmentDropChance,
    double traderChance,
    int tradeMin,
    int tradeMax,
    int tradeStock,
    int restockMinutes,
    boolean leaderPowerArmor,
    double powerArmorChance,
    double powerArmorHealthBonus,
    double powerArmorArmor,
    double powerArmorPieceDropChance
) {

    public record Patrols(
        boolean enabled,
        int intervalSeconds,
        double chance,
        int groupMin,
        int groupMax,
        int maxNearby
    ) {

        public static final Patrols NONE = new Patrols(false, 3600, 0.0, 1, 1, 0);
    }

    public static WastelandSettings of(WastelandArchetype archetype) {
        var humans = AtomicDawn.CONFIG.server.entities.humans;
        return switch (archetype) {
            case SETTLER -> {
                var config = humans.settlers;
                yield new WastelandSettings(
                    config.attributes.MAX_HEALTH,
                    config.attributes.ARMOR,
                    config.attributes.MOVEMENT_SPEED,
                    config.combat.MELEE_DAMAGE,
                    config.combat.DAMAGE_MULTIPLIER,
                    config.combat.AIM_SPREAD,
                    config.combat.ALERT_RADIUS,
                    config.behavior.WANDER_RADIUS,
                    config.gear.GUN_CHANCE,
                    config.gear.MELEE_WEAPON_CHANCE,
                    config.gear.ARMOR_PIECE_CHANCE,
                    config.gear.EQUIPMENT_DROP_CHANCE,
                    config.trading.TRADER_CHANCE,
                    config.trading.TRADE_COUNT_MIN,
                    config.trading.TRADE_COUNT_MAX,
                    config.trading.TRADE_STOCK,
                    config.trading.RESTOCK_MINUTES,
                    false,
                    0.0,
                    0.0,
                    0.0,
                    0.0
                );
            }
            case VAULT_DWELLER -> {
                var config = humans.vaultDwellers;
                yield new WastelandSettings(
                    config.attributes.MAX_HEALTH,
                    config.attributes.ARMOR,
                    config.attributes.MOVEMENT_SPEED,
                    config.combat.MELEE_DAMAGE,
                    config.combat.DAMAGE_MULTIPLIER,
                    config.combat.AIM_SPREAD,
                    config.combat.ALERT_RADIUS,
                    config.behavior.WANDER_RADIUS,
                    config.gear.GUN_CHANCE,
                    config.gear.MELEE_WEAPON_CHANCE,
                    config.gear.ARMOR_PIECE_CHANCE,
                    config.gear.EQUIPMENT_DROP_CHANCE,
                    config.trading.TRADER_CHANCE,
                    config.trading.TRADE_COUNT_MIN,
                    config.trading.TRADE_COUNT_MAX,
                    config.trading.TRADE_STOCK,
                    config.trading.RESTOCK_MINUTES,
                    false,
                    0.0,
                    0.0,
                    0.0,
                    0.0
                );
            }
            case BROTHERHOOD -> {
                var config = humans.brotherhood;
                yield new WastelandSettings(
                    config.attributes.MAX_HEALTH,
                    config.attributes.ARMOR,
                    config.attributes.MOVEMENT_SPEED,
                    config.combat.MELEE_DAMAGE,
                    config.combat.DAMAGE_MULTIPLIER,
                    config.combat.AIM_SPREAD,
                    config.combat.ALERT_RADIUS,
                    config.behavior.WANDER_RADIUS,
                    config.gear.GUN_CHANCE,
                    config.gear.MELEE_WEAPON_CHANCE,
                    config.gear.ARMOR_PIECE_CHANCE,
                    config.gear.EQUIPMENT_DROP_CHANCE,
                    0.0,
                    1,
                    1,
                    1,
                    1,
                    config.powerArmor.LEADER_POWER_ARMOR,
                    config.powerArmor.POWER_ARMOR_CHANCE,
                    config.powerArmor.POWER_ARMOR_HEALTH_BONUS,
                    config.powerArmor.POWER_ARMOR_ARMOR,
                    config.powerArmor.POWER_ARMOR_PIECE_DROP_CHANCE
                );
            }
            case RAIDER -> {
                var config = humans.raiders;
                yield new WastelandSettings(
                    config.attributes.MAX_HEALTH,
                    config.attributes.ARMOR,
                    config.attributes.MOVEMENT_SPEED,
                    config.combat.MELEE_DAMAGE,
                    config.combat.DAMAGE_MULTIPLIER,
                    config.combat.AIM_SPREAD,
                    config.combat.ALERT_RADIUS,
                    config.behavior.WANDER_RADIUS,
                    config.gear.GUN_CHANCE,
                    config.gear.MELEE_WEAPON_CHANCE,
                    config.gear.ARMOR_PIECE_CHANCE,
                    config.gear.EQUIPMENT_DROP_CHANCE,
                    0.0,
                    1,
                    1,
                    1,
                    1,
                    false,
                    config.powerArmor.POWER_ARMOR_CHANCE,
                    config.powerArmor.POWER_ARMOR_HEALTH_BONUS,
                    config.powerArmor.POWER_ARMOR_ARMOR,
                    config.powerArmor.POWER_ARMOR_PIECE_DROP_CHANCE
                );
            }
        };
    }

    public static Patrols patrols(WastelandArchetype archetype) {
        var humans = AtomicDawn.CONFIG.server.entities.humans;
        return switch (archetype) {
            case SETTLER -> patrols(
                humans.settlers.spawning.PATROLS_ENABLED,
                humans.settlers.spawning.SPAWN_INTERVAL_SECONDS,
                humans.settlers.spawning.SPAWN_CHANCE,
                humans.settlers.spawning.GROUP_MIN,
                humans.settlers.spawning.GROUP_MAX,
                humans.settlers.spawning.MAX_NEARBY
            );
            case BROTHERHOOD -> patrols(
                humans.brotherhood.spawning.PATROLS_ENABLED,
                humans.brotherhood.spawning.SPAWN_INTERVAL_SECONDS,
                humans.brotherhood.spawning.SPAWN_CHANCE,
                humans.brotherhood.spawning.GROUP_MIN,
                humans.brotherhood.spawning.GROUP_MAX,
                humans.brotherhood.spawning.MAX_NEARBY
            );
            case RAIDER -> patrols(
                humans.raiders.spawning.PATROLS_ENABLED,
                humans.raiders.spawning.SPAWN_INTERVAL_SECONDS,
                humans.raiders.spawning.SPAWN_CHANCE,
                humans.raiders.spawning.GROUP_MIN,
                humans.raiders.spawning.GROUP_MAX,
                humans.raiders.spawning.MAX_NEARBY
            );
            case VAULT_DWELLER -> Patrols.NONE;
        };
    }

    private static Patrols patrols(boolean enabled, int interval, double chance, int min, int max, int nearby) {
        return new Patrols(enabled, interval, chance, Math.min(min, max), Math.max(min, max), nearby);
    }
}
