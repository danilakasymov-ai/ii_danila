package ru.danila.companion;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.UUID;

public class DanilaEntity extends PathfinderMob {
    private UUID ownerUUID;
    private boolean followOwner = true;

    public DanilaEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0)
                .add(Attributes.MOVEMENT_SPEED, 0.34)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.25, true));
        this.goalSelector.addGoal(2, new FollowPlayerGoal(this, 1.15, 3.0f, 24.0f));
        this.goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 10.0f));
        this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Monster.class, true));
    }

    public void setOwnerUUID(UUID uuid) {
        this.ownerUUID = uuid;
    }

    public boolean isFollowingOwner() {
        return followOwner;
    }

    public void executeVoiceCommand(String text, ServerPlayer player) {
        String lower = text.toLowerCase();
        if (lower.contains("стой") || lower.contains("жди") || lower.contains("остановись")) {
            this.followOwner = false;
            this.getNavigation().stop();
        } else if (lower.contains("за мной") || lower.contains("пошли") || lower.contains("идем") || lower.contains("идём")) {
            this.followOwner = true;
        } else if (lower.contains("ко мне") || lower.contains("сюда") || lower.contains("тп")) {
            this.followOwner = true;
            this.teleportTo(player.getX() + 1.0, player.getY(), player.getZ() + 1.0);
        }
    }

    static class FollowPlayerGoal extends Goal {
        private final DanilaEntity mob;
        private Player target;
        private final double speed;
        private final float stopDist;
        private final float teleportDist;

        public FollowPlayerGoal(DanilaEntity mob, double speed, float stopDist, float teleportDist) {
            this.mob = mob;
            this.speed = speed;
            this.stopDist = stopDist;
            this.teleportDist = teleportDist;
        }

        @Override
        public boolean canUse() {
            if (!mob.isFollowingOwner()) return false;
            Player nearest = mob.level().getNearestPlayer(mob, 48.0);
            if (nearest == null || nearest.isSpectator()) return false;
            if (mob.distanceTo(nearest) <= stopDist) return false;
            this.target = nearest;
            return true;
        }

        @Override
        public void tick() {
            if (target == null) return;
            mob.getLookControl().setLookAt(target, 10.0f, mob.getMaxHeadXRot());
            double dist = mob.distanceTo(target);
            if (dist > teleportDist) {
                mob.teleportTo(target.getX() + 1.0, target.getY(), target.getZ() + 1.0);
            } else if (dist > stopDist) {
                mob.getNavigation().moveTo(target, speed);
            }
        }
    }
}
