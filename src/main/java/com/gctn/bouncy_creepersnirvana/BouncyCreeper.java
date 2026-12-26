package com.gctn.bouncy_creepersnirvana;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.SwellGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Ocelot;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootTable;

public final class BouncyCreeper extends Creeper {
    private static final byte TAKEOFF = -10;
    private static final byte LANDING = -11;
    private boolean wasOnGround;
    private float previousStretch;
    private float stretch;
    private float impulse;

    public BouncyCreeper(EntityType<? extends BouncyCreeper> type, Level level) {
        super(type, level);
        moveControl = new BounceControl(this);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new SwellGoal(this));
        goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Cat.class, 6.0F, 1.0, 1.2));
        goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Ocelot.class, 6.0F, 1.0, 1.2));
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0F));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(2, new HurtByTargetGoal(this));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            previousStretch = stretch;
            stretch = Mth.lerp(0.5F, stretch, impulse);
            impulse *= 0.6F;
        } else if (isAlive() && !isPassenger()) {
            // 客户端会对位移插值，直接观察本地的着地状态可能漏掉一次短促的反弹。
            if (onGround() && !wasOnGround) {
                level().broadcastEntityEvent(this, LANDING);
                playSound(BouncyCreepersNirvana.HURT.get(), 0.45F, 1.25F + random.nextFloat() * 0.15F);
            }
            wasOnGround = onGround();
        }
    }

    @Override
    public void jumpFromGround() {
        super.jumpFromGround();
        if (!level().isClientSide && getDeltaMovement().y > 0) {
            level().broadcastEntityEvent(this, TAKEOFF);
            if (BouncyConfig.JUMP_SOUND.get()) {
                playSound(BouncyCreepersNirvana.BOING.get(), 1.0F, (float) random.triangle(1.0, 0.2));
            }
        }
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event == TAKEOFF) {
            impulse = 0.58F;
        } else if (event == LANDING) {
            impulse = -0.48F;
            for (int i = 0; i < 8; i++) {
                float angle = (i + random.nextFloat()) * Mth.TWO_PI / 8;
                float distance = 0.25F + random.nextFloat() * 0.25F;
                level().addParticle(ParticleTypes.EFFECT, getX() + Mth.cos(angle) * distance, getY() + 0.03,
                        getZ() + Mth.sin(angle) * distance, 0, 0, 0);
            }
        } else {
            super.handleEntityEvent(event);
        }
    }

    public float stretch(float partialTick) {
        return Mth.lerp(partialTick, previousStretch, stretch);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        // 普通苦力怕落地会缩短引信。反复弹跳既不应积累引信进度，也不应摔伤。
        return false;
    }

    @Override
    public int getSwellDir() {
        return isPassenger() ? 0 : super.getSwellDir();
    }

    @Override
    public int getMaxSpawnClusterSize() {
        // 原版每次生成尝试最多产生四只。扩大组大小时同步提高上限，避免配置被截断。
        int configuredMax = Math.max(BouncyConfig.MIN_GROUP.get(), BouncyConfig.MAX_GROUP.get());
        return Math.max(super.getMaxSpawnClusterSize(), configuredMax);
    }

    @Override
    protected void explodeCreeper() {
        if (!(level() instanceof ServerLevel server) || isRemoved()) {
            return;
        }
        // 原版的爆炸即便半径为零也会触发爆炸事件。此处只生成气云，且不复制身上已有的药水效果。
        dead = true;
        playSound(BouncyCreepersNirvana.POPPING.get(), 2.0F, 1.0F);
        BouncyConfig.Cloud config = isPowered() ? BouncyConfig.CHARGED : BouncyConfig.NORMAL;
        int duration = config.duration.get();
        if (duration > 0) {
            AreaEffectCloud cloud = new AreaEffectCloud(server, getX(), getY(), getZ());
            cloud.setRadius(config.radius.get().floatValue());
            cloud.setRadiusOnUse(-0.5F);
            cloud.setWaitTime(10);
            cloud.setDuration(duration);
            cloud.setRadiusPerTick(-cloud.getRadius() / duration);
            if (config.levitation.get() > 0) {
                cloud.addEffect(new MobEffectInstance(MobEffects.LEVITATION, config.levitation.get()));
            }
            if (config.nausea.get() > 0) {
                cloud.addEffect(new MobEffectInstance(MobEffects.CONFUSION, config.nausea.get()));
            }
            server.addFreshEntity(cloud);
        }
        triggerOnDeathMobEffects(RemovalReason.KILLED);
        discard();
    }

    @Override
    public void playSound(SoundEvent sound, float volume, float pitch) {
        if (sound == SoundEvents.CREEPER_PRIMED) {
            super.playSound(BouncyCreepersNirvana.INFLATE.get(), 2.0F, 1.0F);
        } else {
            super.playSound(sound, volume, pitch);
        }
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return BouncyCreepersNirvana.HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return BouncyCreepersNirvana.DEATH.get();
    }

    @Override
    protected ResourceKey<LootTable> getDefaultLootTable() {
        // 引用游戏当前的战利品表，保留数据包对火药、抢夺和骷髅击杀唱片的修改。
        return EntityType.CREEPER.getDefaultLootTable();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("wasOnGround", wasOnGround);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        wasOnGround = tag.getBoolean("wasOnGround");
    }
}
