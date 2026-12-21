package dev.g1ax.client.mixin;

import dev.g1ax.client.ClientStrikeState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientWorld.class)
public class ClientWorldMixin {
	@Inject(method = "tickEntity", at = @At("HEAD"), cancellable = true)
	private void g1axbeams$freezeClientEntity(Entity entity, CallbackInfo ci) {
		if (ClientStrikeState.isEntityFrozenClient(entity)) {
			ci.cancel();
		}
	}
}
