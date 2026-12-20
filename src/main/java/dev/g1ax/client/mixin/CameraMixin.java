package dev.g1ax.client.mixin;

import dev.g1ax.StrikeType;
import dev.g1ax.client.ClientStrikeState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow private Vec3d pos;
	@Shadow private float pitch;
	@Shadow private float yaw;

	@Shadow protected abstract void setPos(double x, double y, double z);
	@Shadow protected abstract void setRotation(float yaw, float pitch);

	@Inject(method = "update", at = @At("TAIL"))
	private void g1axbeams$applyCameraFx(World area, Entity focusedEntity, boolean thirdPerson, boolean inverseView, float tickProgress, CallbackInfo ci) {
		float shake = ClientStrikeState.getShakeAmount();
		float t = ClientStrikeState.getGlobalTime(tickProgress);

		MinecraftClient client = MinecraftClient.getInstance();
		ClientStrikeState.ClientStrike strike = client.world != null
			? ClientStrikeState.getPrimaryStrike(client.world.getRegistryKey())
			: null;

		if (strike != null) {
			float st = (strike.ageTicks + tickProgress) / 20.0f;
			float imp = strike.type.impactTick / 20.0f;
			float dur = strike.type.durationTicks / 20.0f;
			if (st < dur * 0.92f) {
				Vec3d target = Vec3d.ofCenter(strike.origin);
				if (pos.distanceTo(target) < 260.0) {
					int variant = Math.floorMod((int) (strike.seed ^ (strike.seed >>> 32)), 3);
					double signX = variant == 1 ? -1.0 : 1.0;
					double signZ = variant == 2 ? -1.0 : 1.0;
					double yawBase = variant * 2.0943951;
					double bx = Math.cos(yawBase);
					double bz = Math.sin(yawBase);

					Vec3d cinePos;
					Vec3d lookAt;

					if (strike.type == StrikeType.TUNNEL) {
						if (st < imp) {
							float p = Math.min(1.0f, st / Math.max(imp, 0.1f));
							float fp = p * p;
							Vec3d arrow = target.add(bx * 62.0 * (1.0 - fp), 78.0 * (1.0 - fp) + 1.0, bz * 62.0 * (1.0 - fp));
							double side = variant == 2 ? -9.0 : 9.0;
							cinePos = arrow.add(bx * 18.0 - bz * side, 7.5, bz * 18.0 + bx * side);
							lookAt = arrow;
						} else if (st < imp + 4.8f) {
							float dp = (st - imp) / 4.8f;
							double depthY = Math.max(-52.0, -dp * 62.0);
							Vec3d drill = target.add(-bx * dp * 28.0, depthY, -bz * dp * 28.0);
							if (variant == 1) {
								cinePos = drill.add(bx * 15.0 + bz * 6.0, 4.5, bz * 15.0 - bx * 6.0);
							} else {
								cinePos = drill.add(bx * 13.0, 8.5, bz * 13.0);
							}
							lookAt = drill;
						} else {
							float post = st - (imp + 4.8f);
							cinePos = target.add(bx * (42.0 + post * 10.0), 28.0 + post * 6.0, bz * (42.0 + post * 10.0));
							lookAt = target.add(0.0, -10.0, 0.0);
						}
					} else if (st < imp * 0.3f) {
						float p = st / Math.max(imp * 0.3f, 0.1f);
						if (variant == 0) {
							cinePos = target.add(-48.0 * signX + p * 8.0 * signX, 54.0 - p * 6.0, 58.0 * signZ - p * 8.0 * signZ);
						} else if (variant == 1) {
							cinePos = target.add(52.0 * signX, 12.0 + p * 36.0, -44.0 * signZ);
						} else {
							cinePos = target.add(bx * 74.0, 68.0 - p * 12.0, bz * 74.0);
						}
						lookAt = target.add(0.0, 8.0, 0.0);
					} else if (st < imp * 0.72f) {
						float p = (st - imp * 0.3f) / Math.max(imp * 0.42f, 0.1f);
						switch (strike.type) {
							case STARFALL -> {
								float fallT = Math.max(0.0f, Math.min(1.0f, (st - 0.1f) / Math.max(imp - 0.1f, 0.1f)));
								float fp = (float) Math.pow(fallT, 1.35);
								Vec3d meteor = target.add(54.0 * (1.0 - fp), 132.0 * (1.0 - fp) + 2.0 * fp, -36.0 * (1.0 - fp));
								cinePos = meteor.add(24.0 * signX, 10.0, 26.0 * signZ);
								lookAt = target.lerp(meteor, 0.55);
							}
							case SINGULARITY -> {
								Vec3d core = target.add(0.0, 11.0, 0.0);
								cinePos = core.add((26.0 - p * 8.0) * signX, -7.0 + p * 4.0, (22.0 - p * 6.0) * signZ);
								lookAt = core;
							}
							case HELIOS -> {
								cinePos = target.add(bx * (22.0 + p * 8.0), variant == 2 ? 12.0 + p * 26.0 : 74.0 - p * 32.0, bz * (22.0 + p * 8.0));
								lookAt = target.add(0.0, 6.0, 0.0);
							}
							case CHRONO -> {
								cinePos = target.add(-30.0 * signX + p * 60.0 * signX, 8.0 + Math.sin(p * 3.14) * 5.0, 38.0 * signZ);
								lookAt = target.add(0.0, 6.0, 0.0);
							}
							case ADAPTATION -> {
								cinePos = target.add((28.0 - p * 10.0) * signX, variant == 1 ? 38.0 : 5.0, (28.0 - p * 6.0) * signZ);
								lookAt = target.add(0.0, 26.0, 0.0);
							}
							case SHRINE -> {
								cinePos = target.add(0.0, 3.5 + p * 6.0, 32.0 - p * 6.0);
								lookAt = target.add(0.0, 9.0, 0.0);
							}
							default -> {
								cinePos = target.add(-14.0 * signX + p * 28.0 * signX, 82.0, 44.0 * signZ);
								lookAt = target.add(0.0, 10.0, 0.0);
							}
						}
					} else if (st < imp + 1.0f) {
						float p = Math.max(0.0f, (st - imp * 0.72f) / Math.max(imp * 0.28f + 1.0f, 0.1f));
						double push = Math.max(0.0, st - imp) * 14.0;
						if (variant == 2) {
							cinePos = target.add(bx * 18.0, 64.0 + push * 0.8, bz * 18.0);
						} else {
							cinePos = target.add((36.0 + push) * signX, 5.5 + p * 4.5, (26.0 + push * 0.6) * signZ);
						}
						lookAt = target.add(0.0, strike.type == StrikeType.SINGULARITY ? 11.0 : strike.type == StrikeType.ADAPTATION ? 22.0 : strike.type == StrikeType.SHRINE ? 9.0 : 8.0, 0.0);
					} else {
						float post = st - (imp + 1.0f);
						cinePos = target.add((-48.0 - post * 9.0) * signX, 40.0 + post * 7.5, (-56.0 - post * 9.0) * signZ);
						lookAt = target.add(0.0, 12.0, 0.0);
					}

					float blendIn = Math.min(1.0f, st / 0.25f);
					float blendOut = Math.min(1.0f, Math.max(0.0f, (dur * 0.92f - st) / 0.55f));
					float blend = blendIn * blendOut;

					Vec3d finalPos = pos.lerp(cinePos, blend);
					setPos(finalPos.x, finalPos.y, finalPos.z);

					double dx = lookAt.x - finalPos.x;
					double dy = lookAt.y - finalPos.y;
					double dz = lookAt.z - finalPos.z;
					double horiz = Math.sqrt(dx * dx + dz * dz);
					float targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
					float targetPitch = (float) (-Math.toDegrees(Math.atan2(dy, Math.max(horiz, 0.001))));
					float dyaw = wrapDeg(targetYaw - yaw);
					setRotation(yaw + dyaw * blend, pitch + (targetPitch - pitch) * blend);
				}
			}
		} else if (ClientStrikeState.isAiming() && ClientStrikeState.getAimType() == StrikeType.STARFALL) {
			float blend = Math.min(1.0f, ClientStrikeState.getAimTime(tickProgress) / 0.85f);
			setPos(pos.x, pos.y + blend * blend * 10.0, pos.z);
		}

		if (shake > 0.001f) {
			float jYaw = (float) (Math.sin(t * 79.0) * 4.2 + Math.cos(t * 127.0) * 2.4) * shake;
			float jPitch = (float) (Math.cos(t * 97.0) * 3.6 + Math.sin(t * 141.0) * 2.0) * shake;
			setRotation(yaw + jYaw, Math.max(-90.0f, Math.min(90.0f, pitch + jPitch)));
		}
	}

	private static float wrapDeg(float deg) {
		while (deg > 180.0f) deg -= 360.0f;
		while (deg < -180.0f) deg += 360.0f;
		return deg;
	}
}
