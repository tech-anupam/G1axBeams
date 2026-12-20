package dev.g1ax.client.mixin;

import dev.g1ax.client.ClientStrikeState;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mouse.class)
public class MouseMixin {
	@Shadow private double cursorDeltaX;
	@Shadow private double cursorDeltaY;

	@Inject(method = "updateMouse", at = @At("HEAD"))
	private void g1axbeams$dampAimCursor(double timeDelta, CallbackInfo ci) {
		if (ClientStrikeState.isAiming()) {
			cursorDeltaX *= 0.42;
			cursorDeltaY *= 0.42;
		}
	}
}
