package dev.g1ax.mixin;

import dev.g1ax.strike.StrikeManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import net.minecraft.world.chunk.BlockEntityTickInvoker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(World.class)
public class WorldMixin {
	@Redirect(
		method = "tickBlockEntities",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/chunk/BlockEntityTickInvoker;tick()V")
	)
	private void g1axbeams$freezeBlockEntity(BlockEntityTickInvoker invoker) {
		if ((Object) this instanceof ServerWorld sw && StrikeManager.isPositionFrozen(sw, invoker.getPos())) {
			return;
		}
		invoker.tick();
	}
}
