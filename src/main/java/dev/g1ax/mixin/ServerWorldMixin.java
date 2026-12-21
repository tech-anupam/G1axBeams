package dev.g1ax.mixin;

import dev.g1ax.strike.StrikeManager;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.fluid.Fluid;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerWorld.class)
public class ServerWorldMixin {
	@Inject(method = "tickEntity", at = @At("HEAD"), cancellable = true)
	private void g1axbeams$freezeEntity(Entity entity, CallbackInfo ci) {
		if (StrikeManager.isEntityFrozen((ServerWorld) (Object) this, entity)) {
			ci.cancel();
		}
	}

	@Inject(method = "tickBlock", at = @At("HEAD"), cancellable = true)
	private void g1axbeams$freezeBlock(BlockPos pos, Block block, CallbackInfo ci) {
		if (StrikeManager.isPositionFrozen((ServerWorld) (Object) this, pos)) {
			ci.cancel();
		}
	}

	@Inject(method = "tickFluid", at = @At("HEAD"), cancellable = true)
	private void g1axbeams$freezeFluid(BlockPos pos, Fluid fluid, CallbackInfo ci) {
		if (StrikeManager.isPositionFrozen((ServerWorld) (Object) this, pos)) {
			ci.cancel();
		}
	}
}
