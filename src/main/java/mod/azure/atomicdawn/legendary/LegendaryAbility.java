package mod.azure.atomicdawn.legendary;

import com.mojang.serialization.Codec;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.helper.ADEntityUtil;

public enum LegendaryAbility implements StringRepresentable {

    EPIC_ACCURACY("epic_accuracy"),
    EPIC_RADIOACTIVE("epic_radioactive"),
    EPIC_POISON("epic_poison"),
    EPIC_EXPLODE("epic_explode");

    public static final Codec<LegendaryAbility> CODEC = StringRepresentable.fromEnum(LegendaryAbility::values);

    private final String serializedName;

    private final TagKey<EntityType<?>> tag;

    LegendaryAbility(String serializedName) {
        this.serializedName = serializedName;
        this.tag = LegendaryTags.entity(serializedName);
    }

    public TagKey<EntityType<?>> tag() {
        return tag;
    }

    public String translationKey() {
        return "legendary_ability.atomicdawn." + serializedName;
    }

    public boolean has(@Nullable Entity entity) {
        if (!(entity instanceof LivingEntity living) || !ADEntityUtil.isIn(living, tag)) {
            return false;
        }
        var rank = LegendaryService.rank(living);
        if (!rank.legendary() || !AtomicDawn.CONFIG.server.legendaryEnemies.abilities.ABILITIES_ENABLED) {
            return false;
        }
        return rank.stars() >= LegendaryProfiles.of(living).abilityMinRanks().getOrDefault(this, 1);
    }

    public static List<LegendaryAbility> active(LivingEntity entity) {
        var abilities = new ArrayList<LegendaryAbility>();
        for (var ability : values()) {
            if (ability.has(entity)) {
                abilities.add(ability);
            }
        }
        return abilities;
    }

    public static float spreadMultiplier(@Nullable Entity shooter) {
        return EPIC_ACCURACY.has(shooter)
            ? (float) AtomicDawn.CONFIG.server.legendaryEnemies.abilities.ACCURACY_SPREAD_MULTIPLIER
            : 1F;
    }

    public static float radiationMultiplier(@Nullable Entity source) {
        return EPIC_RADIOACTIVE.has(source)
            ? (float) AtomicDawn.CONFIG.server.legendaryEnemies.abilities.RADIATION_MULTIPLIER
            : 1F;
    }

    @Override
    public @NotNull String getSerializedName() {
        return serializedName;
    }
}
