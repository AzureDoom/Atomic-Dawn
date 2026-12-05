package mod.azure.atomicdawn.legendary;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;

import mod.azure.atomicdawn.AtomicDawn;

public enum LegendaryRank {

    NONE(0, 1.0, 1.0),
    ONE_STAR(1, 2.0, 1.10),
    TWO_STAR(2, 2.4, 1.15),
    THREE_STAR(3, 3.2, 1.20),
    FOUR_STAR(4, 4.0, 1.25);

    public static final int MAX_STARS = 4;

    private static final LegendaryRank[] VALUES = values();

    private final int stars;

    private final double healthMultiplier;

    private final double damageMultiplier;

    LegendaryRank(int stars, double healthMultiplier, double damageMultiplier) {
        this.stars = stars;
        this.healthMultiplier = healthMultiplier;
        this.damageMultiplier = damageMultiplier;
    }

    public static LegendaryRank of(int stars) {
        return VALUES[Math.clamp(stars, 0, MAX_STARS)];
    }

    public int stars() {
        return stars;
    }

    public boolean legendary() {
        return this != NONE;
    }

    public double healthMultiplier() {
        if (AtomicDawn.CONFIG == null) {
            return healthMultiplier;
        }
        var config = AtomicDawn.CONFIG.server.legendaryEnemies.health;
        return switch (this) {
            case NONE -> 1.0;
            case ONE_STAR -> config.HEALTH_MULTIPLIER_ONE;
            case TWO_STAR -> config.HEALTH_MULTIPLIER_TWO;
            case THREE_STAR -> config.HEALTH_MULTIPLIER_THREE;
            case FOUR_STAR -> config.HEALTH_MULTIPLIER_FOUR;
        };
    }

    public double damageMultiplier() {
        if (AtomicDawn.CONFIG == null) {
            return damageMultiplier;
        }
        var config = AtomicDawn.CONFIG.server.legendaryEnemies.damage;
        return switch (this) {
            case NONE -> 1.0;
            case ONE_STAR -> config.DAMAGE_MULTIPLIER_ONE;
            case TWO_STAR -> config.DAMAGE_MULTIPLIER_TWO;
            case THREE_STAR -> config.DAMAGE_MULTIPLIER_THREE;
            case FOUR_STAR -> config.DAMAGE_MULTIPLIER_FOUR;
        };
    }

    public int weight() {
        var config = AtomicDawn.CONFIG.server.legendaryEnemies.weights;
        return switch (this) {
            case NONE -> 0;
            case ONE_STAR -> config.RANK_ONE_WEIGHT;
            case TWO_STAR -> config.RANK_TWO_WEIGHT;
            case THREE_STAR -> config.RANK_THREE_WEIGHT;
            case FOUR_STAR -> config.RANK_FOUR_WEIGHT;
        };
    }

    public Component starsComponent() {
        return Component.literal("★".repeat(stars)).withStyle(ChatFormatting.GOLD);
    }

    public static LegendaryRank weighted(RandomSource random, int min, int max) {
        var low = Math.clamp(min, 1, MAX_STARS);
        var high = Math.clamp(max, low, MAX_STARS);
        var total = 0;
        for (var stars = low; stars <= high; stars++) {
            total += Math.max(0, of(stars).weight());
        }
        if (total <= 0) {
            return of(low);
        }
        var roll = random.nextInt(total);
        for (var stars = low; stars <= high; stars++) {
            roll -= Math.max(0, of(stars).weight());
            if (roll < 0) {
                return of(stars);
            }
        }
        return of(high);
    }
}
