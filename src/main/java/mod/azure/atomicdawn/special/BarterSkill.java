package mod.azure.atomicdawn.special;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import mod.azure.atomicdawn.caps.CapsService;
import mod.azure.atomicdawn.npc.NpcEntity;
import mod.azure.atomicdawn.perks.PerkEffectType;
import mod.azure.atomicdawn.perks.PerkHooks;
import mod.azure.atomicdawn.story.StoryService;

public final class BarterSkill {

    private BarterSkill() {}

    public static int value(Player player) {
        var charisma = SpecialStatResolver.resolve(player).effective(SpecialAttribute.CHARISMA);
        var perk = Math.round(PerkHooks.value(player, PerkEffectType.BARTER));
        return Math.clamp(Math.max(0, charisma) * 2L + Math.max(0, perk), 0, 100);
    }

    public static float priceAdjustment(Player player, NpcEntity npc) {
        var reputation = StoryService.factionsOf(npc).stream().mapToDouble(id -> {
            var faction = StoryService.faction(player.level().registryAccess(), id).orElseThrow();
            var score = StoryService.reputation(player, id);
            var range = score >= 0 ? Math.max(1, faction.max()) : Math.max(1, -faction.min());
            return Math.clamp(score / (double) range, -1D, 1D);
        }).average().orElse(0D);
        return value(player) * 0.005F + (float) reputation * 0.2F;
    }

    public static ItemStack adjust(ItemStack stack, float adjustment) {
        if (!CapsService.isCaps(stack)) {
            return stack.copy();
        }
        var count = Math.clamp(Math.round(stack.getCount() * (1F + adjustment)), 1, stack.getMaxStackSize());
        return stack.copyWithCount(count);
    }
}
