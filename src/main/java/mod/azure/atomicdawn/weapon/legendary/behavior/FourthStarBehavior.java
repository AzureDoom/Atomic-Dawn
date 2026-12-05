package mod.azure.atomicdawn.weapon.legendary.behavior;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;

import mod.azure.atomicdawn.ghoul.GhoulService;
import mod.azure.atomicdawn.limb.LimbService;
import mod.azure.atomicdawn.party.PartyService;
import mod.azure.atomicdawn.vats.BodyPart;
import mod.azure.atomicdawn.weapon.instance.Weapons;
import mod.azure.atomicdawn.weapon.legendary.FourthStarCombat;
import mod.azure.atomicdawn.weapon.legendary.LegendaryBehavior;
import mod.azure.atomicdawn.weapon.legendary.LegendaryContext;
import mod.azure.atomicdawn.weapon.legendary.LegendaryHooks;

public record FourthStarBehavior(String effect) implements LegendaryBehavior {

    public static final MapCodec<FourthStarBehavior> CODEC = Codec.STRING.fieldOf("effect")
        .xmap(FourthStarBehavior::new, FourthStarBehavior::effect);

    @Override
    public MapCodec<FourthStarBehavior> codec() {
        return CODEC;
    }

    @Override
    public float damageMultiplier(LegendaryContext context) {
        return switch (effect) {
            case "bullys" -> {
                int count = 0;
                if (context.target() instanceof LivingEntity living) {
                    for (var part : BodyPart.values()) {
                        if (LimbService.crippled(living, part))
                            count++;
                    }
                }
                yield 1F + Math.min(3, count) * 0.25F;
            }
            case "encirclers" -> 1F + Math.min(
                5,
                context.level()
                    .getEntitiesOfClass(
                        LivingEntity.class,
                        context.attacker().getBoundingBox().inflate(8),
                        e -> e instanceof Enemy && e.isAlive() && !LegendaryHooks.friendly(context.attacker(), e)
                            && e.distanceToSqr(context.attacker()) <= 64
                    )
                    .size()
            ) * 0.1F;
            case "polished" -> 1F + 0.6F * Math.clamp((condition(context) - 0.5F) * 2F, 0F, 1F);
            case "tarnished" -> 1F + 1.2F * Math.clamp(1F - condition(context), 0F, 1F);
            case "fencers" -> 1F + Math.min(
                0.5F,
                0.125F * (1 + PartyService.onlineMates(context.attacker())
                    .stream()
                    .filter(
                        mate -> mate != context.attacker() && mate.level() == context.level()
                            && mate.distanceToSqr(context.attacker()) <= 225
                    )
                    .count())
            );
            case "pounders" -> FourthStarCombat.pounderBonus(context);
            case "retaliators" -> FourthStarCombat.retaliatorBonus(context);
            case "icemens" -> context.shooter().vatsActive() ? 1.2F : 1F;
            default -> 1F;
        };
    }

    private static float condition(LegendaryContext context) {
        var definition = Weapons.definition(context.level(), context.weapon());
        return definition == null ? 1F : Weapons.condition(context.weapon(), definition).fraction();
    }

    @Override
    public void onHit(LegendaryContext context, float damageDealt) {
        FourthStarCombat.onHit(context, effect);
        if (
            effect.equals("icemens") && context.shooter().vatsActive()
                && context.target() instanceof LivingEntity living && living.isAlive()
        ) {
            living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1), context.attacker());
        }
    }

    @Override
    public void onKill(LegendaryContext context, float damageDealt) {
        if (effect.equals("thrill_seekers"))
            FourthStarCombat.onKill(context);
        if (!effect.equals("satiated"))
            return;
        var player = context.attacker();
        if (GhoulService.isGhoul(player)) {
            GhoulService.restoreStability(player, GhoulService.maxStability() * 0.05F);
        } else {
            player.getFoodData().eat(2, 0F);
        }
    }
}
