package mod.azure.atomicdawn.ammunition;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.function.BiConsumer;

import mod.azure.atomicdawn.registry.ADAttachments;
import mod.azure.atomicdawn.registry.ADDataComponents;
import mod.azure.atomicdawn.registry.ADItems;

public final class AmmoHandlers {

    private AmmoHandlers() {}

    @Nullable
    private static ResourceHandler<ItemResource> handler(Player player, int slot) {
        var holder = player.getInventory().getItem(slot);
        if (
            holder.isEmpty() || holder.getItem() instanceof AmmoItem || holder.is(ADItems.AMMO_CONTAINER.get())
                || holder.has(DataComponents.BUNDLE_CONTENTS) || holder.has(DataComponents.CONTAINER)
        ) {
            return null;
        }
        return holder.getCapability(Capabilities.Item.ITEM, ItemAccess.forPlayerSlot(player, slot));
    }

    private static boolean carrier(ItemResource resource) {
        return resource.getItem() == ADItems.AMMO_CONTAINER.get() || resource.has(DataComponents.BUNDLE_CONTENTS)
            || resource.has(DataComponents.CONTAINER);
    }

    private static int roundsPerBox(ItemResource resource) {
        return AmmoInventory.rounds(resource.toStack(1));
    }

    private static void forEachAmmo(Player player, BiConsumer<Item, Integer> sink) {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            var handler = handler(player, slot);
            if (handler == null) {
                continue;
            }
            for (int index = 0; index < handler.size(); index++) {
                var resource = handler.getResource(index);
                if (resource.isEmpty()) {
                    continue;
                }
                var amount = handler.getAmountAsInt(index);
                if (resource.getItem() instanceof AmmoItem) {
                    sink.accept(resource.getItem(), amount * roundsPerBox(resource));
                } else if (amount == 1 && carrier(resource)) {
                    for (var contained : AmmoInventory.nestedAmmo(resource.toStack(1))) {
                        sink.accept(contained.getItem(), AmmoInventory.rounds(contained));
                    }
                }
            }
        }
    }

    public static int count(Player player, Item ammo) {
        if (player.level().isClientSide()) {
            return player.getData(ADAttachments.AMMO_RESERVE.get()).get(ammo);
        }
        var total = new int[1];
        forEachAmmo(player, (item, rounds) -> {
            if (item == ammo) {
                total[0] += rounds;
            }
        });
        return total[0];
    }

    public static void refresh(ServerPlayer player) {
        var totals = new HashMap<Item, Integer>();
        forEachAmmo(player, (item, rounds) -> totals.merge(item, rounds, Integer::sum));
        var reserve = new AmmoReserve(totals);
        if (!reserve.equals(player.getData(ADAttachments.AMMO_RESERVE.get()))) {
            player.setData(ADAttachments.AMMO_RESERVE.get(), reserve);
        }
    }

    static int take(ServerPlayer player, Item ammo, int amount, int size, List<ItemStack> leftovers) {
        int remaining = amount;
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize() && remaining > 0; slot++) {
            var handler = handler(player, slot);
            if (handler == null) {
                continue;
            }
            for (int pass = 0; pass < 2 && remaining > 0; pass++) {
                for (int index = 0; index < handler.size() && remaining > 0; index++) {
                    var resource = handler.getResource(index);
                    if (resource.isEmpty() || resource.getItem() != ammo) {
                        continue;
                    }
                    var available = roundsPerBox(resource);
                    if ((pass == 0) != (available < size)) {
                        continue;
                    }
                    remaining = takeLoose(handler, index, resource, available, remaining, leftovers);
                }
            }
            for (int index = 0; index < handler.size() && remaining > 0; index++) {
                remaining = takeNested(handler, index, ammo, remaining, size, leftovers);
            }
        }
        return remaining;
    }

    private static int takeLoose(
        ResourceHandler<ItemResource> handler,
        int index,
        ItemResource resource,
        int available,
        int remaining,
        List<ItemStack> leftovers
    ) {
        var whole = Math.min(handler.getAmountAsInt(index), remaining / available);
        if (whole > 0) {
            try (var transaction = Transaction.openRoot()) {
                var taken = handler.extract(index, resource, whole, transaction);
                transaction.commit();
                remaining -= taken * available;
            }
        }
        if (
            remaining <= 0 || remaining >= available || handler.getAmountAsInt(index) <= 0
                || !resource.equals(handler.getResource(index))
        ) {
            return remaining;
        }
        var partial = resource.toStack(1);
        partial.set(ADDataComponents.AMMO_REMAINING.get(), available - remaining);
        try (var transaction = Transaction.openRoot()) {
            if (handler.extract(index, resource, 1, transaction) != 1) {
                return remaining;
            }
            var stored = handler.insert(ItemResource.of(partial), 1, transaction) == 1;
            transaction.commit();
            if (!stored) {
                leftovers.add(partial);
            }
        }
        return 0;
    }

    private static int takeNested(
        ResourceHandler<ItemResource> handler,
        int index,
        Item ammo,
        int remaining,
        int size,
        List<ItemStack> leftovers
    ) {
        var resource = handler.getResource(index);
        if (resource.isEmpty() || !carrier(resource) || handler.getAmountAsInt(index) != 1) {
            return remaining;
        }
        var holder = resource.toStack(1);
        if (!AmmoInventory.contains(holder, ammo)) {
            return remaining;
        }
        var pending = new ArrayList<ItemStack>();
        var left = AmmoInventory.takeNested(holder, ammo, remaining, size, pending, 1);
        if (left == remaining) {
            return remaining;
        }
        try (var transaction = Transaction.openRoot()) {
            if (
                handler.extract(index, resource, 1, transaction) != 1
                    || handler.insert(index, ItemResource.of(holder), 1, transaction) != 1
            ) {
                return remaining;
            }
            transaction.commit();
        }
        leftovers.addAll(pending);
        return left;
    }
}
