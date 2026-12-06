package mod.azure.atomicdawn.npc.wasteland;

import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import mod.azure.atomicdawn.helper.ADSerialization;
import mod.azure.atomicdawn.npc.NpcAppearance;
import mod.azure.atomicdawn.npc.NpcBehavior;
import mod.azure.atomicdawn.npc.NpcCombat;
import mod.azure.atomicdawn.npc.NpcCompanion;
import mod.azure.atomicdawn.npc.NpcConfig;
import mod.azure.atomicdawn.npc.NpcEntity;
import mod.azure.atomicdawn.npc.NpcInteraction;
import mod.azure.atomicdawn.npc.NpcStats;
import mod.azure.atomicdawn.registry.ADItems;
import mod.azure.atomicdawn.story.StoryService;

public class WastelandNpcEntity extends NpcEntity {

    private static final EquipmentSlot[] DROP_SLOTS = {
        EquipmentSlot.MAINHAND,
        EquipmentSlot.OFFHAND,
        EquipmentSlot.HEAD,
        EquipmentSlot.CHEST,
        EquipmentSlot.LEGS,
        EquipmentSlot.FEET };

    private static final int FACTION_REFRESH_TICKS = 600;

    private static final int LEADER_GRACE_TICKS = 200;

    private final WastelandArchetype archetype;

    @Nullable
    private Boolean pendingPowerArmor;

    private boolean patrolling;

    @Nullable
    private UUID patrolLeader;

    private float patrolHeading;

    private int leaderMissingTicks;

    @Nullable
    private List<Identifier> factionCache;

    private int factionCacheTick = Integer.MIN_VALUE;

    public WastelandNpcEntity(EntityType<? extends NpcEntity> type, Level level, WastelandArchetype archetype) {
        super(type, level);
        this.archetype = archetype;
        this.xpReward = 6;
    }

    public WastelandArchetype archetype() {
        return archetype;
    }

    @Override
    protected boolean persistentByDefault() {
        return false;
    }

    @Override
    protected void registerExtraGoals() {
        goalSelector.addGoal(4, new WastelandNpcGoals.FollowLeaderGoal(this));
        goalSelector.addGoal(4, new WastelandNpcGoals.PatrolGoal(this));
    }

    @Override
    protected void registerExtraTargets() {
        targetSelector.addGoal(
            4,
            new NearestAttackableTargetGoal<>(
                this,
                NpcEntity.class,
                10,
                true,
                false,
                (target, ignored) -> target instanceof NpcEntity npc && npc.isAlive() && !npc.isDowned()
                    && isFactionEnemy(npc)
            )
        );
    }

    public void setPendingPowerArmor(boolean value) {
        pendingPowerArmor = value;
    }

    public boolean isPatrolling() {
        return patrolling;
    }

    public boolean isPatrolLeader() {
        return patrolling && patrolLeader == null;
    }

    @Nullable
    public UUID patrolLeader() {
        return patrolLeader;
    }

    public void startPatrol(@Nullable UUID leader, float heading) {
        patrolling = true;
        patrolLeader = leader;
        patrolHeading = heading;
        leaderMissingTicks = 0;
    }

    public float patrolHeading() {
        return patrolHeading;
    }

    public void setPatrolHeading(float heading) {
        patrolHeading = Mth.wrapDegrees(heading);
    }

    @Nullable
    public WastelandNpcEntity leaderEntity() {
        if (patrolLeader == null || !(level() instanceof ServerLevel level)) {
            return null;
        }
        return level.getEntity(patrolLeader) instanceof WastelandNpcEntity leader && leader.isAlive() ? leader : null;
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(
        @NotNull ServerLevelAccessor level,
        @NotNull DifficultyInstance difficulty,
        @NotNull EntitySpawnReason reason,
        @Nullable SpawnGroupData data
    ) {
        configure(level.getLevel());
        if (
            reason == EntitySpawnReason.SPAWN_ITEM_USE || reason == EntitySpawnReason.COMMAND
                || reason == EntitySpawnReason.STRUCTURE || reason == EntitySpawnReason.SPAWNER
                || reason == EntitySpawnReason.DISPENSER
        ) {
            setPersistenceRequired();
        }
        return super.finalizeSpawn(level, difficulty, reason, data);
    }

    public void configure(ServerLevel level) {
        var settings = WastelandSettings.of(archetype);
        var female = random.nextBoolean();
        var skinIndex = random.nextInt(Math.max(1, archetype.skinCount(female)));
        var skin = archetype.skin(female, skinIndex);
        var powerArmor = archetype.canWearPowerArmor() && (pendingPowerArmor != null
            ? pendingPowerArmor
            : random.nextDouble() < settings.powerArmorChance());
        pendingPowerArmor = null;
        var data = new CompoundTag();
        var profile = new CompoundTag();
        profile.putString("texture", skin.toString());
        profile.putString("model", female ? "slim" : "wide");
        data.put("profile", profile);
        data.putBoolean("hide_description", true);
        data.putBoolean(NpcAppearance.SLIM_SKIN_KEY, female);
        var appearance = new NpcAppearance(
            NpcAppearance.Kind.ENTITY,
            NpcAppearance.DEFAULT_MODEL,
            data,
            1F,
            Optional.of(archetype.skinTexture(female, skinIndex))
        );
        var health = settings.maxHealth() + (powerArmor ? settings.powerArmorHealthBonus() : 0.0);
        var armor = powerArmor ? settings.powerArmorArmor() : settings.armor();
        var speed = powerArmor ? settings.speed() * 0.9 : settings.speed();
        var config = new NpcConfig(
            archetype.entityId().toString(),
            WastelandNames.roll(archetype, female, random),
            title(powerArmor),
            false,
            appearance,
            new NpcBehavior(
                NpcBehavior.Movement.WANDER,
                settings.wanderRadius(),
                true,
                (float) speed,
                NpcBehavior.NpcPose.STANDING,
                false
            ),
            new NpcStats((float) health, false),
            new NpcInteraction(Optional.of(archetype.dialogue()), ""),
            new NpcCombat(
                archetype.hostility(),
                (float) settings.meleeDamage(),
                (float) armor,
                16F,
                powerArmor ? 28F : 24F,
                (float) settings.aimSpread(),
                (float) settings.damageMultiplier(),
                false,
                60
            ),
            NpcCompanion.DEFAULT,
            WastelandTrades.roll(archetype, settings, random)
        );
        applyConfig(config);
        setHealth(getMaxHealth());
        setPowerArmor(powerArmor ? archetype.powerArmorSet() : "");
        WastelandLoadouts.equip(this, level, archetype, settings, random, powerArmor);
        resetShopUses();
    }

    private String title(boolean powerArmor) {
        return switch (archetype) {
            case SETTLER -> "npc.atomicdawn.title.settler";
            case VAULT_DWELLER -> "npc.atomicdawn.title.vault_dweller";
            case BROTHERHOOD -> powerArmor
                ? "npc.atomicdawn.title.brotherhood_paladin"
                : random.nextInt(5) < 3
                    ? "npc.atomicdawn.title.brotherhood_knight"
                    : "npc.atomicdawn.title.brotherhood_initiate";
            case RAIDER -> powerArmor ? "npc.atomicdawn.title.raider_boss" : "npc.atomicdawn.title.raider";
        };
    }

    public List<Identifier> factions() {
        if (factionCache == null || tickCount - factionCacheTick > FACTION_REFRESH_TICKS) {
            factionCache = List.copyOf(StoryService.factionsOf(this));
            factionCacheTick = tickCount;
        }
        return factionCache;
    }

    public boolean isFactionEnemy(Entity other) {
        if (other == this) {
            return false;
        }
        var mine = factions();
        var theirs = other instanceof WastelandNpcEntity npc ? npc.factions() : StoryService.factionsOf(other);
        if (mine.isEmpty() || theirs.isEmpty()) {
            return false;
        }
        var access = level().registryAccess();
        for (var id : mine) {
            var faction = StoryService.faction(access, id).orElse(null);
            if (faction != null && theirs.stream().anyMatch(faction.enemies()::contains)) {
                return true;
            }
        }
        for (var id : theirs) {
            var faction = StoryService.faction(access, id).orElse(null);
            if (faction != null && mine.stream().anyMatch(faction.enemies()::contains)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected boolean alliedWith(NpcEntity npc) {
        if (npc.hasOwner()) {
            var owner = npc.ownerPlayer();
            return owner == null || !StoryService.hostile(this, owner);
        }
        if (isFactionEnemy(npc)) {
            return false;
        }
        return super.alliedWith(npc);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide() || !patrolling || isDowned()) {
            return;
        }
        if (patrolLeader != null) {
            if (leaderEntity() == null) {
                if (++leaderMissingTicks > LEADER_GRACE_TICKS) {
                    patrolLeader = null;
                    leaderMissingTicks = 0;
                }
            } else {
                leaderMissingTicks = 0;
            }
        }
        if (tickCount % 20 == 0 && talkingPlayer() == null) {
            setHome(blockPosition(), getYRot());
        }
    }

    @Override
    public boolean hurtServer(@NotNull ServerLevel level, @NotNull DamageSource source, float amount) {
        var hurt = super.hurtServer(level, source, amount);
        if (hurt && isAlive() && source.getEntity() instanceof LivingEntity attacker && attacker != this) {
            alert(level, attacker);
        }
        return hurt;
    }

    private void alert(ServerLevel level, LivingEntity attacker) {
        var radius = WastelandSettings.of(archetype).alertRadius();
        if (radius <= 0) {
            return;
        }
        for (
            var other : level.getEntitiesOfClass(
                WastelandNpcEntity.class,
                getBoundingBox().inflate(radius),
                npc -> npc != this && npc.archetype == archetype && npc.isAlive() && npc.getTarget() == null
                    && npc.canFight()
            )
        ) {
            other.setTarget(attacker);
        }
    }

    @Override
    protected void dropEquipment(@NotNull ServerLevel level) {
        var settings = WastelandSettings.of(archetype);
        for (var slot : DROP_SLOTS) {
            var stack = getItemBySlot(slot);
            if (!stack.isEmpty() && random.nextDouble() < settings.equipmentDropChance()) {
                spawnAtLocation(level, stack.copy());
                setItemSlot(slot, ItemStack.EMPTY);
            }
        }
        if (hasPowerArmor() && random.nextDouble() < settings.powerArmorPieceDropChance()) {
            var pieces = WastelandLoadouts.powerArmorPieces(powerArmor());
            if (!pieces.isEmpty()) {
                var piece = new ItemStack(pieces.get(random.nextInt(pieces.size())));
                if (piece.isDamageableItem()) {
                    piece.setDamageValue(
                        Mth.floor(piece.getMaxDamage() * (0.4F + random.nextFloat() * 0.45F))
                    );
                }
                spawnAtLocation(level, piece);
            }
        }
    }

    @Override
    protected void dropCustomDeathLoot(@NotNull ServerLevel level, @NotNull DamageSource source, boolean recentlyHit) {
        var caps = switch (archetype) {
            case SETTLER -> random.nextInt(9);
            case VAULT_DWELLER -> 2 + random.nextInt(9);
            case BROTHERHOOD -> 5 + random.nextInt(11);
            case RAIDER -> 3 + random.nextInt(10);
        };
        if (caps > 0) {
            spawnAtLocation(level, new ItemStack(ADItems.BOTTLE_CAP.get(), caps));
        }
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        if (hasOwner()) {
            return false;
        }
        return !patrolling || distance > 16384.0;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return hasOwner();
    }

    @Override
    protected void addAdditionalSaveData(@NotNull ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("WastelandPatrolling", patrolling);
        output.putFloat("WastelandPatrolHeading", patrolHeading);
        if (patrolLeader != null) {
            ADSerialization.store(output, "WastelandPatrolLeader", UUIDUtil.CODEC, patrolLeader);
        }
    }

    @Override
    protected void readAdditionalSaveData(@NotNull ValueInput input) {
        super.readAdditionalSaveData(input);
        patrolling = ADSerialization.getBoolean(input, "WastelandPatrolling", false);
        patrolHeading = ADSerialization.getFloat(input, "WastelandPatrolHeading", 0F);
        patrolLeader = ADSerialization.read(input, "WastelandPatrolLeader", UUIDUtil.CODEC).orElse(null);
        factionCache = null;
    }
}
