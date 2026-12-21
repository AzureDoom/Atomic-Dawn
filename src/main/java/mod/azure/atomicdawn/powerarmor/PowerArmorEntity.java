package mod.azure.atomicdawn.powerarmor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.WalkAnimationState;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.armor.upgrade.ArmorEvents;
import mod.azure.atomicdawn.helper.ADEntityUtil;
import mod.azure.atomicdawn.helper.ADSerialization;
import mod.azure.atomicdawn.network.ADNetwork;
import mod.azure.atomicdawn.network.PowerArmorLandingPayload;
import mod.azure.atomicdawn.perks.PerkHooks;
import mod.azure.atomicdawn.powerarmor.upgrade.PowerArmorBonuses;
import mod.azure.atomicdawn.powerarmor.upgrade.PowerArmorEffectType;
import mod.azure.atomicdawn.powerarmor.upgrade.PowerArmorUpgradeEvents;
import mod.azure.atomicdawn.registry.ADDamageTypes;
import mod.azure.atomicdawn.registry.ADSounds;
import mod.azure.atomicdawn.util.PlayerItems;
import mod.azure.atomicdawn.weapon.action.VatsActions;
import mod.azure.atomicdawn.weapon.legendary.FourthStarEquipment;

@SuppressWarnings("unused")
public class PowerArmorEntity extends LivingEntity {

    public static final int CORE_SLOT = PowerArmorSlot.COUNT;

    public static final int SLOT_COUNT = PowerArmorSlot.COUNT + 1;

    public static final float MODEL_SCALE = 1.10F;

    public static final float RIDER_FOOT_OFFSET = 0.14F + 3F / 16F;

    public static final float WALK_SPEED = 0.11F;

    public static final double JUMP_VELOCITY = 0.42;

    public static final int JET_PACK_AP_DELAY = 6;

    private static final List<EntityDataAccessor<ItemStack>> ITEMS = new ArrayList<>();

    static {
        for (var i = 0; i < SLOT_COUNT; i++) {
            ITEMS.add(SynchedEntityData.defineId(PowerArmorEntity.class, EntityDataSerializers.ITEM_STACK));
        }
    }

    private static final EntityDataAccessor<Float> DOCK_YAW = SynchedEntityData.defineId(
        PowerArmorEntity.class,
        EntityDataSerializers.FLOAT
    );

    private static final EntityDataAccessor<Boolean> DOCKED = SynchedEntityData.defineId(
        PowerArmorEntity.class,
        EntityDataSerializers.BOOLEAN
    );

    private static final EntityDataAccessor<Float> DRAIN_RATE = SynchedEntityData.defineId(
        PowerArmorEntity.class,
        EntityDataSerializers.FLOAT
    );

    private static final EntityDataAccessor<Boolean> FLYING = SynchedEntityData.defineId(
        PowerArmorEntity.class,
        EntityDataSerializers.BOOLEAN
    );

    private static final EntityDataAccessor<Integer> TRANSITION = SynchedEntityData.defineId(
        PowerArmorEntity.class,
        EntityDataSerializers.INT
    );

    private static final EntityDataAccessor<Integer> FRAME_PAINT = SynchedEntityData.defineId(
        PowerArmorEntity.class,
        EntityDataSerializers.INT
    );

    private static final EntityDataAccessor<Integer> PUNCH = SynchedEntityData.defineId(
        PowerArmorEntity.class,
        EntityDataSerializers.INT
    );

    private static final EntityDataAccessor<Boolean> JETPACK_ACTIVE =
        SynchedEntityData.defineId(
            PowerArmorEntity.class,
            EntityDataSerializers.BOOLEAN
        );

    public static final float FLY_SPEED_MULTIPLIER = 2.5F;

    public static final int NO_CORE_INTERVAL = 40;

    public static final int NO_CORE_STEP_IN_DELAY = 15;

    public static final int LOW_CORE_INTERVAL = 100;

    public static final float LOW_CORE_FRACTION = 0.24F;

    public static final float SNEAK_SPEED_MULTIPLIER = 0.35F;

    public static final float SPRINT_SPEED_MULTIPLIER = 1.5F;

    private static final EntityDimensions CROUCH_DIMENSIONS = EntityDimensions.scalable(0.78F, 1.9F)
        .withEyeHeight(1.7F);

    public static final double FLY_VERTICAL_SPEED = 0.3;

    @Nullable
    private BlockPos stationPos;

    private float drainBuffer;

    private float drainWindow;

    private float rechargeBuffer;

    private int landingTicks;

    private int transitionTicks;

    private int transitionAge;

    private double lastX;

    private double lastZ;

    private double lastY;

    private boolean lastOnGround = true;

    private boolean quietDismount;

    private int noCoreCooldown;

    private int lowCoreTicks;

    private boolean warnedEmpty;

    private int jetPackTicks;

    private static final int STATE_EMPTY = 0;

    private static final int STATE_IDLE = 1;

    private static final int STATE_WALK = 2;

    private static final int STATE_AIR = 3;

    private static final int STATE_RUN = 4;

    private static final int STATE_CROUCH_IDLE = 5;

    private static final int STATE_CROUCH_WALK = 6;

    private static final int STATE_PUNCH = 7;

    public static final int PUNCH_IMPACT_TICK = 14;

    public static final int PUNCH_ANIMATION_TICKS = 33;

    private static final int PUNCH_BRACE_TICKS = 20;

    private static final float PUNCH_MOVE_MULTIPLIER = 0.35F;

    private static final int PUNCH_STAGGER_TICKS = 15;

    private static final float PUNCH_SHAKE = 0.35F;

    private static final int PUNCH_SHAKE_TICKS = 8;

    private int punchStartTick = -1;

    private boolean punchQueued;

    private static final int AIR_DELAY = 3;

    private static final double JUMP_RISE = 0.12;

    private static final double STEP_DOWN_PROBE = 1.1;

    private static final int SOFT_LAND_TICKS = 11;

    private int animationState = -1;

    private int airTicks;

    private int softLandTicks;

    private int seenTransition = -1;

    private int transitionStartTick;

    private final Container container = new ArmorContainer();

    private final WalkAnimationState riderWalk = new WalkAnimationState();

    private static boolean forwarding;

    public static boolean isForwarding() {
        return forwarding;
    }

    private boolean preview;

    public PowerArmorEntity(EntityType<? extends LivingEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return LivingEntity.createLivingAttributes()
            .add(Attributes.MAX_HEALTH, 100.0)
            .add(Attributes.MOVEMENT_SPEED, 0.11)
            .add(Attributes.STEP_HEIGHT, 1.0)
            .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
            .add(Attributes.ARMOR, 0.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.@NotNull Builder builder) {
        super.defineSynchedData(builder);
        for (var accessor : ITEMS) {
            builder.define(accessor, ItemStack.EMPTY);
        }
        builder.define(DOCKED, false);
        builder.define(DOCK_YAW, 0F);
        builder.define(DRAIN_RATE, 0F);
        builder.define(FLYING, false);
        builder.define(TRANSITION, PowerArmorTransition.NONE.ordinal());
        builder.define(FRAME_PAINT, PowerArmorPaint.NONE);
        builder.define(JETPACK_ACTIVE, false);
        builder.define(PUNCH, 0);
    }

    @Override
    public void onSyncedDataUpdated(@NotNull EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (PUNCH.equals(accessor) && level().isClientSide() && tickCount > 0) {
            punchStartTick = tickCount;
            punchQueued = true;
        }
    }

    private int punchElapsed() {
        return punchStartTick < 0 ? -1 : tickCount - punchStartTick;
    }

    public boolean isPunching() {
        var elapsed = punchElapsed();
        return elapsed >= 0 && elapsed < PUNCH_ANIMATION_TICKS;
    }

    public float punchSeconds(float partialTick) {
        return isPunching() ? (punchElapsed() + partialTick) / 20F : -1F;
    }

    private boolean isPunchBraced() {
        var elapsed = punchElapsed();
        return elapsed >= 0 && elapsed < PUNCH_BRACE_TICKS;
    }

    public boolean canPunch() {
        var elapsed = punchElapsed();
        return canMove() && getPose() != Pose.CROUCHING && (elapsed < 0
            || elapsed >= AtomicDawn.CONFIG.common.equipment.powerArmor.punch.POWER_ARMOR_PUNCH_COOLDOWN);
    }

    public boolean punch(ServerPlayer pilot) {
        if (
            getControllingPassenger() != pilot || pilot.isSpectator() || !pilot.getMainHandItem().isEmpty()
                || !canPunch()
        ) {
            return false;
        }
        punchStartTick = tickCount;
        entityData.set(PUNCH, entityData.get(PUNCH) + 1);
        playSound(ADSounds.POWER_ARMOR_STEP.get(), 0.9F, 0.55F);
        return true;
    }

    private void tickPunch() {
        if (punchStartTick < 0) {
            return;
        }
        if (getControllingPassenger() == null || isLocked() || isDocked()) {
            punchStartTick = -1;
            return;
        }
        if (punchElapsed() == PUNCH_IMPACT_TICK) {
            strikePunch();
        }
    }

    private void strikePunch() {
        if (
            !(level() instanceof ServerLevel level) || !(getControllingPassenger() instanceof ServerPlayer pilot)
                || !pilot.getMainHandItem().isEmpty()
        ) {
            return;
        }
        var config = AtomicDawn.CONFIG.common.equipment.powerArmor.punch;
        var eye = pilot.getEyePosition();
        var maxEnd = eye.add(pilot.getViewVector(1F).scale(config.POWER_ARMOR_PUNCH_REACH));
        var blockHit = level.clip(
            new ClipContext(eye, maxEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, pilot)
        );
        var end = blockHit.getType() == HitResult.Type.MISS ? maxEnd : blockHit.getLocation();
        var hit = ProjectileUtil.getEntityHitResult(
            pilot,
            eye,
            end,
            pilot.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1.0),
            target -> target != pilot && target != this && target instanceof LivingEntity && target.isPickable()
                && !target.isSpectator(),
            eye.distanceToSqr(end)
        );
        if (hit == null || !(hit.getEntity() instanceof LivingEntity target)) {
            level.playSound(
                null,
                getX(),
                getEyeY(),
                getZ(),
                SoundEvents.PLAYER_ATTACK_NODAMAGE,
                SoundSource.PLAYERS,
                1F,
                0.6F
            );
            return;
        }
        var source = level.damageSources().playerAttack(pilot);
        var damage = (float) (config.POWER_ARMOR_PUNCH_DAMAGE + Math.max(
            0.0,
            pilot.getAttributeValue(Attributes.ATTACK_DAMAGE) - 1.0
        ));
        if (!ADEntityUtil.hurt(target, level, source, damage)) {
            level.playSound(
                null,
                target.getX(),
                target.getY(),
                target.getZ(),
                SoundEvents.PLAYER_ATTACK_WEAK,
                SoundSource.PLAYERS,
                1F,
                0.7F
            );
            return;
        }
        var yaw = pilot.getYRot() * Mth.DEG_TO_RAD;
        ADEntityUtil.knockback(
            target,
            config.POWER_ARMOR_PUNCH_KNOCKBACK,
            Mth.sin(yaw),
            -Mth.cos(yaw),
            source,
            0F
        );
        if (target.isAlive()) {
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, PUNCH_STAGGER_TICKS, 1), pilot);
        }
        var impact = hit.getLocation();
        level.playSound(
            null,
            impact.x,
            impact.y,
            impact.z,
            SoundEvents.IRON_GOLEM_ATTACK,
            SoundSource.PLAYERS,
            1.2F,
            0.7F + random.nextFloat() * 0.1F
        );
        level.playSound(
            null,
            impact.x,
            impact.y,
            impact.z,
            SoundEvents.PLAYER_ATTACK_STRONG,
            SoundSource.PLAYERS,
            1F,
            0.75F
        );
        if (AtomicDawn.CONFIG.common.combat.weapons.IMPACT_PARTICLES) {
            level.sendParticles(ParticleTypes.CRIT, impact.x, impact.y, impact.z, 12, 0.25, 0.25, 0.25, 0.3);
            level.sendParticles(ParticleTypes.POOF, impact.x, impact.y, impact.z, 4, 0.15, 0.15, 0.15, 0.02);
        }
        ADNetwork.sendTo(pilot, new PowerArmorLandingPayload(PUNCH_SHAKE, PUNCH_SHAKE_TICKS));
    }

    public PowerArmorTransition transition() {
        return PowerArmorTransition.byIndex(entityData.get(TRANSITION));
    }

    public boolean isTransitioning() {
        return transition() != PowerArmorTransition.NONE;
    }

    public float transitionSeconds(float partialTick) {
        return (tickCount - transitionStartTick + partialTick) / 20F;
    }

    public boolean isLocked() {
        return transitionTicks > 0 || isTransitioning();
    }

    public int framePaint() {
        return entityData.get(FRAME_PAINT);
    }

    public void setFramePaint(int color) {
        entityData.set(FRAME_PAINT, color == PowerArmorPaint.NONE ? PowerArmorPaint.NONE : color & 0xFFFFFF);
    }

    public boolean isJetpackActive() {
        return entityData.get(JETPACK_ACTIVE);
    }

    private void setJetpackActive(boolean active) {
        if (isJetpackActive() != active) {
            entityData.set(JETPACK_ACTIVE, active);
        }
    }

    private void startTransition(PowerArmorTransition transition) {
        entityData.set(TRANSITION, transition.ordinal());
        transitionTicks = transition.duration();
        transitionAge = 0;
    }

    private void endTransition() {
        entityData.set(TRANSITION, PowerArmorTransition.NONE.ordinal());
        transitionTicks = 0;
        transitionAge = 0;
    }

    private void tickTransition() {
        if (transitionTicks <= 0) {
            return;
        }
        transitionAge++;
        var transition = transition();
        switch (transition) {
            case ENTERING -> {
                if (getControllingPassenger() == null) {
                    endTransition();
                    return;
                }
                if (transitionAge == PowerArmorTransition.ENTER_SOUND_TICK) {
                    playSound(ADSounds.POWER_ARMOR_ENTER.get(), 1F, 1F);
                } else if (transitionAge == PowerArmorTransition.STEP_IN_SOUND_TICK) {
                    playSound(ADSounds.POWER_ARMOR_STEP_IN.get(), 1F, 1F);
                }
            }
            case EXITING -> {
                if (transitionAge == PowerArmorTransition.EXIT_DISMOUNT_TICK) {
                    releasePilot();
                }
            }
            case CORE_INSERT -> {
                if (transitionAge == PowerArmorTransition.CORE_SOUND_TICK) {
                    playSound(ADSounds.POWER_ARMOR_CORE.get(), 1F, 1F);
                }
            }
            default -> {}
        }
        transitionTicks--;
        if (transitionTicks <= 0) {
            if (transition == PowerArmorTransition.ENTERING) {
                noCoreCooldown = NO_CORE_STEP_IN_DELAY;
            }
            endTransition();
        }
    }

    private void releasePilot() {
        var pilot = getControllingPassenger();
        if (pilot == null) {
            return;
        }
        quietDismount = true;
        exitRequested = true;
        try {
            pilot.stopRiding();
        } finally {
            exitRequested = false;
        }
        if (pilot.isPassenger()) {
            quietDismount = false;
        }
    }

    public ItemStack getSlotItem(int slot) {
        return entityData.get(ITEMS.get(slot));
    }

    public ItemStack getPiece(PowerArmorSlot slot) {
        return getSlotItem(slot.ordinal());
    }

    public ItemStack getCore() {
        return getSlotItem(CORE_SLOT);
    }

    public void setSlotItem(int slot, ItemStack stack) {
        entityData.set(ITEMS.get(slot), stack.copy());
    }

    public Container container() {
        return container;
    }

    public boolean isDocked() {
        return entityData.get(DOCKED);
    }

    @Nullable
    public BlockPos stationPos() {
        return stationPos;
    }

    public float drainPerSecond() {
        return entityData.get(DRAIN_RATE);
    }

    public boolean isFunctioning() {
        return PowerCoreItem.charge(getCore()) > 0;
    }

    public boolean canMove() {
        return isFunctioning() && landingTicks <= 0 && !isLocked() && !isDocked();
    }

    private boolean exitRequested;

    public boolean isExitRequested() {
        return exitRequested;
    }

    public void exit(Player pilot) {
        if (!hasPassenger(pilot) || transitionTicks > 0 || level().isClientSide()) {
            return;
        }
        entityData.set(FLYING, false);
        pilot.setInvisible(pilot.hasEffect(MobEffects.INVISIBILITY));
        startTransition(PowerArmorTransition.EXITING);
        playSound(ADSounds.POWER_ARMOR_OPENING_HISS.get(), 1F, 1F);
        playSound(ADSounds.POWER_ARMOR_EXIT.get(), 1F, 1F);
    }

    public boolean isFlying() {
        return entityData.get(FLYING);
    }

    public boolean canFly() {
        return getControllingPassenger() instanceof Player player && player.mayFly() && !isDocked();
    }

    public void setFlying(boolean flying) {
        var value = flying && canFly();
        if (value != isFlying()) {
            entityData.set(FLYING, value);
        }
        if (value) {
            resetFallDistance();
        }
    }

    public boolean canSteer() {
        return canMove() || (isFlying() && !isLocked() && !isDocked());
    }

    @Override
    protected double getEffectiveGravity() {
        return isFlying() ? 0.0 : super.getEffectiveGravity();
    }

    public boolean hasAllPieces() {
        for (var slot : PowerArmorSlot.all()) {
            if (getPiece(slot).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public WalkAnimationState riderWalk() {
        return riderWalk;
    }

    public int landingTicks() {
        return landingTicks;
    }

    public static boolean accepts(int slot, ItemStack stack) {
        if (stack.isEmpty()) {
            return true;
        }
        if (slot == CORE_SLOT) {
            return stack.getItem() instanceof PowerCoreItem;
        }
        return stack.getItem() instanceof PowerArmorPieceItem piece && piece.slot().ordinal() == slot;
    }

    public void dock(BlockPos station, Vec3 position, Direction facing) {
        stationPos = station.immutable();
        entityData.set(DOCKED, true);
        ejectPassengers();
        setPos(position);
        entityData.set(DOCK_YAW, facing.toYRot());
        holdDockYaw();
        setDeltaMovement(Vec3.ZERO);
    }

    private void holdDockYaw() {
        var yaw = entityData.get(DOCK_YAW);
        setYRot(yaw);
        yRotO = yaw;
        setXRot(0F);
        xRotO = 0F;
        yBodyRot = yaw;
        yBodyRotO = yaw;
        yHeadRot = yaw;
        yHeadRotO = yaw;
    }

    public void undock() {
        stationPos = null;
        entityData.set(DOCKED, false);
    }

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player player ? player : null;
    }

    @Override
    protected void tickRidden(@NotNull Player player, @NotNull Vec3 travelVector) {
        super.tickRidden(player, travelVector);
        if (canSteer()) {
            setRot(player.getYRot(), 0F);
            yRotO = getYRot();
            yBodyRot = getYRot();
            yHeadRot = getYRot();
        }
    }

    @Override
    protected @NotNull Vec3 getRiddenInput(@NotNull Player player, @NotNull Vec3 travelVector) {
        if (!canSteer()) {
            return Vec3.ZERO;
        }
        if (!onGround() && isJetpackActive()) {
            return Vec3.ZERO;
        }
        var strafe = player.xxa * 0.6F;
        var forward = player.zza;
        if (forward < 0F) {
            forward *= 0.5F;
        }
        return new Vec3(strafe, 0, forward);
    }

    @Override
    public @NotNull EntityDimensions getDefaultDimensions(@NotNull Pose pose) {
        return pose == Pose.CROUCHING ? CROUCH_DIMENSIONS : super.getDefaultDimensions(pose);
    }

    private boolean riderForwardDown;

    private boolean riderSprintLatched;

    private int riderSprintWindow;

    private Player riderSprintPilot;

    public void updateRiderMovement(boolean crouch, boolean forward, boolean sprintKey) {
        var pilot = getControllingPassenger() instanceof Player player ? player : null;
        if (pilot != riderSprintPilot) {
            riderSprintPilot = pilot;
            riderForwardDown = false;
            riderSprintLatched = false;
            riderSprintWindow = 0;
        }
        if (riderSprintWindow > 0) {
            riderSprintWindow--;
        }
        if (pilot == null || crouch || !canMove() || isFlying() || isTransitioning()) {
            riderSprintWindow = 0;
            riderSprintLatched = false;
        } else if (forward && !riderForwardDown) {
            riderSprintLatched = riderSprintWindow > 0;
            riderSprintWindow = riderSprintLatched ? 0 : 7;
        }
        if (!forward) {
            riderSprintLatched = false;
        } else if (sprintKey && !crouch && canMove() && !isFlying() && !isTransitioning()) {
            riderSprintLatched = true;
        }
        riderForwardDown = forward;
        var sprint = forward && riderSprintLatched;
        var wantsCrouch = crouch && getControllingPassenger() != null && !isFlying() && !isTransitioning();
        if (wantsCrouch) {
            setPose(Pose.CROUCHING);
        } else if (
            getPose() == Pose.CROUCHING && level().noCollision(
                this,
                getDefaultDimensions(Pose.STANDING).makeBoundingBox(position())
            )
        ) {
            setPose(Pose.STANDING);
        }
        setSprinting(sprint && canMove() && !isFlying() && getPose() != Pose.CROUCHING);
    }

    @Override
    protected float getRiddenSpeed(@NotNull Player player) {
        var speed = (float) (WALK_SPEED * AtomicDawn.CONFIG.common.equipment.powerArmor.movement.POWER_ARMOR_SPEED)
            * PowerArmorUpgradeEvents.speedMultiplier(player, this);
        if (isPunchBraced()) {
            speed *= PUNCH_MOVE_MULTIPLIER;
        }
        if (isFlying()) {
            return speed * FLY_SPEED_MULTIPLIER;
        }
        return getPose() == Pose.CROUCHING
            ? speed * SNEAK_SPEED_MULTIPLIER
            : isSprinting() && riderForwardDown ? speed * SPRINT_SPEED_MULTIPLIER : speed;
    }

    public boolean isPreview() {
        return preview;
    }

    public void setPreview(boolean preview) {
        this.preview = preview;
    }

    @Override
    public boolean isPickable() {
        return !preview && getPassengers().isEmpty() && super.isPickable();
    }

    @Override
    protected void positionRider(@NotNull Entity passenger, @NotNull MoveFunction callback) {
        super.positionRider(passenger, callback);
        if (passenger instanceof LivingEntity rider) {
            rider.setYBodyRot(getYRot());
        }
    }

    @Override
    protected @NotNull Vec3 getPassengerAttachmentPoint(
        @NotNull Entity entity,
        @NotNull EntityDimensions dimensions,
        float scale
    ) {
        return new Vec3(0, RIDER_FOOT_OFFSET + entity.getVehicleAttachmentPoint(this).y, 0);
    }

    @Override
    public boolean shouldRiderSit() {
        return false;
    }

    @Override
    public @NotNull Vec3 getDismountLocationForPassenger(@NotNull LivingEntity passenger) {
        var behind = Vec3.directionFromRotation(0F, getYRot()).scale(-1.3 * MODEL_SCALE);
        var target = position().add(behind.x, 0, behind.z);
        var box = passenger.getBoundingBox().move(target.subtract(passenger.position()));
        return level().noCollision(passenger, box) ? target : super.getDismountLocationForPassenger(passenger);
    }

    @Override
    protected void removePassenger(@NotNull Entity passenger) {
        super.removePassenger(passenger);
        if (!level().isClientSide()) {
            entityData.set(FLYING, false);

            setInvisible(false);
        }
        if (passenger instanceof Player player && !level().isClientSide()) {
            player.setInvisible(player.hasEffect(MobEffects.INVISIBILITY));
            if (transition() == PowerArmorTransition.ENTERING) {
                endTransition();
            }
            if (quietDismount) {
                quietDismount = false;
            } else {
                playExitEffects();
            }
        }
    }

    @Override
    protected boolean canAddPassenger(@NotNull Entity passenger) {
        return getPassengers().isEmpty() && passenger instanceof Player;
    }

    @Override
    public @NotNull InteractionResult interact(
        @NotNull Player player,
        @NotNull InteractionHand hand,
        @NotNull Vec3 location
    ) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }

        if (level().isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        if (transitionTicks > 0) {
            return InteractionResult.PASS;
        }

        var held = player.getItemInHand(hand);

        if (held.getItem() instanceof PowerCoreItem && getCore().isEmpty()) {
            setSlotItem(CORE_SLOT, held.copyWithCount(1));
            held.consume(1, player);
            startTransition(PowerArmorTransition.CORE_INSERT);
            return InteractionResult.SUCCESS_SERVER;
        }

        if (player.isSecondaryUseActive()) {
            if (isDocked() && stationPos != null && player instanceof ServerPlayer serverPlayer) {
                PowerArmorStationBlock.openMenu(serverPlayer, this);
                return InteractionResult.SUCCESS_SERVER;
            }

            if (getPassengers().isEmpty() && !isDocked()) {
                if (player instanceof ServerPlayer serverPlayer) {
                    PlayerItems.give(serverPlayer, PowerArmorChassisItem.fromEntity(this));
                }

                discard();
                return InteractionResult.SUCCESS_SERVER;
            }

            return InteractionResult.PASS;
        }

        if (getPassengers().isEmpty()) {
            if (hasBoundArmor(player)) {
                player.sendSystemMessage(Component.translatable("power_armor.atomicdawn.bound_armor"));
                return InteractionResult.FAIL;
            }
            if (enter(player)) {
                return InteractionResult.SUCCESS_SERVER;
            }
        }

        return InteractionResult.PASS;
    }

    public boolean enter(Player player) {
        if (!getPassengers().isEmpty() || transitionTicks > 0) {
            return false;
        }
        if (isDocked()) {
            undock();
        }
        if (!player.startRiding(this)) {
            return false;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            unequipArmor(serverPlayer);
            serverPlayer.sendSystemMessage(
                Component.translatable(
                    "power_armor.atomicdawn.exit_hint",
                    Component.keybind("key.atomicdawn.exit_power_armor")
                ),
                true
            );
        }
        startTransition(PowerArmorTransition.ENTERING);
        playSound(ADSounds.POWER_ARMOR_OPENING_HISS.get(), 1F, 1F);
        noCoreCooldown = 0;
        lowCoreTicks = 0;
        return true;
    }

    public void prepareQuietDismount() {
        quietDismount = true;
    }

    public void playExitEffects() {
        if (level().isClientSide() || transitionTicks > 0) {
            return;
        }
        startTransition(PowerArmorTransition.EXITING);
        playSound(ADSounds.POWER_ARMOR_OPENING_HISS.get(), 1F, 1F);
        playSound(ADSounds.POWER_ARMOR_EXIT.get(), 1F, 1F);
    }

    @Override
    public void kill(@NotNull ServerLevel level) {}

    public static final EquipmentSlot[] PILOT_ARMOR_SLOTS = {
        EquipmentSlot.HEAD,
        EquipmentSlot.CHEST,
        EquipmentSlot.LEGS,
        EquipmentSlot.FEET };

    public static boolean hasBoundArmor(Player player) {
        if (player.isCreative()) {
            return false;
        }
        for (var slot : PILOT_ARMOR_SLOTS) {
            if (EnchantmentHelper.has(player.getItemBySlot(slot), EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE)) {
                return true;
            }
        }
        return false;
    }

    public static void unequipArmor(ServerPlayer player) {
        ArmorEvents.onPowerArmorStow(player, player.getItemBySlot(EquipmentSlot.CHEST));
        for (var slot : PILOT_ARMOR_SLOTS) {
            var worn = player.getItemBySlot(slot);
            if (worn.isEmpty()) {
                continue;
            }
            player.setItemSlot(slot, ItemStack.EMPTY);
            PlayerItems.give(player, worn);
        }
    }

    @Override
    public void tick() {
        if (!level().isClientSide()) {
            if (getControllingPassenger() instanceof ServerPlayer player) {
                var input = player.getLastClientInput();
                updateRiderMovement(input.shift(), input.forward(), input.sprint());
            } else {
                updateRiderMovement(false, false, false);
            }
        }
        super.tick();
        if (isDocked() && getPassengers().isEmpty()) {
            holdDockYaw();
        }
        if (level().isClientSide()) {
            tickAnimation();
            tickJetpackParticles();
            return;
        }
        if (landingTicks > 0) {
            landingTicks--;
        }
        tickTransition();
        tickPunch();
        if (noCoreCooldown > 0) {
            noCoreCooldown--;
        }
        if (isDocked()) {
            setDeltaMovement(Vec3.ZERO);
            if (
                tickCount % 20 == 0 && (stationPos == null || !PowerArmorStationBlock.isStationMaster(
                    level(),
                    stationPos
                ))
            ) {
                undock();
            }
        }
        boolean jetpackActive = false;
        var rider = getControllingPassenger();
        if (isFlying()) {
            if (canFly()) {
                resetFallDistance();
            } else {
                entityData.set(FLYING, false);
            }
        }
        if (rider instanceof ServerPlayer player) {
            var hide = (hasAllPieces() && transitionTicks <= 0) || player.hasEffect(MobEffects.INVISIBILITY);
            if (player.isInvisible() != hide) {
                player.setInvisible(hide);
            }
            var dx = getX() - lastX;
            var dz = getZ() - lastZ;
            if (dx * dx + dz * dz > 0.0001 && isFunctioning()) {
                drain((float) AtomicDawn.CONFIG.common.equipment.powerArmor.fusionCores.FUSION_CORE_MOVE_COST);
                var kinetic = PowerArmorBonuses.of(this).get(PowerArmorEffectType.KINETIC_CHARGE);
                if (kinetic > 0F) {
                    recharge(kinetic * (float) Math.sqrt(dx * dx + dz * dz));
                }
            }
            if (
                !onGround()
                    && !isFlying()
                    && player.getLastClientInput().jump()
                    && PowerArmorBonuses.of(this).has(PowerArmorEffectType.JET_PACK)
            ) {

                jetPackTicks++;

                if (jetPackTicks >= JET_PACK_AP_DELAY && canJetPack()) {
                    var apCost =
                        (float) AtomicDawn.CONFIG.common.equipment.powerArmor.movement.POWER_ARMOR_JETPACK_AP_COST;

                    if (
                        player.hasInfiniteMaterials()
                            || apCost <= 0F
                            || VatsActions.spend(player, apCost)
                    ) {

                        drain((float) AtomicDawn.CONFIG.common.equipment.powerArmor.movement.POWER_ARMOR_JETPACK_COST);

                        jetpackActive = isFunctioning();
                    }
                }
            } else {
                jetPackTicks = 0;
            }
            tickPilotSounds(player);
            if (!isFunctioning() && !getCore().isEmpty() && !warnedEmpty) {
                warnedEmpty = true;
                player.sendSystemMessage(Component.translatable("power_armor.atomicdawn.core_depleted"), true);
            }
        }
        setJetpackActive(jetpackActive);
        lastX = getX();
        lastY = getY();
        lastZ = getZ();
        lastOnGround = onGround();
        if (tickCount % 20 == 0) {
            entityData.set(DRAIN_RATE, drainWindow);
            drainWindow = 0F;
        }
    }

    private void tickJetpackParticles() {
        if (!isJetpackActive() || !isAlive() || onGround() || isTransitioning()) {
            return;
        }
        if (!(getPiece(PowerArmorSlot.TORSO).getItem() instanceof PowerArmorPieceItem piece)) {
            return;
        }
        double mount = switch (piece.set()) {
            case "t45" -> 7.2;
            case "t60" -> 7.35;
            case "x01" -> 8.4;
            case "raider" -> 6.1;
            case "excavator" -> 6.9;
            default -> -1;
        };
        if (mount < 0) {
            return;
        }
        var forward = Vec3.directionFromRotation(0F, yBodyRot);
        var lateral = new Vec3(forward.z, 0, -forward.x);
        var motion = getDeltaMovement();
        for (int side = -1; side <= 1; side += 2) {
            var nozzle = position()
                .add(0, 21.0 * MODEL_SCALE / 16.0, 0)
                .add(forward.scale(-(mount + 4.3) * MODEL_SCALE / 16.0))
                .add(lateral.scale(side * 4.9 * MODEL_SCALE / 16.0));
            for (int i = 0; i < 4; i++) {
                var spread = (random.nextDouble() - 0.5) * 0.09;
                var spawn = nozzle.add(lateral.scale(spread))
                    .add(forward.scale((random.nextDouble() - 0.5) * 0.06));
                level().addParticle(
                    ParticleTypes.FLAME,
                    spawn.x,
                    spawn.y,
                    spawn.z,
                    motion.x * 0.15 + lateral.x * spread - forward.x * 0.035,
                    -0.18 - random.nextDouble() * 0.14,
                    motion.z * 0.15 + lateral.z * spread - forward.z * 0.035
                );
            }
            if (tickCount % 2 == 0) {
                level().addParticle(
                    ParticleTypes.SMOKE,
                    nozzle.x,
                    nozzle.y - 0.12,
                    nozzle.z,
                    -forward.x * 0.04,
                    -0.13,
                    -forward.z * 0.04
                );
            }
            var outerNozzle = position()
                .add(0, 27.34 / 16.0, 0)
                .add(forward.scale(-(mount + 3.14) / 16.0))
                .add(lateral.scale(side * 8.69 / 16.0));
            var outward = lateral.scale(side * 0.025);
            for (int i = 0; i < 3; i++) {
                var spread = (random.nextDouble() - 0.5) * 0.06;
                var spawn = outerNozzle.add(lateral.scale(spread))
                    .add(forward.scale((random.nextDouble() - 0.5) * 0.05));
                level().addParticle(
                    ParticleTypes.FLAME,
                    spawn.x,
                    spawn.y,
                    spawn.z,
                    motion.x * 0.15 + outward.x + lateral.x * spread - forward.x * 0.055,
                    -0.16 - random.nextDouble() * 0.12,
                    motion.z * 0.15 + outward.z + lateral.z * spread - forward.z * 0.055
                );
            }
            if (tickCount % 2 == 0) {
                level().addParticle(
                    ParticleTypes.SMOKE,
                    outerNozzle.x,
                    outerNozzle.y - 0.10,
                    outerNozzle.z,
                    outward.x - forward.x * 0.04,
                    -0.12,
                    outward.z - forward.z * 0.04
                );
            }
        }
    }

    private void tickPilotSounds(ServerPlayer player) {
        if (transitionTicks > 0) {
            lowCoreTicks = 0;
            return;
        }
        if (!isFunctioning()) {
            lowCoreTicks = 0;
            noCoreWarning();
            return;
        }
        var input = player.getLastClientInput();
        if (lastOnGround && !onGround() && !isFlying() && input.jump() && getY() - lastY > 0.05) {
            playSound(ADSounds.POWER_ARMOR_JUMP.get(), 1F, 1F);
        }
        if (PowerCoreItem.fraction(getCore()) <= LOW_CORE_FRACTION) {
            if (lowCoreTicks <= 0) {
                playSound(ADSounds.POWER_ARMOR_LOW_CORE.get(), 1F, 1F);
                lowCoreTicks = LOW_CORE_INTERVAL;
            }
            lowCoreTicks--;
        } else {
            lowCoreTicks = 0;
        }
    }

    private void noCoreWarning() {
        if (noCoreCooldown > 0) {
            return;
        }
        playSound(ADSounds.POWER_ARMOR_NO_CORE.get(), 1F, 1F);
        noCoreCooldown = NO_CORE_INTERVAL;
    }

    private void tickAnimation() {
        var dx = getX() - xo;
        var dz = getZ() - zo;
        riderWalk.update((float) Math.min(1.0, Math.sqrt(dx * dx + dz * dz) * 4.0), 0.4F, 1F);
        var transition = transition();
        if (transition.ordinal() != seenTransition) {
            seenTransition = transition.ordinal();
            transitionStartTick = tickCount;
            animationState = -1;
            PowerArmorAnimations.play(this, transition);
        }
        var occupied = !getPassengers().isEmpty();
        airTicks = onGround() || isFlying() || !occupied ? 0 : airTicks + 1;
        if (transition != PowerArmorTransition.NONE) {
            softLandTicks = 0;
            punchQueued = false;
            return;
        }
        if (punchQueued) {
            punchQueued = false;
            if (occupied) {
                softLandTicks = 0;
                animationState = STATE_PUNCH;
                PowerArmorAnimations.punch(this);
                return;
            }
        }
        if (animationState == STATE_PUNCH) {
            if (occupied && isPunching()) {
                return;
            }
            animationState = -1;
        }
        if (softLandTicks > 0) {
            softLandTicks--;
            if (softLandTicks == 0) {
                animationState = -1;
            } else if (airTicks == 0) {
                return;
            }
        }
        var rising = getY() - yo > JUMP_RISE;
        var grounded = animationState == STATE_IDLE || animationState == STATE_WALK
            || animationState == STATE_RUN || animationState == STATE_CROUCH_IDLE
            || animationState == STATE_CROUCH_WALK;
        var airborne = animationState == STATE_AIR
            || (rising && grounded)
            || (airTicks >= AIR_DELAY && farFromGround());
        int state;
        if (!occupied) {
            state = STATE_EMPTY;
        } else if (airTicks > 0 && airborne) {
            state = STATE_AIR;
        } else {
            var moving = dx * dx + dz * dz > 0.0001;
            if (getPose() == Pose.CROUCHING) {
                state = moving ? STATE_CROUCH_WALK : STATE_CROUCH_IDLE;
            } else {
                state = moving ? (isSprinting() ? STATE_RUN : STATE_WALK) : STATE_IDLE;
            }
        }
        if (state == animationState) {
            return;
        }
        var previous = animationState;
        animationState = state;
        switch (state) {
            case STATE_EMPTY -> PowerArmorAnimations.empty(this);
            case STATE_AIR -> {
                if (rising && grounded) {
                    PowerArmorAnimations.jump(this);
                } else {
                    PowerArmorAnimations.fall(this);
                }
            }
            default -> {
                if (previous == STATE_AIR) {
                    PowerArmorAnimations.landSoft(this);
                    softLandTicks = SOFT_LAND_TICKS;
                } else if (state == STATE_RUN) {
                    PowerArmorAnimations.run(this);
                } else if (state == STATE_CROUCH_IDLE) {
                    PowerArmorAnimations.crouchIdle(this);
                } else if (state == STATE_CROUCH_WALK) {
                    PowerArmorAnimations.crouchWalk(this);
                } else if (state == STATE_WALK) {
                    PowerArmorAnimations.walk(this);
                } else {
                    PowerArmorAnimations.idle(this);
                }
            }
        }
    }

    private boolean farFromGround() {
        return level().noCollision(this, getBoundingBox().move(0, -STEP_DOWN_PROBE, 0));
    }

    public void drain(float amount) {
        if (amount <= 0F || level().isClientSide()) {
            return;
        }
        amount *= Math.max(0F, 1F - PowerArmorBonuses.of(this).get(PowerArmorEffectType.CORE_DRAIN));
        if (getControllingPassenger() instanceof Player pilot) {
            amount *= PerkHooks.powerArmorDrainMultiplier(pilot);
        }
        var core = getCore();
        if (core.isEmpty()) {
            return;
        }
        drainWindow += amount;
        drainBuffer += amount;
        if (drainBuffer < 1F) {
            return;
        }
        var whole = (int) drainBuffer;
        drainBuffer -= whole;
        var copy = core.copy();
        PowerCoreItem.setCharge(copy, PowerCoreItem.charge(copy) - whole);
        setSlotItem(CORE_SLOT, copy);
        if (PowerCoreItem.charge(copy) > 0) {
            warnedEmpty = false;
        }
    }

    public void recharge(float amount) {
        var core = getCore();
        if (amount <= 0F || core.isEmpty() || level().isClientSide()) {
            return;
        }
        rechargeBuffer += amount;
        if (rechargeBuffer < 1F) {
            return;
        }
        var whole = (int) rechargeBuffer;
        rechargeBuffer -= whole;
        var copy = core.copy();
        PowerCoreItem.setCharge(copy, Math.min(PowerCoreItem.capacity(), PowerCoreItem.charge(copy) + whole));
        setSlotItem(CORE_SLOT, copy);
    }

    public boolean canJetPack() {
        return PowerArmorBonuses.of(this).has(PowerArmorEffectType.JET_PACK)
            && isFunctioning()
            && !isDocked()
            && !isFlying()
            && !isLocked()
            && !isTransitioning()
            && landingTicks <= 0;
    }

    public void damagePiece(PowerArmorSlot slot, float amount) {
        var stack = getPiece(slot);
        if (stack.isEmpty() || !stack.isDamageableItem() || amount <= 0F) {
            return;
        }
        amount *= Math.max(
            0F,
            1F - PowerArmorBonuses.of(this).get(PowerArmorEffectType.PIECE_DURABILITY)
                - FourthStarEquipment.stalwarts(this)
        );
        if (amount < 1F && random.nextFloat() >= amount) {
            return;
        }
        var copy = stack.copy();
        copy.setDamageValue(Math.min(copy.getMaxDamage() - 1, copy.getDamageValue() + Math.max(1, Math.round(amount))));
        setSlotItem(slot.ordinal(), copy);
    }

    public float radiationShielding() {
        var coverage = 0F;
        for (var slot : PowerArmorSlot.all()) {
            var piece = getPiece(slot);
            if (!piece.isEmpty() && !PowerArmorPieceItem.isBroken(piece)) {
                coverage += slot.coverage();
            }
        }
        return Math.clamp(
            coverage
                * (float) AtomicDawn.CONFIG.common.equipment.powerArmor.protection.POWER_ARMOR_RADIATION_REDUCTION,
            0F,
            1F
        );
    }

    public float absorb(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.is(DamageTypeTags.BYPASSES_ARMOR)) {
            return amount;
        }
        var coverage = 0F;
        var intact = new ArrayList<PowerArmorSlot>();
        for (var slot : PowerArmorSlot.all()) {
            var piece = getPiece(slot);
            if (!piece.isEmpty() && !PowerArmorPieceItem.isBroken(piece)) {
                coverage += slot.coverage();
                intact.add(slot);
            }
        }
        if (intact.isEmpty()) {
            return amount;
        }
        var absorbed = amount * coverage
            * AtomicDawn.CONFIG.common.equipment.powerArmor.protection.POWER_ARMOR_MAX_REDUCTION;
        var pick = random.nextFloat() * coverage;
        for (var slot : intact) {
            pick -= slot.coverage();
            if (pick <= 0F) {
                damagePiece(
                    slot,
                    (float) (absorbed
                        * AtomicDawn.CONFIG.common.equipment.powerArmor.protection.POWER_ARMOR_CONDITION_PER_DAMAGE)
                );
                break;
            }
        }
        return (float) Math.max(0F, amount - absorbed);
    }

    @Override
    public boolean hurtServer(@NotNull ServerLevel level, @NotNull DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurtServer(level, source, amount);
        }
        if (
            isInvulnerableTo(level, source) || source.is(DamageTypeTags.IS_FALL) || source.is(ADDamageTypes.RADIATION)
        ) {

            return false;
        }
        var rider = getControllingPassenger();
        if (rider != null && source.getEntity() == rider) {
            return false;
        }
        var remaining = absorb(source, amount);
        if (rider != null && remaining > 0F) {
            forwarding = true;
            try {
                ADEntityUtil.hurt(rider, level, source, remaining);
            } finally {
                forwarding = false;
            }
        }
        playSound(SoundEvents.IRON_GOLEM_HURT, 0.6F, 1.2F);
        return true;
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float multiplier, @NotNull DamageSource source) {
        if (fallDistance <= 3.0 || isFlying()) {
            return false;
        }
        if (isFunctioning()) {
            var absorb = PowerArmorBonuses.of(this).get(PowerArmorEffectType.LANDING_ABSORB);
            if (absorb >= 1F) {
                return false;
            }
            var threshold = AtomicDawn.CONFIG.common.equipment.powerArmor.movement.POWER_ARMOR_LANDING_HEIGHT * (1F
                + absorb * 3F);
            if (fallDistance >= threshold) {
                land(fallDistance);
            }
            return false;
        }
        var damage = (float) (fallDistance - 3.0) * 2F * multiplier;
        damagePiece(PowerArmorSlot.LEFT_LEG, damage);
        damagePiece(PowerArmorSlot.RIGHT_LEG, damage);
        return false;
    }

    private void land(double fallDistance) {
        if (!(level() instanceof ServerLevel serverLevel)) {
            return;
        }
        landingTicks = AtomicDawn.CONFIG.common.equipment.powerArmor.movement.POWER_ARMOR_LANDING_TICKS;
        var intensity = (float) Math.clamp(
            (fallDistance - AtomicDawn.CONFIG.common.equipment.powerArmor.movement.POWER_ARMOR_LANDING_HEIGHT) / 20.0
                + 0.5,
            0.5,
            1.0
        );
        serverLevel.playSound(null, blockPosition(), ADSounds.POWER_ARMOR_LAND.get(), SoundSource.PLAYERS, 1.5F, 0.9F);
        BlockState below = level().getBlockState(blockPosition().below());
        if (!below.isAir()) {
            serverLevel.sendParticles(
                new BlockParticleOption(ParticleTypes.BLOCK, below),
                getX(),
                getY() + 0.1,
                getZ(),
                Math.round(30 * intensity) + 10,
                0.9,
                0.1,
                0.9,
                0.25
            );
        }
        if (transitionTicks <= 0) {
            startTransition(PowerArmorTransition.LANDING);
        }
        if (getControllingPassenger() instanceof ServerPlayer player) {
            ADNetwork.sendTo(player, new PowerArmorLandingPayload(intensity, landingTicks));
        }
    }

    @Override
    protected void playStepSound(@NotNull BlockPos pos, @NotNull BlockState state) {
        playSound(ADSounds.POWER_ARMOR_STEP.get(), 0.5F, 1F);
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(@NotNull DamageSource source) {
        return SoundEvents.IRON_GOLEM_HURT;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return SoundEvents.IRON_GOLEM_DEATH;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isAffectedByPotions() {
        return false;
    }

    @Override
    public @NotNull HumanoidArm getMainArm() {
        return HumanoidArm.RIGHT;
    }

    @Override
    public void die(@NotNull DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel serverLevel) {
            spawnAtLocation(serverLevel, PowerArmorChassisItem.fromEntity(this));
        }
    }

    @Override
    protected void addAdditionalSaveData(@NotNull ValueOutput output) {
        super.addAdditionalSaveData(output);
        var items = new ArrayList<ItemStack>();
        for (var i = 0; i < SLOT_COUNT; i++) {
            items.add(getSlotItem(i));
        }
        ADSerialization.store(output, "PowerArmorItems", ItemStack.OPTIONAL_CODEC.listOf(), items);
        output.putBoolean("Docked", isDocked());
        output.putFloat("DockYaw", entityData.get(DOCK_YAW));
        output.putInt("FramePaint", framePaint());
        if (stationPos != null) {
            ADSerialization.store(output, "Station", BlockPos.CODEC, stationPos);
        }
    }

    @Override
    protected void readAdditionalSaveData(@NotNull ValueInput input) {
        super.readAdditionalSaveData(input);
        ADSerialization.read(input, "PowerArmorItems", ItemStack.OPTIONAL_CODEC.listOf()).ifPresent(items -> {
            for (var i = 0; i < Math.min(items.size(), SLOT_COUNT); i++) {
                setSlotItem(i, items.get(i));
            }
        });
        entityData.set(DOCKED, ADSerialization.getBoolean(input, "Docked", false));
        entityData.set(DOCK_YAW, ADSerialization.getFloat(input, "DockYaw", getYRot()));
        setFramePaint(ADSerialization.getInt(input, "FramePaint", PowerArmorPaint.NONE));
        stationPos = ADSerialization.read(input, "Station", BlockPos.CODEC).orElse(null);
    }

    private final class ArmorContainer implements Container {

        @Override
        public int getContainerSize() {
            return SLOT_COUNT;
        }

        @Override
        public boolean isEmpty() {
            for (var i = 0; i < SLOT_COUNT; i++) {
                if (!getSlotItem(i).isEmpty()) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public @NotNull ItemStack getItem(int slot) {
            return getSlotItem(slot);
        }

        @Override
        public @NotNull ItemStack removeItem(int slot, int amount) {
            var stack = getSlotItem(slot);
            if (stack.isEmpty() || amount <= 0) {
                return ItemStack.EMPTY;
            }
            var copy = stack.copy();
            var result = copy.split(amount);
            setSlotItem(slot, copy);
            return result;
        }

        @Override
        public @NotNull ItemStack removeItemNoUpdate(int slot) {
            var stack = getSlotItem(slot);
            setSlotItem(slot, ItemStack.EMPTY);
            return stack;
        }

        @Override
        public void setItem(int slot, @NotNull ItemStack stack) {
            setSlotItem(slot, stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {}

        @Override
        public boolean stillValid(@NotNull Player player) {
            return isAlive() && player.distanceToSqr(PowerArmorEntity.this) < 64.0;
        }

        @Override
        public void clearContent() {
            for (var i = 0; i < SLOT_COUNT; i++) {
                setSlotItem(i, ItemStack.EMPTY);
            }
        }
    }
}
