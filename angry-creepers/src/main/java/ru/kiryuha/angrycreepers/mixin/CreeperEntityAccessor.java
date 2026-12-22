package ru.kiryuha.angrycreepers.mixin;

import net.minecraft.entity.mob.CreeperEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(CreeperEntity.class)
public interface CreeperEntityAccessor {

    @Accessor("fuseTime")
    void angryCreepers$setFuseTime(int time);

    @Accessor("explosionRadius")
    void angryCreepers$setExplosionRadius(int radius);
}
