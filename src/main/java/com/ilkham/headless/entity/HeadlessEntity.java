package com.ilkham.headless.entity;

import com.ilkham.headless.world.HeadlessStructures;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.TorchBlock;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.attributes.AttributeModifierMap;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.monster.MonsterEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.EquipmentSlotType;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.potion.EffectInstance;
import net.minecraft.potion.Effects;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.IServerWorld;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;

import javax.annotation.Nullable;

public class HeadlessEntity extends MonsterEntity {

    // Mode: 0 = STALKING (watches from afar), 1 = ATTACKING (chases with axe), 2 = BED_WATCHER (watches sleeping player)
    private static final DataParameter<Integer> AI_MODE =
            EntityDataManager.defineId(HeadlessEntity.class, DataSerializers.INT);

    private int lifeTicks = 0;
    private int maxLifeTicks = 1200; // 60 seconds default
    private int stareTicks = 0;
    private boolean hasBrokenBedThisSpawn = false;

    public HeadlessEntity(EntityType<? extends MonsterEntity> type, World worldIn) {
        super(type, worldIn);
        this.xpReward = 0;
        this.setPersistenceRequired();
    }

    public static AttributeModifierMap.MutableAttribute createAttributes() {
        return MonsterEntity.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 120.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.39D)
                .add(Attributes.ATTACK_DAMAGE, 9.0D)
                .add(Attributes.FOLLOW_RANGE, 64.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.85D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(AI_MODE, 0);
    }

    public int getAiMode() {
        return this.entityData.get(AI_MODE);
    }

    public void setAiMode(int mode) {
        this.entityData.set(AI_MODE, mode);
        this.setAggressive(mode == 1);
    }

    public boolean isStalkingState() {
        return getAiMode() == 0 || getAiMode() == 2;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new SwimGoal(this));
        this.goalSelector.addGoal(1, new HeadlessAttackGoal(this, 1.18D, true));
        this.goalSelector.addGoal(2, new HeadlessStalkGoal(this));
        this.goalSelector.addGoal(3, new LookAtGoal(this, PlayerEntity.class, 64.0F));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, PlayerEntity.class, false));
    }

    @Nullable
    @Override
    public ILivingEntityData finalizeSpawn(IServerWorld worldIn, DifficultyInstance difficultyIn, SpawnReason reason,
                                           @Nullable ILivingEntityData spawnDataIn, @Nullable CompoundNBT dataTag) {
        ILivingEntityData data = super.finalizeSpawn(worldIn, difficultyIn, reason, spawnDataIn, dataTag);
        this.equipAxe();
        return data;
    }

    public void equipAxe() {
        this.setItemSlot(EquipmentSlotType.MAINHAND, new ItemStack(Items.IRON_AXE));
        this.setDropChance(EquipmentSlotType.MAINHAND, 0.0F);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.getMainHandItem().isEmpty()) {
            this.equipAxe();
        }

        if (this.level.isClientSide) return;

        lifeTicks++;
        PlayerEntity target = this.level.getNearestPlayer(this, 64.0D);

        if (target == null) {
            if (lifeTicks > 400) this.vanishWithSmoke(false);
            return;
        }

        // Always face the player creepily
        this.getLookControl().setLookAt(target, 30.0F, 30.0F);

        int mode = getAiMode();

        // MODE 2: Watching sleeping player
        if (mode == 2) {
            this.getNavigation().stop();
            // If player wakes up -> disappear immediately!
            if (!target.isSleeping()) {
                this.level.playSound(null, this.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundCategory.HOSTILE, 0.8F, 0.4F);
                this.vanishWithSmoke(true);
                return;
            }
            if (lifeTicks > 300) {
                this.vanishWithSmoke(false);
            }
            return;
        }

        // Check if player is looking directly at Headless
        boolean playerLooking = isPlayerLookingAtMe(target);

        // MODE 0: Stalking from a distance
        if (mode == 0) {
            double dist = this.distanceTo(target);

            // Break nearby bed with a chance if close to player's base
            if (!hasBrokenBedThisSpawn && this.random.nextInt(180) == 0) {
                if (HeadlessStructures.destroyNearbyBed(this.level, this.blockPosition(), 10)) {
                    hasBrokenBedThisSpawn = true;
                    this.level.playSound(null, this.blockPosition(), SoundEvents.WOOD_BREAK, SoundCategory.HOSTILE, 1.2F, 0.5F);
                }
            }

            if (playerLooking) {
                stareTicks++;
                // Ambient cave noise when spotted
                if (stareTicks == 5) {
                    this.level.playSound(null, target.blockPosition(), SoundEvents.AMBIENT_CAVE, SoundCategory.HOSTILE, 1.0F, 0.5F);
                    target.addEffect(new EffectInstance(Effects.BLINDNESS, 35, 0, false, false));
                }
                // After being watched for ~1.5 seconds, either vanish or snap into attack mode
                if (stareTicks > 30) {
                    long day = this.level.getDayTime() / 24000L;
                    float attackChance = (day == 0) ? 0.12F : Math.min(0.55F, 0.20F + day * 0.05F);
                    if (this.random.nextFloat() < attackChance) {
                        this.setAiMode(1);
                        this.level.playSound(null, this.blockPosition(), SoundEvents.WITHER_SPAWN, SoundCategory.HOSTILE, 0.9F, 0.35F);
                    } else {
                        HeadlessStructures.placeCreepySign(this.level, this.blockPosition(), this.random);
                        this.vanishWithSmoke(true);
                        return;
                    }
                }
            }

            if (dist < 7.0D) {
                // Player got too close while stalking
                if (this.random.nextFloat() < 0.35F) {
                    this.setAiMode(1);
                } else {
                    HeadlessStructures.placeCreepySign(this.level, this.blockPosition(), this.random);
                    this.vanishWithSmoke(true);
                    return;
                }
            }

            if (lifeTicks >= maxLifeTicks) {
                if (this.random.nextFloat() < 0.5F) {
                    HeadlessStructures.placeCreepySign(this.level, this.blockPosition(), this.random);
                }
                this.vanishWithSmoke(false);
            }
        }

        // MODE 1: Attacking / Chasing player
        if (mode == 1) {
            // Break torches & wooden doors in its path!
            if (this.tickCount % 10 == 0) {
                breakObstaclesAround();
            }
            // Vanish after intense chase if player survives 25 seconds
            if (lifeTicks >= maxLifeTicks + 500) {
                this.vanishWithSmoke(true);
            }
        }
    }

    private void breakObstaclesAround() {
        BlockPos pos = this.blockPosition();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 0; dy <= 2; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos check = pos.offset(dx, dy, dz);
                    BlockState state = this.level.getBlockState(check);
                    if (state.getBlock() instanceof DoorBlock || state.getBlock() instanceof TorchBlock
                            || state.is(Blocks.WALL_TORCH) || state.is(Blocks.LANTERN)) {
                        this.level.destroyBlock(check, true);
                    }
                }
            }
        }
    }

    private boolean isPlayerLookingAtMe(PlayerEntity player) {
        Vector3d lookVec = player.getViewVector(1.0F).normalize();
        Vector3d toEntity = new Vector3d(
                this.getX() - player.getX(),
                (this.getY() + 1.1D) - player.getEyeY(),
                this.getZ() - player.getZ()
        );
        double dist = toEntity.length();
        if (dist > 48.0D) return false;
        toEntity = toEntity.normalize();
        double dot = lookVec.dot(toEntity);
        return dot > 0.94D && player.canSee(this);
    }

    public void vanishWithSmoke(boolean sound) {
        if (this.level instanceof ServerWorld) {
            ServerWorld sw = (ServerWorld) this.level;
            sw.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 0.8D, this.getZ(),
                    25, 0.3D, 0.6D, 0.3D, 0.02D);
            if (sound) {
                sw.playSound(null, this.blockPosition(), SoundEvents.AMBIENT_CAVE, SoundCategory.HOSTILE, 1.0F, 0.4F);
            }
        }
        this.remove();
    }

    @Override
    public boolean doHurtTarget(Entity entityIn) {
        boolean hit = super.doHurtTarget(entityIn);
        if (hit && entityIn instanceof PlayerEntity) {
            PlayerEntity p = (PlayerEntity) entityIn;
            p.addEffect(new EffectInstance(Effects.DARKNESS != null ? Effects.BLINDNESS : Effects.BLINDNESS, 40, 0));
            p.addEffect(new EffectInstance(Effects.MOVEMENT_SLOWDOWN, 40, 1));
            this.level.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG, SoundCategory.HOSTILE, 1.2F, 0.6F);
        }
        return hit;
    }

    @Override
    public boolean causeFallDamage(float distance, float damageMultiplier) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return null; // Eerily silent until it strikes
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource damageSourceIn) {
        return SoundEvents.WITHER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WITHER_DEATH;
    }

    // Custom Goal: Attack only in mode 1
    static class HeadlessAttackGoal extends MeleeAttackGoal {
        private final HeadlessEntity headless;

        public HeadlessAttackGoal(HeadlessEntity creature, double speedIn, boolean useLongMemory) {
            super(creature, speedIn, useLongMemory);
            this.headless = creature;
        }

        @Override
        public boolean canUse() {
            return headless.getAiMode() == 1 && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return headless.getAiMode() == 1 && super.canContinueToUse();
        }
    }

    // Custom Goal: Stand still or slowly creep in shadows in mode 0
    static class HeadlessStalkGoal extends Goal {
        private final HeadlessEntity headless;

        public HeadlessStalkGoal(HeadlessEntity headless) {
            this.headless = headless;
        }

        @Override
        public boolean canUse() {
            return headless.getAiMode() == 0;
        }

        @Override
        public void tick() {
            PlayerEntity player = headless.level.getNearestPlayer(headless, 64.0D);
            if (player == null) return;
            double dist = headless.distanceTo(player);
            if (dist > 26.0D) {
                headless.getNavigation().moveTo(player, 0.65D);
            } else {
                headless.getNavigation().stop();
            }
        }
    }
}
