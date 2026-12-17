package com.serina.maidtweaks.mixin;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Runtime swap for dog-style landing: vanilla GroundPathNavigation + vanilla MoveControl. */
@Mixin(Mob.class)
public interface MobAccessor {
    @Accessor("navigation")
    PathNavigation maidtweaks$getNavigation();

    @Accessor("navigation")
    void maidtweaks$setNavigation(PathNavigation navigation);

    @Accessor("moveControl")
    MoveControl maidtweaks$getMoveControl();

    @Accessor("moveControl")
    void maidtweaks$setMoveControl(MoveControl moveControl);
}
