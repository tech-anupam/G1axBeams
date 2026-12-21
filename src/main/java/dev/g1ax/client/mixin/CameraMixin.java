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
			if (st < dur * 0.92f && !(strike.type == StrikeType.CHRONO && st > 2.4f && st < imp - 0.2f)) {
				Vec3d target = Vec3d.ofCenter(strike.origin);
				if (pos.distanceTo(target) < 280.0) {
					int variant = Math.floorMod((int) (strike.seed ^ (strike.seed >>> 32)), 3);
					double signX = variant == 1 ? -1.0 : 1.0;
					double signZ = variant == 2 ? -1.0 : 1.0;
					double yawBase = variant * 2.0943951;
					double bx = Math.cos(yawBase);
					double bz = Math.sin(yawBase);

					Vec3d cinePos;
					Vec3d lookAt;

					if (strike.type == StrikeType.SHRINE) {
						if (st < 1.4f) {
							float p = st / 1.4f;
							cinePos = target.add(Math.sin(p * 1.1) * 14.0, 2.8 + p * 6.5, 48.0 - p * 8.0);
							lookAt = target.add(0.0, 4.0 + p * 12.5, 14.5);
						} else if (st < 3.4f) {
							float p = (st - 1.4f) / 2.0f;
							double ang = 1.5708 - p * 1.25 * signX;
							double rad = 50.0;
							cinePos = target.add(Math.cos(ang) * rad, 12.0 + p * 12.0, Math.sin(ang) * rad + 6.0);
							lookAt = target.add(0.0, 12.0 + p * 6.0, 6.0);
						} else if (st < imp) {
							float p = (st - 3.4f) / Math.max(imp - 3.4f, 0.1f);
							double ang = (1.5708 - 1.25 * signX) - p * 1.75 * signX;
							double rad = 48.0 + p * 14.0;
							cinePos = target.add(Math.cos(ang) * rad, 24.0 + p * 22.0, Math.sin(ang) * rad);
							lookAt = target.add(0.0, 14.0 + p * 8.0, 0.0);
						} else if (st < imp + 2.8f) {
							float p = (st - imp) / 2.8f;
							cinePos = target.add(-52.0 * signX + p * 104.0 * signX, 14.0 + Math.sin(p * 3.14) * 14.0, 74.0);
							lookAt = target.add(0.0, 16.0, 2.0);
						} else {
							float post = st - (imp + 2.8f);
							cinePos = target.add(-68.0 * signX, 48.0 + post * 8.0, 78.0 + post * 10.0);
							lookAt = target.add(0.0, 14.0, 0.0);
						}
					} else if (strike.type == StrikeType.STARFALL) {
						if (st < 6.5f) {
							cinePos = target.add(-88.0, 130.0, 88.0);
							lookAt = target;
						} else if (st < 10.2f) {
							float p = (st - 6.5f) / 3.7f;
							float fp = (float) Math.pow(p * 0.48f, 1.32);
							Vec3d meteor = target.add(68.0 * (1.0 - fp), 165.0 * (1.0 - fp) + 2.0 * fp, -48.0 * (1.0 - fp));
							cinePos = meteor.add(32.0 * signX, 10.0, 34.0 * signZ);
							lookAt = target.lerp(meteor, 0.55);
						} else if (st < imp) {
							float p = (st - 10.2f) / Math.max(imp - 10.2f, 0.1f);
							cinePos = target.add(-48.0 * signX + p * 12.0 * signX, 4.5 + p * 3.0, 56.0 * signZ);
							lookAt = target.add(16.0 * (1.0 - p), 52.0 * (1.0 - p) + 8.0, -10.0 * (1.0 - p));
						} else if (st < imp + 2.8f) {
							float push = (st - imp) * 24.0f;
							cinePos = target.add((48.0 + push) * signX, 16.0 + push * 0.45, (48.0 + push) * signZ);
							lookAt = target.add(0.0, 14.0, 0.0);
						} else {
							float post = st - (imp + 2.8f);
							cinePos = target.add((-68.0 - post * 10.0) * signX, 52.0 + post * 10.0, (-72.0 - post * 10.0) * signZ);
							lookAt = target.add(0.0, 8.0, 0.0);
						}
					} else if (strike.type == StrikeType.TUNNEL) {
						if (st < imp) {
							float p = Math.min(1.0f, st / Math.max(imp, 0.1f));
							float fp = p * p;
							Vec3d arrow = target.add(bx * 68.0 * (1.0 - fp), 84.0 * (1.0 - fp) + 1.0, bz * 68.0 * (1.0 - fp));
							double side = variant == 2 ? -10.0 : 10.0;
							cinePos = arrow.add(bx * 20.0 - bz * side, 8.0, bz * 20.0 + bx * side);
							lookAt = arrow;
						} else if (st < imp + 5.2f) {
							float dp = (st - imp) / 5.2f;
							double depthY = Math.max(-62.0, -dp * 72.0);
							Vec3d drill = target.add(-bx * dp * 34.0, depthY, -bz * dp * 34.0);
							cinePos = variant == 1
								? drill.add(bx * 17.0 + bz * 7.0, 5.0, bz * 17.0 - bx * 7.0)
								: drill.add(bx * 15.0, 9.5, bz * 15.0);
							lookAt = drill;
						} else {
							float post = st - (imp + 5.2f);
							cinePos = target.add(bx * (48.0 + post * 12.0), 32.0 + post * 6.0, bz * (48.0 + post * 12.0));
							lookAt = target.add(0.0, -14.0, 0.0);
						}
					} else if (st < imp * 0.3f) {
						float p = st / Math.max(imp * 0.3f, 0.1f);
						if (strike.type == StrikeType.SHRINE) {
							cinePos = target.add(0.0, 2.5 + p * 3.0, 38.0 - p * 4.0);
							lookAt = target.add(0.0, 10.0, 0.0);
						} else if (variant == 0) {
							cinePos = target.add(-54.0 * signX + p * 10.0 * signX, 58.0 - p * 6.0, 66.0 * signZ - p * 8.0 * signZ);
							lookAt = target.add(0.0, 10.0, 0.0);
						} else if (variant == 1) {
							cinePos = target.add(58.0 * signX, 14.0 + p * 40.0, -50.0 * signZ);
							lookAt = target.add(0.0, 10.0, 0.0);
						} else {
							cinePos = target.add(bx * 82.0, 74.0 - p * 12.0, bz * 82.0);
							lookAt = target.add(0.0, 10.0, 0.0);
						}
					} else if (st < imp * 0.72f) {
						float p = (st - imp * 0.3f) / Math.max(imp * 0.42f, 0.1f);
						switch (strike.type) {
							case STARFALL -> {
								float fallT = Math.max(0.0f, Math.min(1.0f, (st - 0.1f) / Math.max(imp - 0.1f, 0.1f)));
								float fp = (float) Math.pow(fallT, 1.35);
								Vec3d meteor = target.add(58.0 * (1.0 - fp), 145.0 * (1.0 - fp) + 2.0 * fp, -40.0 * (1.0 - fp));
								cinePos = meteor.add(28.0 * signX, 12.0, 30.0 * signZ);
								lookAt = target.lerp(meteor, 0.52);
							}
							case SINGULARITY -> {
								Vec3d core = target.add(0.0, 22.0, 0.0);
								cinePos = core.add((56.0 - p * 20.0) * signX, -14.0 + p * 8.0, (46.0 - p * 14.0) * signZ);
								lookAt = core;
							}
							case HELIOS -> {
								cinePos = target.add(bx * (28.0 + p * 10.0), variant == 2 ? 14.0 + p * 32.0 : 82.0 - p * 36.0, bz * (28.0 + p * 10.0));
								lookAt = target.add(0.0, 8.0, 0.0);
							}
							case CHRONO -> {
								cinePos = target.add(-38.0 * signX + p * 76.0 * signX, 10.0 + Math.sin(p * 3.14) * 6.0, 44.0 * signZ);
								lookAt = target.add(0.0, 8.0, 0.0);
							}
							case SHRINE -> {
								cinePos = target.add(26.0 * signX - p * 14.0 * signX, 6.0 + p * 14.0, 34.0 - p * 10.0);
								lookAt = target.add(0.0, 12.0, 0.0);
							}
							default -> {
								cinePos = target.add(-18.0 * signX + p * 36.0 * signX, 90.0, 50.0 * signZ);
								lookAt = target.add(0.0, 10.0, 0.0);
							}
						}
					} else if (st < imp + 1.4f) {
						float p = Math.max(0.0f, (st - imp * 0.72f) / Math.max(imp * 0.28f + 1.4f, 0.1f));
						double push = Math.max(0.0, st - imp) * 20.0;
						if (strike.type == StrikeType.SINGULARITY) {
							cinePos = target.add((64.0 + push * 1.9) * signX, 20.0 + p * 18.0, (58.0 + push * 1.5) * signZ);
							lookAt = target.add(0.0, 20.0, 0.0);
						} else if (variant == 2) {
							cinePos = target.add(bx * 26.0, 74.0 + push * 0.9, bz * 26.0);
							lookAt = target.add(0.0, 8.0, 0.0);
						} else {
							cinePos = target.add((42.0 + push) * signX, 7.0 + p * 5.0, (32.0 + push * 0.7) * signZ);
							lookAt = target.add(0.0, strike.type == StrikeType.SHRINE ? 11.0 : 10.0, 0.0);
						}
					} else {
						float post = st - (imp + 1.4f);
						cinePos = target.add((-56.0 - post * 12.0) * signX, 46.0 + post * 9.0, (-64.0 - post * 12.0) * signZ);
						lookAt = target.add(0.0, strike.type == StrikeType.SHRINE ? 10.0 : 12.0, 0.0);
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
			float jYaw = (float) (Math.sin(t * 83.0) * 4.8 + Math.cos(t * 131.0) * 2.8) * shake;
			float jPitch = (float) (Math.cos(t * 101.0) * 4.2 + Math.sin(t * 149.0) * 2.4) * shake;
			setRotation(yaw + jYaw, Math.max(-90.0f, Math.min(90.0f, pitch + jPitch)));
		}
	}

	private static float wrapDeg(float deg) {
		while (deg > 180.0f) deg -= 360.0f;
		while (deg < -180.0f) deg += 360.0f;
		return deg;
	}
}
