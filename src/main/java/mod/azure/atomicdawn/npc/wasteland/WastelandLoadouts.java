package mod.azure.atomicdawn.npc.wasteland;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

import mod.azure.atomicdawn.powerarmor.PowerArmorSets;
import mod.azure.atomicdawn.registry.ADItems;
import mod.azure.atomicdawn.util.ItemAvailability;
import mod.azure.atomicdawn.weapon.instance.Weapons;

public final class WastelandLoadouts {

    private record ArmorKit(
        Item helmet,
        Item chestplate,
        Item leggings,
        Item boots
    ) {

        Item piece(EquipmentSlot slot) {
            return switch (slot) {
                case HEAD -> helmet;
                case CHEST -> chestplate;
                case LEGS -> leggings;
                default -> boots;
            };
        }
    }

    private static final ArmorKit LEATHER = new ArmorKit(
        Items.LEATHER_HELMET,
        Items.LEATHER_CHESTPLATE,
        Items.LEATHER_LEGGINGS,
        Items.LEATHER_BOOTS
    );

    private static final ArmorKit CHAINMAIL = new ArmorKit(
        Items.CHAINMAIL_HELMET,
        Items.CHAINMAIL_CHESTPLATE,
        Items.CHAINMAIL_LEGGINGS,
        Items.CHAINMAIL_BOOTS
    );

    private static final ArmorKit IRON = new ArmorKit(
        Items.IRON_HELMET,
        Items.IRON_CHESTPLATE,
        Items.IRON_LEGGINGS,
        Items.IRON_BOOTS
    );

    private static final ArmorKit GOLDEN = new ArmorKit(
        Items.GOLDEN_HELMET,
        Items.GOLDEN_CHESTPLATE,
        Items.GOLDEN_LEGGINGS,
        Items.GOLDEN_BOOTS
    );

    private static final ArmorKit DIAMOND = new ArmorKit(
        Items.DIAMOND_HELMET,
        Items.DIAMOND_CHESTPLATE,
        Items.DIAMOND_LEGGINGS,
        Items.DIAMOND_BOOTS
    );

    private static final EquipmentSlot[] ARMOR_SLOTS = {
        EquipmentSlot.HEAD,
        EquipmentSlot.CHEST,
        EquipmentSlot.LEGS,
        EquipmentSlot.FEET };

    private static final List<ArmorKit> SETTLER_ARMOR = List.of(LEATHER, LEATHER, LEATHER, CHAINMAIL, IRON);

    private static final List<ArmorKit> VAULT_ARMOR = List.of(LEATHER, LEATHER, CHAINMAIL);

    private static final List<ArmorKit> BROTHERHOOD_ARMOR = List.of(IRON, IRON, IRON, CHAINMAIL, DIAMOND);

    private static final List<ArmorKit> RAIDER_ARMOR = List.of(LEATHER, LEATHER, CHAINMAIL, CHAINMAIL, IRON, GOLDEN);

    private static final List<Item> SETTLER_MELEE = List.of(
        Items.WOODEN_AXE,
        Items.STONE_AXE,
        Items.STONE_SWORD,
        Items.WOODEN_SWORD,
        Items.STONE_SHOVEL
    );

    private static final List<Item> RAIDER_MELEE = List.of(
        Items.IRON_AXE,
        Items.STONE_AXE,
        Items.IRON_SWORD,
        Items.STONE_SWORD,
        Items.GOLDEN_AXE
    );

    private WastelandLoadouts() {}

    public static void equip(
        WastelandNpcEntity npc,
        ServerLevel level,
        WastelandArchetype archetype,
        WastelandSettings settings,
        RandomSource random,
        boolean powerArmor
    ) {
        npc.clearEquipment();
        var weapon = weapon(level, archetype, settings, random, powerArmor);
        if (ItemAvailability.available(weapon)) {
            npc.setItemSlot(EquipmentSlot.MAINHAND, weapon);
        }
        if (powerArmor) {
            return;
        }
        var kits = armorKits(archetype).stream()
            .filter(
                kit -> ItemAvailability.available(kit.helmet()) && ItemAvailability.available(kit.chestplate())
                    && ItemAvailability.available(kit.leggings()) && ItemAvailability.available(kit.boots())
            )
            .toList();
        if (kits.isEmpty()) {
            return;
        }
        var kit = kits.get(random.nextInt(kits.size()));
        for (var slot : ARMOR_SLOTS) {
            if (random.nextDouble() < settings.armorPieceChance()) {
                var chosen = random.nextInt(4) == 0 ? kits.get(random.nextInt(kits.size())) : kit;
                npc.setItemSlot(slot, new ItemStack(chosen.piece(slot)));
            }
        }
    }

    private static List<ArmorKit> armorKits(WastelandArchetype archetype) {
        return switch (archetype) {
            case SETTLER -> SETTLER_ARMOR;
            case VAULT_DWELLER -> VAULT_ARMOR;
            case BROTHERHOOD -> BROTHERHOOD_ARMOR;
            case RAIDER -> RAIDER_ARMOR;
        };
    }

    private static ItemStack weapon(
        ServerLevel level,
        WastelandArchetype archetype,
        WastelandSettings settings,
        RandomSource random,
        boolean powerArmor
    ) {
        if (powerArmor || random.nextDouble() < settings.gunChance()) {
            return Weapons.createNew(level, gun(archetype, random, powerArmor));
        }
        if (random.nextDouble() >= settings.meleeWeaponChance()) {
            return ItemStack.EMPTY;
        }
        return switch (archetype) {
            case SETTLER, VAULT_DWELLER -> new ItemStack(SETTLER_MELEE.get(random.nextInt(SETTLER_MELEE.size())));
            case BROTHERHOOD -> random.nextInt(3) == 0
                ? Weapons.createNew(level, ADItems.SUPER_SLEDGE.get())
                : new ItemStack(Items.IRON_SWORD);
            case RAIDER -> random.nextInt(8) == 0
                ? Weapons.createNew(level, ADItems.SUPER_SLEDGE.get())
                : new ItemStack(RAIDER_MELEE.get(random.nextInt(RAIDER_MELEE.size())));
        };
    }

    private static Item gun(WastelandArchetype archetype, RandomSource random, boolean powerArmor) {
        var roll = random.nextInt(10);
        return switch (archetype) {
            case SETTLER -> roll < 6 ? ADItems.TEN_MM_PISTOL.get() : ADItems.HUNTING_RIFLE.get();
            case VAULT_DWELLER -> roll < 7 ? ADItems.TEN_MM_PISTOL.get() : ADItems.LASER_RIFLE.get();
            case BROTHERHOOD -> {
                if (powerArmor) {
                    yield roll < 7 ? ADItems.LASER_RIFLE.get() : ADItems.COMBAT_SHOTGUN.get();
                }
                yield roll < 6
                    ? ADItems.LASER_RIFLE.get()
                    : roll < 8 ? ADItems.COMBAT_SHOTGUN.get() : ADItems.HUNTING_RIFLE.get();
            }
            case RAIDER -> roll < 4
                ? ADItems.COMBAT_SHOTGUN.get()
                : roll < 8 ? ADItems.TEN_MM_PISTOL.get() : ADItems.HUNTING_RIFLE.get();
        };
    }

    public static List<Item> powerArmorPieces(String set) {
        return switch (set) {
            case PowerArmorSets.T60 -> List.of(
                ADItems.T60_HELMET.get(),
                ADItems.T60_TORSO.get(),
                ADItems.T60_LEFT_ARM.get(),
                ADItems.T60_RIGHT_ARM.get(),
                ADItems.T60_LEFT_LEG.get(),
                ADItems.T60_RIGHT_LEG.get()
            );
            case PowerArmorSets.RAIDER -> List.of(
                ADItems.RAIDER_HELMET.get(),
                ADItems.RAIDER_TORSO.get(),
                ADItems.RAIDER_LEFT_ARM.get(),
                ADItems.RAIDER_RIGHT_ARM.get(),
                ADItems.RAIDER_LEFT_LEG.get(),
                ADItems.RAIDER_RIGHT_LEG.get()
            );
            default -> List.of();
        };
    }
}
