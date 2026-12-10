package mod.azure.atomicdawn.caps;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.registry.ADAttachments;
import mod.azure.atomicdawn.registry.ADItems;
import mod.azure.atomicdawn.util.PlayerItems;

@SuppressWarnings("unused")
public final class CapsService {

    private CapsService() {}

    public static boolean isCaps(ItemStack stack) {
        return !stack.isEmpty() && stack.is(ADItems.BOTTLE_CAP.get());
    }

    public static int balance(Player player) {
        return Math.max(0, player.getData(ADAttachments.CAPS.get()));
    }

    public static int maxBalance() {
        return AtomicDawn.CONFIG.common.economy.bottleCaps.CAPS_MAX_BALANCE;
    }

    public static int room(Player player) {
        return Math.max(0, maxBalance() - balance(player));
    }

    public static void set(ServerPlayer player, int amount) {
        player.setData(ADAttachments.CAPS.get(), Math.clamp(amount, 0, maxBalance()));
    }

    public static int add(ServerPlayer player, int amount) {
        if (amount <= 0) {
            return 0;
        }
        var added = Math.min(amount, room(player));
        if (added > 0) {
            set(player, balance(player) + added);
        }
        return added;
    }

    public static int take(ServerPlayer player, int amount) {
        if (amount <= 0) {
            return 0;
        }
        var taken = Math.min(amount, balance(player));
        if (taken > 0) {
            set(player, balance(player) - taken);
        }
        return taken;
    }

    public static boolean spend(ServerPlayer player, int amount) {
        if (amount < 0 || balance(player) < amount) {
            return false;
        }
        set(player, balance(player) - amount);
        return true;
    }

    public static final int MAX_WITHDRAW = 1000;

    public static void withdraw(ServerPlayer player, int amount) {
        var taken = take(player, Math.min(amount, MAX_WITHDRAW));
        if (taken <= 0) {
            notify(player, Component.translatable("caps.atomicdawn.none").withStyle(ChatFormatting.RED));
            return;
        }
        var maxStack = new ItemStack(ADItems.BOTTLE_CAP.get()).getMaxStackSize();
        var left = taken;
        while (left > 0) {
            var count = Math.min(left, maxStack);
            PlayerItems.give(player, new ItemStack(ADItems.BOTTLE_CAP.get(), count));
            left -= count;
        }
        notify(player, Component.translatable("caps.atomicdawn.withdrew", taken, balance(player)));
    }

    public static void depositAll(ServerPlayer player) {
        var deposited = removeFromInventory(player, room(player));
        if (deposited <= 0) {
            notify(
                player,
                Component.translatable(room(player) <= 0 ? "caps.atomicdawn.full" : "caps.atomicdawn.nothing")
                    .withStyle(ChatFormatting.RED)
            );
            return;
        }
        add(player, deposited);
        notify(player, Component.translatable("caps.atomicdawn.deposited", deposited, balance(player)));
    }

    public static int removeFromInventory(ServerPlayer player, int limit) {
        if (limit <= 0) {
            return 0;
        }
        var removed = 0;
        var inventory = player.getInventory();
        for (var slot = 0; slot < inventory.getContainerSize() && removed < limit; slot++) {
            var stack = inventory.getItem(slot);
            if (!isCaps(stack)) {
                continue;
            }
            var count = Math.min(stack.getCount(), limit - removed);
            stack.shrink(count);
            removed += count;
        }
        if (removed > 0) {
            inventory.setChanged();
        }
        return removed;
    }

    public static void showBalance(ServerPlayer player) {
        notify(player, Component.translatable("caps.atomicdawn.balance", balance(player)));
    }

    private static void notify(ServerPlayer player, Component message) {
        player.sendSystemMessage(message, true);
    }
}
