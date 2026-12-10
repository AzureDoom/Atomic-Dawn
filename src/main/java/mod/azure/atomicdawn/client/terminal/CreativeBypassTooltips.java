package mod.azure.atomicdawn.client.terminal;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.item.PadlockItem;
import mod.azure.atomicdawn.registry.ADItems;

@SuppressWarnings("unused")
@EventBusSubscriber(modid = AtomicDawn.MOD_ID, value = Dist.CLIENT)
public final class CreativeBypassTooltips {

    private CreativeBypassTooltips() {}

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        var player = event.getEntity();
        if (player == null || !player.isCreative()) {
            return;
        }
        var stack = event.getItemStack();
        String key = null;
        if (stack.is(ADItems.TERMINAL.get())) {
            var general = AtomicDawn.CONFIG.common.settlement.terminals.general;
            if (general.TERMINAL_CREATIVE_BYPASS) {
                key = general.TERMINAL_CREATIVE_SETUP
                    ? "tooltip.atomicdawn.creative_bypass.terminal_setup"
                    : "tooltip.atomicdawn.creative_bypass.terminal";
            }
        } else if (stack.is(ADItems.BOBBY_PIN.get()) || stack.getItem() instanceof PadlockItem) {
            key = "tooltip.atomicdawn.creative_bypass.lock";
        }
        if (key != null) {
            event.getToolTip()
                .add(Component.translatable(key).withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.ITALIC));
        }
    }
}
