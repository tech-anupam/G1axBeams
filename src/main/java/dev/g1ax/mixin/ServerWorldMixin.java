package dev.g1ax.mixin;

import dev.g1ax.strike.StrikeManager;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.FluidState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerWorld.class)
public class ServerWorldMixin {
	@Inject(method = "tickEntity", at = @At("HEAD"), cancellable = true)
	private void g1axbeams$freezeEntity(Entity entity, CallbackInfo ci) {
		if (StrikeManager.isEntityFrozen((ServerWorld) (Object) this, entity)) {
			ci.cancel();
		}
	}

	@Inject(method = "tickPassenger", at = @At("HEAD"), cancellable = true)
	private void g1axbeams$freezePassenger(Entity vehicle, Entity passenger, CallbackInfo ci) {
		if (StrikeManager.isEntityFrozen((ServerWorld) (Object) this, passenger)) {
			ci.cancel();
		}
	}

	@Inject(method = "tickBlock", at = @At("HEAD"), cancellable = true)
	private void g1axbeams$freezeBlock(BlockPos pos, Block block, CallbackInfo ci) {
		ServerWorld sw = (ServerWorld) (Object) this;
		if (StrikeManager.isPositionFrozen(sw, pos)) {
			if (!sw.getBlockTickScheduler().isQueued(pos, block)) {
				sw.scheduleBlockTick(pos, block, 2);
			}
			ci.cancel();
		}
	}

	@Inject(method = "tickFluid", at = @At("HEAD"), cancellable = true)
	private void g1axbeams$freezeFluid(BlockPos pos, Fluid fluid, CallbackInfo ci) {
		ServerWorld sw = (ServerWorld) (Object) this;
		if (StrikeManager.isPositionFrozen(sw, pos)) {
			if (!sw.getFluidTickScheduler().isQueued(pos, fluid)) {
				sw.scheduleFluidTick(pos, fluid, 2);
			}
			ci.cancel();
		}
	}

	@Inject(method = "addSyncedBlockEvent", at = @At("HEAD"), cancellable = true)
	private void g1axbeams$freezeBlockEvent(BlockPos pos, Block block, int type, int data, CallbackInfo ci) {
		if (StrikeManager.isPositionFrozen((ServerWorld) (Object) this, pos)) {
			ci.cancel();
		}
	}

	@Inject(method = "tickIceAndSnow", at = @At("HEAD"), cancellable = true)
	private void g1axbeams$freezeIceAndSnow(BlockPos pos, CallbackInfo ci) {
		if (StrikeManager.isPositionFrozen((ServerWorld) (Object) this, pos)) {
			ci.cancel();
		}
	}

	@Redirect(
		method = "tickChunk",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/block/BlockState;randomTick(Lnet/minecraft/server/world/ServerWorld;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/math/random/Random;)V")
	)
	private void g1axbeams$freezeRandomBlockTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
		if (!StrikeManager.isPositionFrozen(world, pos)) {
			state.randomTick(world, pos, random);
		}
	}

	@Redirect(
		method = "tickChunk",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/fluid/FluidState;onRandomTick(Lnet/minecraft/server/world/ServerWorld;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/math/random/Random;)V")
	)
	private void g1axbeams$freezeRandomFluidTick(FluidState state, ServerWorld world, BlockPos pos, Random random) {
		if (!StrikeManager.isPositionFrozen(world, pos)) {
			state.onRandomTick(world, pos, random);
		}
	}
}
