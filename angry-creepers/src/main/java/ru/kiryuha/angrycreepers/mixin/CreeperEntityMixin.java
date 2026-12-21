
package ru.kiryuha.angrycreepers.mixin;

import net.minecraft.block.Blocks;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.GoalSelector;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import ru.kiryuha.angrycreepers.AngryCreepers;

@Mixin(CreeperEntity.class)
public abstract class CreeperEntityMixin {

    @Shadow @Final protected GoalSelector targetSelector;

    @Unique
    private String angryCreepers$getVariant() {
        CreeperEntity creeper = (CreeperEntity) (Object) this;
        return creeper.getCustomName() == null
                ? ""
                : creeper.getCustomName().getString();
    }

    @Inject(method = "initGoals", at = @At("TAIL"))
    private void angryCreepers$addTargets(CallbackInfo ci) {
        CreeperEntity creeper = (CreeperEntity) (Object) this;

        targetSelector.add(1, new ActiveTargetGoal<>(
                creeper,
                LivingEntity.class,
                10,
                true,
                false,
                entity -> entity.isAlive()
                        && !(entity instanceof CreeperEntity)
        ));
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void angryCreepers$movement(CallbackInfo ci) {
        CreeperEntity creeper = (CreeperEntity) (Object) this;
        String variant = angryCreepers$getVariant();

        var attribute = creeper.getAttributeInstance(
                EntityAttributes.GENERIC_MOVEMENT_SPEED
        );

        if (attribute != null) {
            if (variant.equals(AngryCreepers.FAST)) {
                attribute.setBaseValue(0.375);
            } else if (variant.equals(AngryCreepers.SLOW)) {
                attribute.setBaseValue(0.1875);
            } else {
                attribute.setBaseValue(0.25);
            }
        }

        if (variant.equals(AngryCreepers.ROCKET)) {
            LivingEntity target = creeper.getTarget();

            if (target != null && target.isAlive()) {
                double dx = target.getX() - creeper.getX();
                double dy = target.getEyeY() - creeper.getY();
                double dz = target.getZ() - creeper.getZ();

                double length = Math.sqrt(dx * dx + dy * dy + dz * dz);

                if (length > 0.001) {
                    creeper.setVelocity(
                            dx / length * 0.75,
                            dy / length * 0.75,
                            dz / length * 0.75
                    );
                    creeper.velocityModified = true;
                }
            }
        }
    }

    @Inject(method = "explode", at = @At("HEAD"))
    private void angryCreepers$specialExplosion(CallbackInfo ci) {
        CreeperEntity creeper = (CreeperEntity) (Object) this;

        if (creeper.getWorld().isClient) {
            return;
        }

        String variant = angryCreepers$getVariant();
        ServerWorld world = (ServerWorld) creeper.getWorld();
        BlockPos center = creeper.getBlockPos();

        if (variant.equals(AngryCreepers.SPIDER)) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    if (x == 0 && z == 0) continue;

                    BlockPos pos = center.add(x, 0, z);

                    if (world.getBlockState(pos).isAir()) {
                        world.setBlockState(
                                pos,
                                Blocks.COBWEB.getDefaultState()
                        );
                    }
                }
            }
        }

        if (variant.equals(AngryCreepers.TNT)) {
            BlockPos pos = world.getTopPosition(
                    Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,
                    center
            );

            var tnt = net.minecraft.entity.EntityType.TNT.create(
                    world,
                    net.minecraft.entity.SpawnReason.TRIGGERED
            );

            if (tnt != null) {
                tnt.refreshPositionAndAngles(
                        pos.getX() + 0.5,
                        pos.getY(),
                        pos.getZ() + 0.5,
                        0,
                        0
                );
                tnt.setFuse(80);
                tnt.ignite();
                world.spawnEntity(tnt);
            }
        }
    }
}
