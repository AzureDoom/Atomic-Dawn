package mod.azure.atomicdawn.npc.wasteland;

import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import mod.azure.atomicdawn.item.NukaCola;
import mod.azure.atomicdawn.npc.NpcShop;
import mod.azure.atomicdawn.registry.ADItems;

public final class WastelandTrades {

    private record Offer(
        Supplier<Item> item,
        int count,
        int caps,
        boolean selling
    ) {}

    private static final List<Offer> SETTLER = List.of(
        sell(() -> ADItems.STIMPAK.get(), 1, 30),
        sell(() -> ADItems.RADAWAY.get(), 1, 25),
        sell(() -> ADItems.RAD_X.get(), 1, 20),
        sell(() -> ADItems.BOILED_WATER.get(), 1, 6),
        sell(() -> ADItems.BRAHMIN_MILK.get(), 1, 8),
        sell(() -> ADItems.NUKA_COLAS.get(NukaCola.CLASSIC).get(), 1, 12),
        sell(() -> ADItems.AMMO_10MM.get(), 10, 8),
        sell(() -> ADItems.SHOTGUN_SHELL.get(), 6, 10),
        sell(() -> ADItems.BOBBY_PIN.get(), 3, 6),
        sell(junk("duct_tape"), 1, 6),
        sell(junk("wonderglue"), 1, 8),
        sell(junk("tin_can"), 2, 2),
        buy(junk("tin_can"), 5, 2),
        buy(junk("coffee_mug"), 3, 2),
        buy(junk("teddy_bear"), 1, 3),
        buy(junk("baseball"), 2, 3),
        buy(junk("pre_war_money"), 1, 4),
        buy(junk("duct_tape"), 1, 2)
    );

    private static final List<Offer> VAULT_DWELLER = List.of(
        sell(() -> ADItems.STIMPAK.get(), 1, 28),
        sell(() -> ADItems.RADAWAY.get(), 1, 22),
        sell(() -> ADItems.RAD_X.get(), 1, 18),
        sell(() -> ADItems.FUSION_CELL.get(), 5, 15),
        sell(() -> ADItems.HOLOTAPE.get(), 1, 10),
        sell(junk("circuit_board"), 1, 12),
        sell(junk("vacuum_tube"), 1, 8),
        sell(junk("light_bulb"), 1, 4),
        sell(junk("alarm_clock"), 1, 6),
        buy(junk("circuit_board"), 1, 5),
        buy(junk("vacuum_tube"), 1, 3),
        buy(junk("alarm_clock"), 1, 2),
        buy(junk("desk_fan"), 1, 3),
        buy(junk("toaster"), 1, 3),
        buy(junk("telephone"), 1, 3),
        buy(junk("hot_plate"), 1, 2),
        buy(junk("typewriter"), 1, 4)
    );

    private WastelandTrades() {}

    private static Offer sell(Supplier<Item> item, int count, int caps) {
        return new Offer(item, count, caps, true);
    }

    private static Offer buy(Supplier<Item> item, int count, int caps) {
        return new Offer(item, count, caps, false);
    }

    private static Supplier<Item> junk(String name) {
        return () -> ADItems.JUNK.get(name).get();
    }

    public static NpcShop roll(WastelandArchetype archetype, WastelandSettings settings, RandomSource random) {
        var pool = switch (archetype) {
            case SETTLER -> SETTLER;
            case VAULT_DWELLER -> VAULT_DWELLER;
            default -> List.<Offer>of();
        };
        if (pool.isEmpty() || random.nextDouble() >= settings.traderChance()) {
            return NpcShop.EMPTY;
        }
        var low = Math.min(settings.tradeMin(), settings.tradeMax());
        var high = Math.max(settings.tradeMin(), settings.tradeMax());
        var count = Math.min(Math.min(pool.size(), NpcShop.MAX_TRADES), low + random.nextInt(high - low + 1));
        var available = new ArrayList<>(pool);
        var trades = new ArrayList<NpcShop.Trade>();
        while (trades.size() < count && !available.isEmpty()) {
            var offer = available.remove(random.nextInt(available.size()));
            trades.add(trade(offer, random));
        }
        trades.sort((a, b) -> Boolean.compare(isSale(b), isSale(a)));
        return new NpcShop(List.copyOf(trades), settings.tradeStock(), settings.restockMinutes());
    }

    private static boolean isSale(NpcShop.Trade trade) {
        return trade.costA().is(ADItems.BOTTLE_CAP.get());
    }

    private static NpcShop.Trade trade(Offer offer, RandomSource random) {
        var caps = Math.clamp(Math.round(offer.caps() * (0.8F + random.nextFloat() * 0.4F)), 1, 99);
        var goods = new ItemStack(offer.item().get(), offer.count());
        var money = new ItemStack(ADItems.BOTTLE_CAP.get(), caps);
        return offer.selling()
            ? new NpcShop.Trade(money, ItemStack.EMPTY, goods)
            : new NpcShop.Trade(goods, ItemStack.EMPTY, money);
    }
}
