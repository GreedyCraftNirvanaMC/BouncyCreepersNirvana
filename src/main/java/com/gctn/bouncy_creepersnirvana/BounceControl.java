package com.gctn.bouncy_creepersnirvana;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;

final class BounceControl extends MoveControl {
    private final BouncyCreeper creeper;
    private int untilJump;
    private int untilTurn;
    private float wanderYaw;

    BounceControl(BouncyCreeper creeper) {
        super(creeper);
        this.creeper = creeper;
    }

    @Override
    public void tick() {
        boolean fleeing = hasWanted();
        operation = Operation.WAIT;
        if (creeper.isPassenger() || creeper.getSwellDir() > 0) {
            creeper.setSpeed(0);
            return;
        }

        LivingEntity target = creeper.getTarget();
        boolean chasing = target != null && target.isAlive() && creeper.canAttack(target);
        float yaw;
        if (fleeing) {
            // 避猫目标会提交一条寻路路径，优先沿下一个路径点跳走。
            yaw = directionTo(wantedX, wantedZ);
        } else if (chasing) {
            yaw = directionTo(target.getX(), target.getZ());
        } else {
            if (--untilTurn <= 0 || creeper.horizontalCollision) {
                untilTurn = 40 + creeper.getRandom().nextInt(60);
                wanderYaw = creeper.getRandom().nextFloat() * 360;
            }
            yaw = wanderYaw;
        }
        creeper.setYRot(rotlerp(creeper.getYRot(), yaw, chasing ? 10 : MAX_TURN));
        creeper.setYBodyRot(creeper.getYRot());
        creeper.setYHeadRot(creeper.getYRot());

        // 只在接触地面时倒计时；空中保留向前的速度，等待时不在地面滑行。
        boolean swimming = creeper.isInWater() || creeper.isInLava();
        if (!swimming && creeper.onGround()) {
            if (untilJump-- > 0) {
                creeper.setSpeed(0);
                return;
            }
            int delay = 10 + creeper.getRandom().nextInt(20);
            untilJump = chasing || fleeing ? delay / 3 : delay;
            creeper.getJumpControl().jump();
        }
        double speed = fleeing ? speedModifier : swimming ? 1.2 : 1.0;
        creeper.setSpeed((float) (speed * creeper.getAttributeValue(Attributes.MOVEMENT_SPEED)));
    }

    private float directionTo(double x, double z) {
        return (float) (Mth.atan2(z - creeper.getZ(), x - creeper.getX()) * Mth.RAD_TO_DEG) - 90;
    }
}
