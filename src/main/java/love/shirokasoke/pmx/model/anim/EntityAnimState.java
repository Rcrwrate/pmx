package love.shirokasoke.pmx.model.anim;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;

/**
 * 实体动画状态解析器 - 根据游戏entity状态映射到动画槽位名。
 * 读取 ReadME 中的槽位映射表。
 */
public enum EntityAnimState {

    IDLE("idle"),
    WALK("walk"),
    SPRINT("sprint"),
    SNEAK("sneak"),
    AIR("air"),
    SWIM("swim"),
    SLEEP("sleep"),
    DIE("die"),
    RIDE("ride"),
    DRIVEN("driven"),
    SWING_RIGHT("swingRight"),
    SWING_LEFT("swingLeft");

    private final String slotName;

    EntityAnimState(String slotName) {
        this.slotName = slotName;
    }

    public String slotName() {
        return slotName;
    }

    /**
     * 从 entity 状态解析出对应的动画槽位
     */
    public static String resolveSlot(Entity entity) {
        if (entity == null) return IDLE.slotName;

        if (entity.isDead) return DIE.slotName;

        if (entity instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer) entity;
            if (player.isPlayerSleeping()) return SLEEP.slotName;
            if (player.isSneaking()) return SNEAK.slotName;
            if (player.isRiding()) {
                return player.ridingEntity != null && Math.abs(player.ridingEntity.motionX) > 0.01
                    && Math.abs(player.ridingEntity.motionZ) > 0.01 ? DRIVEN.slotName : RIDE.slotName;
            }
        }

        if (entity instanceof EntityLivingBase) {
            EntityLivingBase living = (EntityLivingBase) entity;
            if (living.isInWater()) return SWIM.slotName;
        }

        // Motion-based states
        double motionH = entity.motionX * entity.motionX + entity.motionZ * entity.motionZ;
        if (!entity.onGround && entity.motionY < -0.1) return AIR.slotName;
        if (motionH > 0.04) return SPRINT.slotName;
        if (motionH > 0.01) return WALK.slotName;

        return IDLE.slotName;
    }
}
