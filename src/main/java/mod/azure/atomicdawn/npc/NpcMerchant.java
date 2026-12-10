package mod.azure.atomicdawn.npc;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import mod.azure.atomicdawn.caps.CapsMerchantMenu;
import mod.azure.atomicdawn.caps.CapsService;
import mod.azure.atomicdawn.special.BarterSkill;
import mod.azure.atomicdawn.util.ItemAvailability;

public final class NpcMerchant implements Merchant {

    private static final double MAX_DISTANCE_SQR = 8.0 * 8.0;

    private final NpcEntity npc;

    @Nullable
    private Player trading;

    @Nullable
    private MerchantOffers offers;

    private final List<Integer> tradeIndices = new ArrayList<>();

    NpcMerchant(NpcEntity npc) {
        this.npc = npc;
    }

    @Override
    public void setTradingPlayer(@Nullable Player player) {
        if (trading != player || player == null) {
            offers = null;
        }
        trading = player;
    }

    @Override
    public @Nullable Player getTradingPlayer() {
        return trading;
    }

    @Override
    public @NotNull MerchantOffers getOffers() {
        if (offers == null) {
            offers = build();
        }
        return offers;
    }

    private MerchantOffers build() {
        var result = new MerchantOffers();
        tradeIndices.clear();
        var shop = npc.config().shop();
        var maxUses = shop.stock() > 0 ? shop.stock() : Integer.MAX_VALUE;
        var adjustment = trading == null ? 0F : BarterSkill.priceAdjustment(trading, npc);
        for (var i = 0; i < shop.trades().size(); i++) {
            var trade = shop.trades().get(i);
            if (
                !ItemAvailability.available(trade.result()) || !ItemAvailability.available(trade.costA())
                    || !ItemAvailability.available(trade.costB())
            ) {
                continue;
            }
            var first = BarterSkill.adjust(trade.costA(), -adjustment);
            var second = BarterSkill.adjust(trade.costB(), -adjustment);
            var payout = BarterSkill.adjust(trade.result(), adjustment);
            var costB = second.isEmpty()
                ? Optional.<ItemCost>empty()
                : Optional.of(new ItemCost(second.getItem(), second.getCount()));
            tradeIndices.add(i);
            result.add(
                new MerchantOffer(
                    new ItemCost(first.getItem(), first.getCount()),
                    costB,
                    payout,
                    npc.shopUses(i),
                    maxUses,
                    0,
                    0F
                )
            );
        }
        return result;
    }

    @Override
    public void openTradingScreen(@NotNull Player player, @NotNull Component name, int level) {
        var id = player.openMenu(
            new SimpleMenuProvider(
                (containerId, inventory, ignored) -> new CapsMerchantMenu(
                    containerId,
                    inventory,
                    this
                ),
                name
            )
        );
        if (id.isEmpty()) {
            return;
        }
        var current = getOffers();
        if (!current.isEmpty()) {
            player.sendMerchantOffers(id.getAsInt(), current, level, getVillagerXp(), showProgressBar(), canRestock());
        }
        if (player instanceof ServerPlayer serverPlayer) {
            CapsService.showBalance(serverPlayer);
        }
    }

    @Override
    public void overrideOffers(@NotNull MerchantOffers value) {}

    @Override
    public void notifyTrade(@NotNull MerchantOffer offer) {
        offer.increaseUses();
        var index = getOffers().indexOf(offer);
        if (index >= 0 && index < tradeIndices.size()) {
            npc.recordShopUse(tradeIndices.get(index), offer.getUses());
        }
        npc.emote("swing");
        var result = offer.getResult();
        if (
            CapsService.isCaps(result) && trading instanceof ServerPlayer player
                && player.containerMenu instanceof CapsMerchantMenu menu
        ) {
            menu.queueEarnings(result.getCount());
        }
    }

    @Override
    public void notifyTradeUpdated(@NotNull ItemStack stack) {}

    @Override
    public int getVillagerXp() {
        return 0;
    }

    @Override
    public void overrideXp(int xp) {}

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    public @NotNull SoundEvent getNotifyTradeSound() {
        return SoundEvents.VILLAGER_YES;
    }

    @Override
    public boolean isClientSide() {
        return npc.level().isClientSide();
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return trading == player && npc.isAlive() && !npc.isDowned() && player.distanceToSqr(npc) <= MAX_DISTANCE_SQR;
    }
}
