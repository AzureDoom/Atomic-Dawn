package mod.azure.atomicdawn.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.camp.CampPlans;
import mod.azure.atomicdawn.item.CampPlanItem;
import mod.azure.atomicdawn.pipboy.holotape.HolotapeService;
import mod.azure.atomicdawn.util.ItemAvailability;

@SuppressWarnings("unused")
public final class ADCreativeTabs {

    public static final DeferredRegister<CreativeModeTab> REGISTER = DeferredRegister.create(
        Registries.CREATIVE_MODE_TAB,
        AtomicDawn.MOD_ID
    );

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = REGISTER.register(
        "main",
        () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.atomicdawn"))
            .icon(() -> new ItemStack(ADItems.TEN_MM_PISTOL.get()))
            .displayItems((parameters, output) -> {
                CreativeModeTab.Output filtered = (stack, visibility) -> {
                    if (ItemAvailability.available(stack)) {
                        output.accept(stack, visibility);
                    }
                };
                ADItems.weapons().forEach(filtered::accept);
                ADItems.ammo().forEach(filtered::accept);
                filtered.accept(ADItems.AMMO_CONTAINER.get());
                filtered.accept(ADItems.REPAIR_KIT.get());
                filtered.accept(ADItems.BOBBY_PIN.get());
                filtered.accept(ADItems.BOTTLE_CAP.get());
                ADItems.PADLOCKS.values().forEach(padlock -> filtered.accept(padlock.get()));
                filtered.accept(ADItems.LEGENDARY_MODULE.get());
                filtered.accept(ADItems.RADAWAY.get());
                filtered.accept(ADItems.FERAL_GHOUL_SPAWN_EGG.get());
                filtered.accept(ADItems.SCORCHED_SPAWN_EGG.get());
                filtered.accept(ADItems.SUPER_MUTANT_SPAWN_EGG.get());
                filtered.accept(ADItems.SCORCHBEAST_SPAWN_EGG.get());
                filtered.accept(ADItems.MISTER_HANDY_SPAWN_EGG.get());
                filtered.accept(ADItems.BRAHMIN_SPAWN_EGG.get());
                filtered.accept(ADItems.SETTLER_SPAWN_EGG.get());
                filtered.accept(ADItems.VAULT_DWELLER_SPAWN_EGG.get());
                filtered.accept(ADItems.BROTHERHOOD_SOLDIER_SPAWN_EGG.get());
                filtered.accept(ADItems.RAIDER_SPAWN_EGG.get());
                filtered.accept(ADItems.RAD_X.get());
                filtered.accept(ADItems.STIMPAK.get());
                filtered.accept(ADItems.DOCTORS_BAG.get());
                ADItems.NUKA_COLAS.values().forEach(cola -> filtered.accept(cola.get()));
                filtered.accept(ADItems.BRAHMIN_MILK.get());
                filtered.accept(ADItems.DIRTY_WATER.get());
                filtered.accept(ADItems.BOILED_WATER.get());
                filtered.accept(ADItems.GHOULIFICATION_TREATMENT.get());
                filtered.accept(ADItems.HUMAN_RESTORATION_TREATMENT.get());
                filtered.accept(ADItems.FERAL_STABILIZER.get());
                filtered.accept(ADItems.NPC_WAND.get());
                ADItems.SERUMS.values().forEach(serum -> filtered.accept(serum.get()));
                filtered.accept(ADItems.IRRADIATED_WATER_BUCKET.get());
                ADItems.JUNK.values().forEach(junk -> filtered.accept(junk.get()));
                filtered.accept(ADItems.POWER_ARMOR_STATION.get());
                filtered.accept(ADItems.WEAPONS_WORKBENCH.get());
                filtered.accept(ADItems.TINKERS_BENCH.get());
                filtered.accept(ADItems.ARMOR_BENCH.get());
                filtered.accept(ADItems.CAMP_MODULE.get());
                filtered.accept(ADItems.CAMP_STASH.get());
                filtered.accept(ADItems.SCRAPBOX.get());
                filtered.accept(ADItems.VAULT_DOOR.get());
                filtered.accept(ADItems.TERMINAL.get());
                filtered.accept(ADItems.WASTE_BARREL.get());
                filtered.accept(ADItems.LEAKING_WASTE_BARREL.get());
                filtered.accept(ADItems.TOXIC_SLUDGE.get());
                filtered.accept(ADItems.FISSURE_ROCK.get());
                filtered.accept(ADItems.FISSURE_SCAR.get());
                filtered.accept(ADItems.FISSURE_VENT.get());
                filtered.accept(ADItems.POWER_ARMOR_CHASSIS.get());
                filtered.accept(ADItems.FUSION_CORE.get());
                parameters.holders()
                    .lookup(ADRegistries.HOLOTAPE)
                    .ifPresent(
                        registry -> registry.listElements()
                            .forEach(holder -> filtered.accept(HolotapeService.stack(holder.key().identifier())))
                    );
                CampPlans.all(parameters.holders()).forEach(plan -> filtered.accept(CampPlanItem.stack(plan)));
                ADItems.powerArmorPieces().forEach(filtered::accept);
                ADItems.armorPieces().forEach(filtered::accept);
            })
            .build()
    );

    private ADCreativeTabs() {}
}
