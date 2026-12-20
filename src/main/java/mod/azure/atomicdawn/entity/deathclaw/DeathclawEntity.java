package mod.azure.atomicdawn.entity.deathclaw;

import com.azure.azurecortex.api.navigation.MovementCapability;
import mod.azure.azurelib.hitbox.AzHitboxHolder;
import mod.azure.azurelib.hitbox.AzHitboxSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import java.util.List;
import java.util.UUID;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.entity.deathclaw.ai.DeathclawBrain;
import mod.azure.atomicdawn.helper.ADEntityUtil;
import mod.azure.atomicdawn.helper.ADSerialization;
import mod.azure.atomicdawn.limb.LimbService;
import mod.azure.atomicdawn.lock.LockService;
import mod.azure.atomicdawn.registry.ADDamageTypes;
import mod.azure.atomicdawn.registry.ADSounds;
import mod.azure.atomicdawn.vats.BodyPart;

public class DeathclawEntity extends Monster implements AzHitboxHolder, MovementCapability {

    public static final TagKey<Block> BREAKABLE = TagKey.create(Registries.BLOCK, AtomicDawn.id("deathclaw_breakable"));

    private static final EntityDataAccessor<Integer> DATA_STATE = SynchedEntityData.defineId(
        DeathclawEntity.class,
        EntityDataSerializers.INT
    );

    private static final EntityDataAccessor<Integer> DATA_ACTION = SynchedEntityData.defineId(
        DeathclawEntity.class,
        EntityDataSerializers.INT
    );

    private static final EntityDataAccessor<Integer> DATA_ACTION_ID = SynchedEntityData.defineId(
        DeathclawEntity.class,
        EntityDataSerializers.INT
    );

    private static final EntityDimensions CROUCH_DIMENSIONS = EntityDimensions.scalable(0.75F, 1.9F)
        .withEyeHeight(1.5F);

    @Nullable
    private final DeathclawBrain brain;

    @Nullable
    private BlockPos home;

    private boolean legCrippled;

    private boolean rightLegCrippled;

    private int actionUntil;

    private int nextFlinch;

    private int lastLowClearance = Integer.MIN_VALUE / 2;

    private boolean swipeChained;

    private int staggerTicks;

    private int obstacleCooldown;

    private boolean obstacleLeft;

    private int clientState = -1;

    private int clientActionId;

    public DeathclawEntity(EntityType<? extends DeathclawEntity> type, Level level) {
        super(type, level);
        this.brain = level.isClientSide() ? null : new DeathclawBrain(this);
        this.xpReward = 40;
        setPathfindingMalus(
            PathType.WATER,
            (float) AtomicDawn.CONFIG.server.entities.creatures.deathclaws.behavior.WATER_PATH_PENALTY
        );
    }

    public static AttributeSupplier.Builder createAttributes() {
        var config = AtomicDawn.CONFIG.server.entities.creatures.deathclaws;
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, config.attributes.MAX_HEALTH)
            .add(Attributes.MOVEMENT_SPEED, config.behavior.CHASE_SPEED)
            .add(Attributes.ATTACK_DAMAGE, config.attributes.ATTACK_DAMAGE)
            .add(Attributes.ARMOR, config.attributes.ARMOR)
            .add(Attributes.KNOCKBACK_RESISTANCE, config.attributes.KNOCKBACK_RESISTANCE)
            .add(Attributes.STEP_HEIGHT, 1.5)
            .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    @Override
    public AzHitboxSet getHitboxSet() {
        return DeathclawHitboxes.SET;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.@NotNull Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_STATE, DeathclawState.IDLE.ordinal());
        builder.define(DATA_ACTION, DeathclawAction.NONE.ordinal());
        builder.define(DATA_ACTION_ID, 0);
    }

    @Nullable
    public DeathclawBrain brain() {
        return brain;
    }

    public BlockPos home() {
        return home != null ? home : blockPosition();
    }

    public boolean isLegCrippled() {
        return legCrippled;
    }

    public boolean staggered() {
        return staggerTicks > 0;
    }

    public boolean swipeChained() {
        return swipeChained;
    }

    public void setSwipeChained(boolean value) {
        swipeChained = value;
    }

    public DeathclawAction currentAction() {
        return DeathclawAction.byIndex(entityData.get(DATA_ACTION));
    }

    public void playAction(DeathclawAction action) {
        actionUntil = tickCount + action.duration();
        entityData.set(DATA_ACTION, action.ordinal());
        entityData.set(DATA_ACTION_ID, entityData.get(DATA_ACTION_ID) + 1);
    }

    public double speedModifier(double blocksPerTick) {
        var base = legCrippled
            ? getAttributeValue(Attributes.MOVEMENT_SPEED)
            : getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
        return base <= 0.0 ? 0.0 : blocksPerTick / base;
    }

    public boolean isCrouching() {
        return getPose() == Pose.CROUCHING;
    }

    public double chaseSpeed() {
        var config = AtomicDawn.CONFIG.server.entities.creatures.deathclaws.behavior;
        var speed = legCrippled ? config.CRIPPLED_CHASE_SPEED : config.CHASE_SPEED;
        return speedModifier(isCrouching() ? speed * 0.55 : speed);
    }

    public double patrolSpeed() {
        var config = AtomicDawn.CONFIG.server.entities.creatures.deathclaws.behavior;
        var speed = legCrippled ? Math.min(config.PATROL_SPEED, config.CRIPPLED_CHASE_SPEED) : config.PATROL_SPEED;
        return speedModifier(speed);
    }

    public int swipeCooldown() {
        var config = AtomicDawn.CONFIG.server.entities.creatures.deathclaws.combat;
        return legCrippled ? config.CRIPPLED_SWIPE_COOLDOWN_TICKS : config.SWIPE_COOLDOWN_TICKS;
    }

    public double gapTo(LivingEntity target) {
        var dx = target.getX() - getX();
        var dz = target.getZ() - getZ();
        return Math.sqrt(dx * dx + dz * dz) - (getBbWidth() + target.getBbWidth()) * 0.5;
    }

    public boolean inSwipeRange(@Nullable LivingEntity target, double extra) {
        if (target == null) {
            return false;
        }
        var reach = AtomicDawn.CONFIG.server.entities.creatures.deathclaws.combat.SWIPE_REACH + extra;
        var box = target.getBoundingBox();
        var vertical = box.maxY > getY() - 0.5 && box.minY < getY() + getBbHeight() - 0.5;
        return vertical && gapTo(target) <= reach && hasLineOfSight(target);
    }

    public void faceTarget(LivingEntity target) {
        var yaw = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90F;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        getLookControl().setLookAt(target, 90F, 90F);
    }

    public boolean strike(ServerLevel level, LivingEntity target, float multiplier, double pierceFraction) {
        var damage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * multiplier;
        if (damage <= 0F || !hasLineOfSight(target)) {
            return false;
        }
        var piercing = damage * (float) Math.clamp(pierceFraction, 0.0, 1.0);
        var normal = damage - piercing;
        var hit = false;
        if (normal > 0F) {
            hit = ADEntityUtil.hurt(target, level, damageSources().mobAttack(this), normal);
            target.setInvulnerableTime(0);
        }
        if (piercing > 0F) {
            hit |= ADEntityUtil.hurt(
                target,
                level,
                ADDamageTypes.source(level, ADDamageTypes.CLAW, this),
                piercing
            );
        }
        if (hit) {
            ADEntityUtil.knockback(
                target,
                0.5,
                getX() - target.getX(),
                getZ() - target.getZ(),
                damageSources().mobAttack(this),
                0F
            );
            setLastHurtMob(target);
        }
        return hit;
    }

    public void attackSound() {
        playSound(ADSounds.DEATHCLAW_ATTACK.get(), 1.2F, 0.95F + random.nextFloat() * 0.1F);
    }

    public void lungeSound() {
        playSound(ADSounds.DEATHCLAW_ATTACK.get(), 1.6F, 0.85F + random.nextFloat() * 0.1F);
    }

    public void scrapeSound() {
        playSound(ADSounds.DEATHCLAW_SCRAPE.get(), 1.0F, 0.9F + random.nextFloat() * 0.2F);
    }

    public void growlSound() {
        playSound(ADSounds.DEATHCLAW_AMBIENT.get(), 1.4F, 0.9F + random.nextFloat() * 0.1F);
    }

    public void alertPack(LivingEntity target) {
        var range = AtomicDawn.CONFIG.server.entities.creatures.deathclaws.senses.ALERT_RANGE;
        if (range <= 0.0) {
            return;
        }
        var id = target.getUUID();
        for (
            var other : level().getEntitiesOfClass(
                DeathclawEntity.class,
                getBoundingBox().inflate(range),
                claw -> claw != this && claw.isAlive() && claw.distanceToSqr(this) <= range * range
            )
        ) {
            other.receivePackAlert(id);
        }
    }

    public void receivePackAlert(UUID id) {
        if (brain == null || !(level() instanceof ServerLevel level)) {
            return;
        }
        if (level.getEntity(id) instanceof LivingEntity target && DeathclawBrain.validTarget(this, target)) {
            brain.setTarget(target);
        }
    }

    public boolean canBreakObstacles() {
        if (!AtomicDawn.CONFIG.server.entities.creatures.deathclaws.behavior.BREAK_OBSTACLES) {
            return false;
        }
        return level() instanceof ServerLevel level && EventHooks.canEntityGrief(level, this);
    }

    public void clearObstacles(List<BlockPos> path, int from) {
        if (obstacleCooldown > 0 || !(level() instanceof ServerLevel level)) {
            return;
        }
        var height = Mth.ceil(getBbHeight());
        for (var i = from; i < Math.min(path.size(), from + 3); i++) {
            var node = path.get(i);
            var dx = node.getX() + 0.5 - getX();
            var dz = node.getZ() + 0.5 - getZ();
            if (dx * dx + dz * dz > 2.0 * 2.0) {
                return;
            }
            for (var dy = 0; dy < height; dy++) {
                if (clearObstacle(level, node.above(dy))) {
                    obstacleCleared();
                    return;
                }
            }
        }
    }

    public void checkHeadroom(List<BlockPos> path, int from) {
        for (var i = from; i < Math.min(path.size(), from + 4); i++) {
            var node = path.get(i);
            var dx = node.getX() + 0.5 - getX();
            var dz = node.getZ() + 0.5 - getZ();
            if (dx * dx + dz * dz > 3.0 * 3.0) {
                return;
            }
            if (standingBlocked(Vec3.atBottomCenterOf(node))) {
                lastLowClearance = tickCount;
                return;
            }
        }
    }

    private double stepBand() {
        var step = getAttributeValue(Attributes.STEP_HEIGHT);
        return Math.clamp(step, 0.0, CROUCH_DIMENSIONS.height() - 0.1);
    }

    private AABB clearanceBox(EntityDimensions dimensions, Vec3 center) {
        var full = dimensions.makeBoundingBox(center);
        return new AABB(full.minX, full.minY + stepBand(), full.minZ, full.maxX, full.maxY, full.maxZ);
    }

    private boolean standingBlocked(Vec3 center) {
        var standing = getDefaultDimensions(Pose.STANDING);
        for (var ox = -1; ox <= 1; ox++) {
            for (var oz = -1; oz <= 1; oz++) {
                var box = clearanceBox(standing, center.add(ox * 0.3, 0, oz * 0.3));
                if (level().noCollision(this, box)) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean crouchFits(Vec3 center) {
        return level().noCollision(this, clearanceBox(CROUCH_DIMENSIONS, center));
    }

    private boolean blockedOverhead() {
        if (standingBlocked(position())) {
            return true;
        }
        var motion = getDeltaMovement();
        var direction = new Vec3(motion.x, 0, motion.z);
        if (direction.lengthSqr() < 1.0E-4) {
            return false;
        }
        var ahead = position().add(direction.normalize().scale(0.9));
        return standingBlocked(ahead) && crouchFits(ahead);
    }

    private void updateCrouch() {
        if (!isAlive()) {
            return;
        }
        if (blockedOverhead()) {
            lastLowClearance = tickCount;
        }
        var recent = tickCount - lastLowClearance <= 15;
        if (!isCrouching() && (recent || wedged())) {
            setPose(Pose.CROUCHING);
        } else if (isCrouching() && !recent) {
            var spot = standingSpot(position());
            if (spot != null) {
                if (!spot.equals(position())) {
                    setPos(spot);
                }
                setPose(Pose.STANDING);
            }
        }
    }

    private boolean wedged() {
        return !level().noCollision(this, getBoundingBox().deflate(1.0E-7));
    }

    @Nullable
    private Vec3 standingSpot(Vec3 center) {
        var standing = getDefaultDimensions(Pose.STANDING);
        if (level().noCollision(this, standing.makeBoundingBox(center).deflate(1.0E-7))) {
            return center;
        }
        for (var ox = -1; ox <= 1; ox++) {
            for (var oz = -1; oz <= 1; oz++) {
                if (ox == 0 && oz == 0) {
                    continue;
                }
                var candidate = center.add(ox * 0.3, 0, oz * 0.3);
                if (level().noCollision(this, standing.makeBoundingBox(candidate).deflate(1.0E-7))) {
                    return candidate;
                }
            }
        }
        return null;
    }

    public Vec3 squeezePoint(BlockPos node) {
        var minX = 0.0;
        var maxX = 1.0;
        var minZ = 0.0;
        var maxZ = 1.0;
        var context = CollisionContext.of(this);
        for (var dy = 0; dy < Mth.ceil(CROUCH_DIMENSIONS.height()); dy++) {
            var pos = node.above(dy);
            var shape = level().getBlockState(pos).getCollisionShape(level(), pos, context);
            for (var box : shape.toAabbs()) {
                if (box.maxX - box.minX < 1.0) {
                    if (box.minX <= 1.0E-4) {
                        minX = Math.max(minX, box.maxX);
                    } else if (box.maxX >= 1.0 - 1.0E-4) {
                        maxX = Math.min(maxX, box.minX);
                    }
                }
                if (box.maxZ - box.minZ < 1.0) {
                    if (box.minZ <= 1.0E-4) {
                        minZ = Math.max(minZ, box.maxZ);
                    } else if (box.maxZ >= 1.0 - 1.0E-4) {
                        maxZ = Math.min(maxZ, box.minZ);
                    }
                }
            }
        }
        var x = minX < maxX ? (minX + maxX) * 0.5 : 0.5;
        var z = minZ < maxZ ? (minZ + maxZ) * 0.5 : 0.5;
        return new Vec3(node.getX() + x, node.getY(), node.getZ() + z);
    }

    public boolean hasClearRun(Vec3 to) {
        var from = position();
        if (Math.abs(to.y - from.y) > stepBand()) {
            return false;
        }
        var dx = to.x - from.x;
        var dz = to.z - from.z;
        var steps = Math.max(1, Mth.ceil(Math.sqrt(dx * dx + dz * dz) / 0.5));
        for (var i = 1; i <= steps; i++) {
            var t = (double) i / steps;
            var point = new Vec3(from.x + dx * t, from.y, from.z + dz * t);
            if (isCrouching() ? !crouchFits(point) : standingBlocked(point)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public @NotNull EntityDimensions getDefaultDimensions(@NotNull Pose pose) {
        return pose == Pose.CROUCHING ? CROUCH_DIMENSIONS : super.getDefaultDimensions(pose);
    }

    public void breachTowards(LivingEntity target) {
        if (obstacleCooldown > 0 || tickCount % 4 != 0 || !(level() instanceof ServerLevel level)) {
            return;
        }
        var dx = target.getX() - getX();
        var dz = target.getZ() - getZ();
        var box = getBoundingBox().inflate(2.0, 0.0, 2.0);
        BlockPos best = null;
        var bestDistance = Double.MAX_VALUE;
        for (
            var pos : BlockPos.betweenClosed(
                Mth.floor(box.minX),
                Mth.floor(box.minY),
                Mth.floor(box.minZ),
                Mth.floor(box.maxX),
                Mth.floor(box.maxY - 0.01),
                Mth.floor(box.maxZ)
            )
        ) {
            var ox = pos.getX() + 0.5 - getX();
            var oz = pos.getZ() + 0.5 - getZ();
            if (ox * dx + oz * dz <= 0.0) {
                continue;
            }
            var distance = ox * ox + oz * oz;
            if (distance < bestDistance && obstacle(level, pos, level.getBlockState(pos))) {
                bestDistance = distance;
                best = pos.immutable();
            }
        }
        if (best != null && clearObstacle(level, best)) {
            obstacleCleared();
        }
    }

    private void obstacleCleared() {
        obstacleCooldown = 10;
        obstacleLeft = !obstacleLeft;
        playAction(obstacleLeft ? DeathclawAction.SWIPE_LEFT : DeathclawAction.SWIPE_RIGHT);
        attackSound();
    }

    private boolean obstacle(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.isAir()) {
            return false;
        }
        if (state.is(BlockTags.WOODEN_DOORS) || state.is(BlockTags.FENCE_GATES)) {
            return state.hasProperty(BlockStateProperties.OPEN) && !state.getValue(BlockStateProperties.OPEN)
                && (LockService.find(level, pos).isEmpty() || canBreakObstacles());
        }
        return state.is(BREAKABLE) && canBreakObstacles();
    }

    private boolean clearObstacle(ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        if (state.isAir()) {
            return false;
        }
        if (
            state.is(BlockTags.WOODEN_DOORS) && state.getBlock() instanceof DoorBlock door && !state.getValue(
                BlockStateProperties.OPEN
            )
        ) {
            if (LockService.find(level, pos).isPresent()) {
                return canBreakObstacles() && level.destroyBlock(pos, true, this);
            }
            door.setOpen(this, level, state, pos, true);
            return true;
        }
        if (
            state.is(BlockTags.FENCE_GATES) && state.hasProperty(BlockStateProperties.OPEN) && !state.getValue(
                BlockStateProperties.OPEN
            )
        ) {
            if (LockService.find(level, pos).isPresent()) {
                return canBreakObstacles() && level.destroyBlock(pos, true, this);
            }
            level.setBlock(pos, state.setValue(BlockStateProperties.OPEN, true), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.FENCE_GATE_OPEN, SoundSource.BLOCKS, 1F, 0.9F);
            return true;
        }
        if (state.is(BREAKABLE) && canBreakObstacles()) {
            return level.destroyBlock(pos, true, this);
        }
        return false;
    }

    @Override
    public boolean isPassableSolid(Level level, BlockPos pos, BlockState state) {
        if (state.is(BlockTags.WOODEN_DOORS) || state.is(BlockTags.FENCE_GATES)) {
            return LockService.find(level, pos).isEmpty() || canBreakObstacles();
        }
        return state.is(BREAKABLE) && canBreakObstacles();
    }

    @Override
    public boolean isHazardFluid(Level level, BlockPos pos, FluidState fluid) {
        return fluid.is(Fluids.LAVA);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            clientAnimations();
            return;
        }
        if (obstacleCooldown > 0) {
            obstacleCooldown--;
        }
        if (isAlive() && !legCrippled && LimbService.crippledLegs(this) > 0) {
            cripple();
        }
        if (staggerTicks > 0) {
            staggerTicks--;
            getNavigation().stop();
            var motion = getDeltaMovement();
            setDeltaMovement(0, motion.y, 0);
        }
        if (brain != null && isAlive() && !isNoAi()) {
            brain.tick();
            updateCrouch();
            var target = brain.target();
            if (getTarget() != target) {
                setTarget(target);
            }
        }
        updateState();
    }

    private void cripple() {
        legCrippled = true;
        rightLegCrippled = LimbService.crippled(this, BodyPart.RIGHT_LEG)
            && !LimbService.crippled(this, BodyPart.LEFT_LEG);
        swipeChained = false;
        staggerTicks = 10;
        getNavigation().stop();
        playAction(rightLegCrippled ? DeathclawAction.STAGGER_LEG_RIGHT : DeathclawAction.STAGGER_LEG);
        playSound(ADSounds.DEATHCLAW_HURT.get(), 1.4F, 0.8F);
    }

    private void flinch(DamageSource source) {
        if (staggerTicks > 0 || tickCount < actionUntil || tickCount < nextFlinch) {
            return;
        }
        nextFlinch = tickCount + 20;
        var from = source.getSourcePosition();
        if (from == null) {
            playAction(DeathclawAction.HURT);
            return;
        }
        var yaw = getYRot() * Mth.DEG_TO_RAD;
        var dx = from.x - getX();
        var dz = from.z - getZ();
        var side = dx * Mth.cos(yaw) + dz * Mth.sin(yaw);
        var forward = -dx * Mth.sin(yaw) + dz * Mth.cos(yaw);
        if (Math.abs(side) <= Math.abs(forward)) {
            playAction(DeathclawAction.HURT);
        } else {
            playAction(side > 0 ? DeathclawAction.HURT_LEFT : DeathclawAction.HURT_RIGHT);
        }
    }

    private void updateState() {
        DeathclawState state;
        if (!isAlive()) {
            state = DeathclawState.DEAD;
        } else {
            var dx = getX() - xo;
            var dz = getZ() - zo;
            var moving = dx * dx + dz * dz > 0.012 * 0.012 || !onGround();
            if (isCrouching()) {
                state = moving ? DeathclawState.CROUCH_WALK : DeathclawState.CROUCH_IDLE;
            } else if (!moving) {
                state = DeathclawState.IDLE;
            } else if (legCrippled) {
                state = rightLegCrippled ? DeathclawState.LIMP_RIGHT : DeathclawState.LIMP;
            } else {
                state = brain != null && brain.target() != null ? DeathclawState.RUN : DeathclawState.WALK;
            }
        }
        if (state.ordinal() != entityData.get(DATA_STATE)) {
            entityData.set(DATA_STATE, state.ordinal());
        }
    }

    private void clientAnimations() {
        int state = entityData.get(DATA_STATE);
        if (state != clientState) {
            clientState = state;
            DeathclawAnimations.state(this, DeathclawState.byIndex(state));
        }
        var actionId = entityData.get(DATA_ACTION_ID);
        if (actionId != clientActionId) {
            clientActionId = actionId;
            DeathclawAnimations.action(this, DeathclawAction.byIndex(entityData.get(DATA_ACTION)));
        }
    }

    @Override
    public boolean hurtServer(@NotNull ServerLevel level, @NotNull DamageSource source, float amount) {
        if (source.getEntity() instanceof DeathclawEntity) {
            return false;
        }
        var hurt = super.hurtServer(level, source, amount);
        if (hurt && isAlive()) {
            flinch(source);
        }
        if (
            hurt && isAlive() && brain != null && source.getEntity() instanceof LivingEntity attacker
                && DeathclawBrain.validTarget(this, attacker)
        ) {
            var fresh = brain.target() == null;
            brain.setTarget(attacker);
            if (fresh) {
                alertPack(attacker);
            }
        }
        return hurt;
    }

    @Override
    public boolean doHurtTarget(@NotNull ServerLevel level, @NotNull Entity target) {
        if (target instanceof LivingEntity living) {
            return strike(
                level,
                living,
                1F,
                AtomicDawn.CONFIG.server.entities.creatures.deathclaws.combat.ARMOR_PIERCE_FRACTION
            );
        }
        return super.doHurtTarget(level, target);
    }

    @Override
    public void die(@NotNull DamageSource source) {
        super.die(source);
        staggerTicks = 0;
        playAction(DeathclawAction.NONE);
        updateState();
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(
        @NotNull ServerLevelAccessor level,
        @NotNull DifficultyInstance difficulty,
        @NotNull EntitySpawnReason reason,
        @Nullable SpawnGroupData data
    ) {
        home = blockPosition();
        return super.finalizeSpawn(level, difficulty, reason, data);
    }

    @Override
    protected void addAdditionalSaveData(@NotNull ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("LegCrippled", legCrippled);
        output.putBoolean("RightLegCrippled", rightLegCrippled);
        if (home != null) {
            output.putBoolean("HasHome", true);
            output.putInt("HomeX", home.getX());
            output.putInt("HomeY", home.getY());
            output.putInt("HomeZ", home.getZ());
        }
    }

    @Override
    protected void readAdditionalSaveData(@NotNull ValueInput input) {
        super.readAdditionalSaveData(input);
        legCrippled = ADSerialization.getBoolean(input, "LegCrippled", false);
        rightLegCrippled = ADSerialization.getBoolean(input, "RightLegCrippled", false);
        home = ADSerialization.getBoolean(input, "HasHome", false)
            ? new BlockPos(
                ADSerialization.getInt(input, "HomeX", 0),
                ADSerialization.getInt(input, "HomeY", 0),
                ADSerialization.getInt(input, "HomeZ", 0)
            )
            : null;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return ADSounds.DEATHCLAW_AMBIENT.get();
    }

    @Override
    protected @NotNull SoundEvent getHurtSound(@NotNull DamageSource source) {
        return ADSounds.DEATHCLAW_HURT.get();
    }

    @Override
    protected @NotNull SoundEvent getDeathSound() {
        return ADSounds.DEATHCLAW_DEATH.get();
    }

    @Override
    protected void playStepSound(@NonNull BlockPos pos, @NonNull BlockState blockState) {
        playSound(ADSounds.DEATHCLAW_STEP.get(), 0.5F, 0.9F + random.nextFloat() * 0.2F);
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * 0.85F;
    }

    @Override
    public int getMaxHeadYRot() {
        return 60;
    }
}
