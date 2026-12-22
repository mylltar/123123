
package ru.kiryuha.angrycreepers.mixin;

import net.minecraft.block.Blocks;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import ru.kiryuha.angrycreepers.AngryCreepers;

import java.util.Random;
import java.util.UUID;

@Mixin(CreeperEntity.class)
public abstract class CreeperEntityMixin {

    @Unique
    private static final Random angryCreepers$random = new Random();

    @Unique
    private UUID angryCreepers$lastRocketTarget = null;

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

        MobEntityAccessor accessor = (MobEntityAccessor) creeper;

        accessor.angryCreepers$getTargetSelector().add(
                1,
                new ActiveTargetGoal<>(
                        creeper,
                        LivingEntity.class,
                        10,
                        true,
                        false,
                        entity -> entity.isAlive()
                                && !(entity instanceof CreeperEntity)
                )
        );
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

            if (target instanceof PlayerEntity player) {
                UUID targetId = player.getUuid();

                if (!targetId.equals(angryCreepers$lastRocketTarget)) {
                    if (!creeper.getWorld().isClient) {
                        player.getWorld().playSound(
                                null,
                                player.getX(),
                                player.getY(),
                                player.getZ(),
                                SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH,
                                SoundCategory.HOSTILE,
                                1.0F,
                                1.0F
                        );
                    }

                    angryCreepers$lastRocketTarget = targetId;
                }
            } else {
                angryCreepers$lastRocketTarget = null;
            }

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
        } else {
            angryCreepers$lastRocketTarget = null;
        }
    }

    // Уменьшаем радиус взрыва ракеты
    @Inject(method = "explode", at = @At("HEAD"))
    private void angryCreepers$rocketExplosion(CallbackInfo ci) {
    CreeperEntity creeper = (CreeperEntity) (Object) this;

    if (angryCreepers$getVariant().equals(AngryCreepers.ROCKET)) {
        ((CreeperEntityAccessor) creeper)
                .angryCreepers$setExplosionRadius(1);
    }
}

    @Inject(method = "explode", at = @At("TAIL"))
    private void angryCreepers$specialExplosion(CallbackInfo ci) {
        CreeperEntity creeper = (CreeperEntity) (Object) this;

        if (creeper.getWorld().isClient) {
            return;
        }

        String variant = angryCreepers$getVariant();
        ServerWorld world = (ServerWorld) creeper.getWorld();
        BlockPos center = creeper.getBlockPos();

        // Паук: паутина после взрыва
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

        // TNT-крипер: дополнительный TNT с фитилём 2 секунды
        if (variant.equals(AngryCreepers.TNT)) {
            BlockPos pos = world.getTopPosition(
                    Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,
                    center
            );

            var tnt = net.minecraft.entity.EntityType.TNT.create(world);

            if (tnt != null) {
                tnt.refreshPositionAndAngles(
                        pos.getX() + 0.5,
                        pos.getY(),
                        pos.getZ() + 0.5,
                        0,
                        0
                );

                tnt.setFuse(40);
                world.spawnEntity(tnt);
            }
        }

        // Курьер: сундук со случайной добычей
        if (variant.equals(AngryCreepers.COURIER)) {
            BlockPos chestPos = world.getTopPosition(
                    Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,
                    center
            );

            if (world.getBlockState(chestPos).isAir()
                    && world.setBlockState(
                            chestPos,
                            Blocks.CHEST.getDefaultState()
                    )) {

                if (world.getBlockEntity(chestPos)
                        instanceof ChestBlockEntity chest) {

                    net.minecraft.item.Item[] loot = {
                            Items.IRON_INGOT,
                            Items.GOLD_INGOT,
                            Items.EMERALD,
                            Items.DIAMOND,
                            Items.BREAD,
                            Items.COOKED_BEEF,
                            Items.ARROW,
                            Items.EXPERIENCE_BOTTLE,
                            Items.ENDER_PEARL,
                            Items.OBSIDIAN,
                            Items.GOLDEN_APPLE,
                            Items.COPPER_INGOT
                    };

                    boolean[] usedSlots = new boolean[27];

                    for (int i = 0; i < 8; i++) {
                        int slot;

                        do {
                            slot = angryCreepers$random.nextInt(27);
                        } while (usedSlots[slot]);

                        usedSlots[slot] = true;

                        net.minecraft.item.Item item =
                                loot[angryCreepers$random.nextInt(loot.length)];

                        int amount = 1 + angryCreepers$random.nextInt(4);

                        chest.setStack(
                                slot,
                                new ItemStack(item, amount)
                        );
                    }

                    chest.markDirty();
                }
            }
        }
    }
}
