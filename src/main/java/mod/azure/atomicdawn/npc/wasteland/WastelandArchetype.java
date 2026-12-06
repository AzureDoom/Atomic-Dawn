package mod.azure.atomicdawn.npc.wasteland;

import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.helper.ADRegistryUtil;
import mod.azure.atomicdawn.npc.NpcCombat;
import mod.azure.atomicdawn.powerarmor.PowerArmorSets;

public enum WastelandArchetype implements StringRepresentable {

    SETTLER(
        "settler", "settlersbos", List.of("female_1", "female_2", "female_3"), List.of(
            "male_1",
            "male_2",
            "male_3"
        ), NpcCombat.Hostility.DEFENSIVE, null
    ),
    VAULT_DWELLER(
        "vault_dweller", "vault_dwellers", List.of("female_1"), List.of("male_1"), NpcCombat.Hostility.DEFENSIVE, null
    ),
    BROTHERHOOD(
        "brotherhood_soldier", "bos", List.of("female_1", "female_2", "female_3"), List.of(
            "male_1",
            "male_2",
            "male_3"
        ), NpcCombat.Hostility.GUARD, PowerArmorSets.T60
    ),
    RAIDER(
        "raider", "raider", List.of("female_1", "female_2", "female_3"), List.of(
            "male_1",
            "male_2",
            "male_3"
        ), NpcCombat.Hostility.DEFENSIVE, PowerArmorSets.RAIDER
    );

    private final String id;

    private final String skinFolder;

    private final List<String> femaleSkins;

    private final List<String> maleSkins;

    private final NpcCombat.Hostility hostility;

    private final String powerArmorSet;

    WastelandArchetype(
        String id,
        String skinFolder,
        List<String> femaleSkins,
        List<String> maleSkins,
        NpcCombat.Hostility hostility,
        String powerArmorSet
    ) {
        this.id = id;
        this.skinFolder = skinFolder;
        this.femaleSkins = femaleSkins;
        this.maleSkins = maleSkins;
        this.hostility = hostility;
        this.powerArmorSet = powerArmorSet;
    }

    @Override
    public @NotNull String getSerializedName() {
        return id;
    }

    public Identifier entityId() {
        return AtomicDawn.id(id);
    }

    public Identifier dialogue() {
        return AtomicDawn.id("wasteland_" + id);
    }

    public Identifier skin(boolean female, int index) {
        var list = female ? femaleSkins : maleSkins;
        var name = list.get(Math.floorMod(index, list.size()));
        return AtomicDawn.id("entity/npc/" + skinFolder + "/" + name);
    }

    public Identifier skinTexture(boolean female, int index) {
        var skin = skin(female, index);
        return ADRegistryUtil.id(skin.getNamespace(), "textures/" + skin.getPath() + ".png");
    }

    public int skinCount(boolean female) {
        return female ? femaleSkins.size() : maleSkins.size();
    }

    public NpcCombat.Hostility hostility() {
        return hostility;
    }

    public boolean canWearPowerArmor() {
        return powerArmorSet != null;
    }

    public String powerArmorSet() {
        return powerArmorSet == null ? "" : powerArmorSet;
    }

    public String translationKey() {
        return "entity.atomicdawn." + id;
    }

    public static final List<String> COMMAND_NAMES = List.of("settler", "vault_dweller", "brotherhood", "raider");

    @Nullable
    public static WastelandArchetype byName(String name) {
        var clean = name.toLowerCase(Locale.ROOT);
        if ("bos".equals(clean)) {
            return BROTHERHOOD;
        }
        for (var value : values()) {
            if (value.id.equals(clean) || value.name().toLowerCase(Locale.ROOT).equals(clean)) {
                return value;
            }
        }
        return null;
    }
}
