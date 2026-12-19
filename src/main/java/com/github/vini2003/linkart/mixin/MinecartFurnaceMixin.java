package com.github.vini2003.linkart.mixin;

import com.github.vini2003.linkart.api.LinkartEmuMotor;
import com.github.vini2003.linkart.utility.TrainControl;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.MinecartFurnace;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Inside a linked consist a furnace minecart becomes an EMU motor unit:
 * its vanilla push vector is suppressed and TrainControl alone decides both
 * thrust and fuel consumption. Standalone furnace carts remain vanilla.
 */
@Mixin(MinecartFurnace.class)
public abstract class MinecartFurnaceMixin implements LinkartEmuMotor {
    @Shadow private int fuel;
    @Shadow public double xPush;
    @Shadow public double zPush;

    @Shadow protected abstract void setHasFuel(boolean hasFuel);

    @Unique private boolean linkartemu$managedThisTick;

    @Inject(method = "tick", at = @At("HEAD"))
    private void linkartemu$beforeTick(CallbackInfo ci) {
        MinecartFurnace self = (MinecartFurnace) (Object) this;
        this.linkartemu$managedThisTick = self.level() instanceof ServerLevel && TrainControl.isManagedMotor(self);
        if (this.linkartemu$managedThisTick) {
            // Vanilla always decrements fuel once for an active cart. Add one back before super.tick()
            // so the vanilla decrement restores our controller-owned value instead of burning fuel.
            this.fuel = this.fuel + 1;
            this.xPush = 0.0D;
            this.zPush = 0.0D;
        }
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void linkartemu$afterTick(CallbackInfo ci) {
        if (this.linkartemu$managedThisTick) {
            this.xPush = 0.0D;
            this.zPush = 0.0D;
            this.setHasFuel(this.fuel > 0);
        }
    }

    @Override
    public int linkartemu$getFuelUnits() {
        return this.fuel;
    }

    @Override
    public void linkartemu$setFuelUnits(int fuelUnits) {
        this.fuel = Math.max(0, Math.min(32000, fuelUnits));
        this.setHasFuel(this.fuel > 0);
        if (this.fuel <= 0) {
            this.xPush = 0.0D;
            this.zPush = 0.0D;
        }
    }
}
