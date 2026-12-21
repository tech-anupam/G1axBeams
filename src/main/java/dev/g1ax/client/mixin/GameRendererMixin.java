package dev.g1ax.client.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import dev.g1ax.client.ClientStrikeState;
import dev.g1ax.client.G1axPostRenderer;
import dev.g1ax.client.SukunaMeshRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.memory.ObjectAllocator;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
	@Redirect(
		method = "renderWorld",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/render/WorldRenderer;render(Lnet/minecraft/client/util/memory/ObjectAllocator;Lnet/minecraft/client/render/RenderTickCounter;ZLnet/minecraft/client/render/Camera;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V"
		)
	)
	private void g1axbeams$afterWorldRender(
		WorldRenderer instance,
		ObjectAllocator allocator,
		RenderTickCounter tickCounter,
		boolean renderBlockOutline,
		Camera camera,
		Matrix4f positionMatrix,
		Matrix4f projectionMatrix,
		Matrix4f cullProjectionMatrix,
		GpuBufferSlice fog,
		Vector4f fogColor,
		boolean shouldRenderSky
	) {
		instance.render(allocator, tickCounter, renderBlockOutline, camera, positionMatrix, projectionMatrix, cullProjectionMatrix, fog, fogColor, shouldRenderSky);
		float tickDelta = tickCounter.getTickProgress(true);
		SukunaMeshRenderer.render(camera, projectionMatrix, tickDelta);
		G1axPostRenderer.render(camera, projectionMatrix, tickDelta);
	}

	@Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
	private void g1axbeams$hideHandInCinema(float tickProgress, boolean sleeping, Matrix4f positionMatrix, CallbackInfo ci) {
		if (ClientStrikeState.isCinemaActive()) {
			ci.cancel();
		}
	}

	@Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
	private void g1axbeams$fovKick(Camera camera, float tickDelta, boolean changingFov, CallbackInfoReturnable<Float> cir) {
		if (!changingFov) {
			return;
		}
		float offset = ClientStrikeState.getFovOffset(tickDelta);
		if (Math.abs(offset) > 0.01f) {
			float next = Math.max(25.0f, Math.min(130.0f, cir.getReturnValue() + offset));
			cir.setReturnValue(next);
		}
	}
}
