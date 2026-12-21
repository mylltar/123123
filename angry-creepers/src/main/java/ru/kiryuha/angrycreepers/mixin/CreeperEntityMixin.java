package ru.kiryuha.angrycreepers.mixin;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.GoalSelector;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.block.Blocks;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import ru.kiryuha.angrycreepers.AngryCreepers;

@Mixin(CreeperEntity.class)
public abstract class CreeperEntityMixin {
    @Shadow @Final protected GoalSelector targetSelector;

    // Важно: одной установки setTarget недостаточно — криперу нужна AI-задача,
    // которая регулярно ищет цель и поддерживает её преследование.
    @Inject(method = "initGoals", at = @At("TAIL"))
    private void angryCreepers$addTargetGoal(CallbackInfo ci) {
        CreeperEntity creeper = (CreeperEntity) (Object) this;
        targetSelector.add(1, new ActiveTargetGoal<>(creeper, LivingEntity.class, 10,
            true, false, entity -> entity.isAlive() && !(entity instanceof CreeperEntity)));
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void angryCreepers$variantMovement(CallbackInfo ci) {
        CreeperEntity creeper = (CreeperEntity) (Object) this;
        String name = creeper.getCustomName() == null ? "" : creeper.getCustomName().getString();

        if (creeper.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED) != null) {
            double multiplier = name.equals(AngryCreepers.FAST) ? 1.5 : name.equals(AngryCreepers.SLOW) ? 0.75 : 1.0;
            creeper.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED)
                .setBaseValue(0.25 * multiplier);
        }

        // Ракета ускоряется в сторону цели, которую выбирает настоящая AI-задача.
        LivingEntity target = creeper.getTarget();
        if (name.equals(AngryCreepers.ROCKET) && target != null && target.isAlive()) {
            double dx = target.getX() - creeper.getX();
            double dy = target.getBodyY(0.5) - creeper.getY();
            double dz = target.getZ() - creeper.getZ();
            double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (length > 0.001) creeper.setVelocity(dx / length * 0.75, dy / length * 0.75, dz / length * 0.75);
        }
    }

    // Дополнительные эффекты срабатывают в момент обычного взрыва.
    @Inject(method = "explode", at = @At("HEAD"))
    private void angryCreepers$specialExplosion(CallbackInfo ci) {
        CreeperEntity creeper = (CreeperEntity) (Object) this;
        if (creeper.getWorld().isClient) return;
        String name = creeper.getCustomName() == null ? "" : creeper.getCustomName().getString();
        BlockPos center = creeper.getBlockPos();
        World world = creeper.getWorld();

        if (name.equals(AngryCreepers.SPIDER)) {
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                if (x == 0 && z == 0) continue;
                BlockPos pos = center.add(x, 0, z);
                if (world.getBlockState(pos).isAir()) world.setBlockState(pos, Blocks.COBWEB.getDefaultState());
            }
        } else if (name.equals(AngryCreepers.TNT)) {
            BlockPos pos = world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, center);
            net.minecraft.entity.EntityType.TNT.spawn((net.minecraft.server.world.ServerWorld) world,
                pos, net.minecraft.entity.SpawnReason.TRIGGERED);
        }
    }
}
