package mod.azure.atomicdawn.caps;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.Merchant;
import org.jetbrains.annotations.NotNull;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.registry.ADItems;

public class CapsMerchantMenu extends MerchantMenu {

    private static final int[] PAYMENT_SLOTS = { 0, 1 };

    private final Player owner;

    private int fromBalance;

    private int pendingEarnings;

    public CapsMerchantMenu(int containerId, Inventory inventory, Merchant merchant) {
        super(containerId, inventory, merchant);
        this.owner = inventory.player;
    }

    public void queueEarnings(int amount) {
        if (amount > 0 && AtomicDawn.CONFIG.common.economy.bottleCaps.CAPS_TRADE_EARNINGS_TO_BALANCE) {
            pendingEarnings += amount;
        }
    }

    @Override
    public void tryMoveItems(int selectedIndex) {
        if (!(owner instanceof ServerPlayer player)) {
            super.tryMoveItems(selectedIndex);
            return;
        }
        reclaim(player);
        super.tryMoveItems(selectedIndex);
        if (!AtomicDawn.CONFIG.common.economy.bottleCaps.CAPS_TRADES_USE_BALANCE) {
            return;
        }
        var offers = getOffers();
        if (selectedIndex < 0 || selectedIndex >= offers.size()) {
            return;
        }
        var offer = offers.get(selectedIndex);
        topUp(player, PAYMENT_SLOTS[0], offer.getCostA());
        topUp(player, PAYMENT_SLOTS[1], offer.getCostB());
        broadcastChanges();
    }

    private void topUp(ServerPlayer player, int index, ItemStack cost) {
        if (!CapsService.isCaps(cost)) {
            return;
        }
        var slot = getSlot(index);
        var current = slot.getItem();
        if (!current.isEmpty() && !CapsService.isCaps(current)) {
            return;
        }
        var limit = new ItemStack(ADItems.BOTTLE_CAP.get()).getMaxStackSize();
        var needed = Math.min(cost.getCount(), limit) - current.getCount();
        if (needed <= 0) {
            return;
        }
        var taken = CapsService.take(player, needed);
        if (taken <= 0) {
            return;
        }
        slot.set(new ItemStack(ADItems.BOTTLE_CAP.get(), current.getCount() + taken));
        fromBalance += taken;
    }

    private int capsInPayment() {
        var total = 0;
        for (var index : PAYMENT_SLOTS) {
            var stack = getSlot(index).getItem();
            if (CapsService.isCaps(stack)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private void reclaim(ServerPlayer player) {
        fromBalance = Math.min(fromBalance, capsInPayment());
        for (var index : PAYMENT_SLOTS) {
            if (fromBalance <= 0) {
                break;
            }
            var slot = getSlot(index);
            var stack = slot.getItem();
            if (!CapsService.isCaps(stack)) {
                continue;
            }
            var amount = Math.min(stack.getCount(), fromBalance);
            var returned = CapsService.add(player, amount);
            if (returned <= 0) {
                continue;
            }
            slot.set(stack.getCount() == returned ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - returned));
            fromBalance -= returned;
        }
    }

    @Override
    public void broadcastChanges() {
        if (owner instanceof ServerPlayer player) {
            fromBalance = Math.min(fromBalance, capsInPayment());
            collectEarnings(player);
        }
        super.broadcastChanges();
    }

    private void collectEarnings(ServerPlayer player) {
        if (pendingEarnings <= 0) {
            return;
        }
        var wanted = Math.min(pendingEarnings, CapsService.room(player));
        pendingEarnings = 0;
        if (wanted <= 0) {
            return;
        }
        var collected = 0;
        var carried = getCarried();
        if (CapsService.isCaps(carried)) {
            var amount = Math.min(carried.getCount(), wanted);
            carried.shrink(amount);
            setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
            collected += amount;
        }
        collected += CapsService.removeFromInventory(player, wanted - collected);
        CapsService.add(player, collected);
    }

    @Override
    public void removed(@NotNull Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            collectEarnings(serverPlayer);
            reclaim(serverPlayer);
        }
        super.removed(player);
    }
}
