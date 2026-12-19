package mod.azure.atomicdawn.helper;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuConstructor;

import java.util.function.Consumer;

public final class ADExtendedMenuProvider extends SimpleMenuProvider {

    private final Consumer<RegistryFriendlyByteBuf> data;

    public ADExtendedMenuProvider(
        MenuConstructor constructor,
        Component title,
        Consumer<RegistryFriendlyByteBuf> data
    ) {
        super(constructor, title);
        this.data = data;
    }

    @Override
    public void writeClientSideData(ServerPlayer player, AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer) {
        data.accept(buffer);
    }
}
