package dev.g1ax.client;

import dev.g1ax.StrikeType;
import dev.g1ax.item.BeamDesignatorItem;
import dev.g1ax.strike.ActiveStrike;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.Iterator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class ClientStrikeState {
	public static final class ClientStrike {
		public final int uid;
		public final StrikeType type;
		public BlockPos origin;
		public final RegistryKey<World> dimension;
		public final long seed;
		public final int lockedEntityId;
		public int ageTicks;
		public boolean impactTriggered;
		public int tempestMask;

		public ClientStrike(int uid, StrikeType type, BlockPos origin, RegistryKey<World> dimension, long seed, int lockedEntityId) {
			this.uid = uid;
			this.type = type;
			this.origin = origin;
			this.dimension = dimension;
			this.seed = seed;
			this.lockedEntityId = lockedEntityId;
		}
	}

	private static final List<ClientStrike> STRIKES = new CopyOnWriteArrayList<>();
	private static int aimTicks = 0;
	private static StrikeType aimType = StrikeType.STARFALL;
	private static boolean aiming = false;
	private static boolean aimHit = false;
	private static BlockPos aimBlock = BlockPos.ORIGIN;
	private static int aimEntityId = -1;
	private static float aimDanger = 0.0f;
	private static int dangerHeartbeat = 0;
	private static float trauma = 0.0f;
	private static float flash = 0.0f;
	private static float impactFrame = 0.0f;
	private static float chroma = 0.0f;
	private static float fovKick = 0.0f;
	private static float cinemaBars = 0.0f;
	private static boolean cinemaActive = false;
	private static int fireCooldown = 0;
	private static long globalTick = 0;

	public static void addStrike(int uid, StrikeType type, BlockPos pos, RegistryKey<World> dim, long seed, int lockedEntityId) {
		STRIKES.add(new ClientStrike(uid, type, pos.toImmutable(), dim, seed, lockedEntityId));
	}

	public static void clear() {
		STRIKES.clear();
		trauma = 0.0f;
		flash = 0.0f;
		impactFrame = 0.0f;
		chroma = 0.0f;
		fovKick = 0.0f;
		cinemaBars = 0.0f;
		cinemaActive = false;
	}

	public static void onLocalFire(StrikeType type, BlockPos pos) {
		fireCooldown = 12;
		trauma = Math.min(1.0f, trauma + 0.35f);
		fovKick += 10.0f;
	}

	public static boolean canFire() {
		return fireCooldown <= 0;
	}

	public static void tick(MinecraftClient client) {
		globalTick++;
		if (fireCooldown > 0) {
			fireCooldown--;
		}
		if (client.world == null || client.player == null) {
			clear();
			aiming = false;
			aimTicks = 0;
			return;
		}

		boolean isAimItem = client.player.isUsingItem() && client.player.getActiveItem().getItem() instanceof BeamDesignatorItem;
		if (isAimItem) {
			BeamDesignatorItem item = (BeamDesignatorItem) client.player.getActiveItem().getItem();
			if (!aiming || aimType != item.getStrikeType()) {
				aimTicks = 0;
				aimType = item.getStrikeType();
			}
			aiming = true;
			aimTicks++;
			updateAimRaycast(client, 1.0f);
			if (aimHit) {
				spawnAimParticles(client);
			}
			updateAimDanger(client);
		} else {
			aiming = false;
			aimTicks = 0;
			aimHit = false;
			aimEntityId = -1;
			aimDanger = 0.0f;
			dangerHeartbeat = 0;
		}

		trauma = Math.max(0.0f, trauma - 0.025f);
		flash = Math.max(0.0f, flash - 0.18f);
		impactFrame = Math.max(0.0f, impactFrame - 0.48f);
		chroma = Math.max(0.0f, chroma - 0.0024f);
		fovKick *= 0.87f;

		RegistryKey<World> currentDim = client.world.getRegistryKey();
		Vec3d playerPos = client.player.getEntityPos();
		boolean anyCinema = false;
		Iterator<ClientStrike> it = STRIKES.iterator();
		while (it.hasNext()) {
			ClientStrike s = it.next();
			if (s.dimension != currentDim) {
				STRIKES.remove(s);
				continue;
			}
			s.ageTicks++;
			if (!s.impactTriggered && s.lockedEntityId >= 0) {
				Entity tracked = client.world.getEntityById(s.lockedEntityId);
				if (tracked != null && tracked.isAlive()) {
					s.origin = tracked.getBlockPos().toImmutable();
				}
			}
			double dist = playerPos.distanceTo(Vec3d.ofCenter(s.origin));
			boolean chronoWalk = s.type == StrikeType.CHRONO && s.ageTicks > 48 && s.ageTicks < s.type.impactTick - 4;
			if (!chronoWalk && dist < 280.0 && s.ageTicks < s.type.durationTicks * 0.92f) {
				anyCinema = true;
			}
			float distScale = (float) Math.max(0.4, Math.min(1.0, 130.0 / Math.max(dist, 24.0)));

			spawnStrikeParticles(client, s);

			if (!s.impactTriggered && s.ageTicks >= s.type.impactTick) {
				s.impactTriggered = true;
				boolean isHole = s.type == StrikeType.SINGULARITY;
				flash = Math.max(flash, (isHole ? 0.82f : 0.72f) * distScale);
				impactFrame = 1.0f;
				chroma = Math.max(chroma, (isHole ? 0.055f : 0.038f) * distScale);
				trauma = Math.min(1.0f, trauma + (isHole ? 1.25f : 1.0f) * distScale);
				fovKick = Math.min(34.0f, fovKick + (isHole ? 30.0f : 22.0f) * distScale);
				spawnImpactBurst(client, s);
			}

			if (s.type == StrikeType.TEMPEST) {
				int[] hits = {40, 62, 84, 106, 128};
				for (int i = 0; i < hits.length; i++) {
					if (s.ageTicks >= hits[i] && (s.tempestMask & (1 << i)) == 0) {
						s.tempestMask |= (1 << i);
						flash = Math.max(flash, 0.55f * distScale);
						chroma = Math.max(chroma, 0.025f * distScale);
						trauma = Math.min(1.0f, trauma + 0.65f * distScale);
						fovKick = Math.min(24.0f, fovKick + 12.0f * distScale);
						spawnTempestBurst(client, s, i);
					}
				}
			}

			if (s.type == StrikeType.SHRINE && s.ageTicks >= s.type.impactTick && s.ageTicks % 5 == 0) {
				trauma = Math.min(1.0f, trauma + 0.38f * distScale);
				chroma = Math.max(chroma, 0.022f * distScale);
			}

			if (s.ageTicks >= s.type.durationTicks) {
				STRIKES.remove(s);
			}
		}

		cinemaActive = anyCinema;
		float barTarget = anyCinema ? 1.0f : 0.0f;
		cinemaBars += (barTarget - cinemaBars) * 0.22f;
	}

	private static void spawnAimParticles(MinecraftClient client) {
		if (client.world == null) {
			return;
		}
		double cx = aimBlock.getX() + 0.5;
		double cy = aimBlock.getY() + 1.0;
		double cz = aimBlock.getZ() + 0.5;
		double t = globalTick * 0.25;
		switch (aimType) {
			case STARFALL -> {
				for (int i = 0; i < 6; i++) {
					double a = t + i * 1.047197;
					double r = 9.0 + Math.sin(t * 1.8) * 3.0;
					client.world.addParticleClient(ParticleTypes.FLAME, cx + Math.cos(a) * r, cy + 0.3, cz + Math.sin(a) * r, 0.0, 0.24, 0.0);
				}
				client.world.addParticleClient(ParticleTypes.CAMPFIRE_COSY_SMOKE, cx, cy + 1.2, cz, 0.0, 0.22, 0.0);
			}
			case SINGULARITY -> {
				for (int i = 0; i < 8; i++) {
					double a = t * 1.9 + i * 0.785398;
					double r = 13.0;
					double x = cx + Math.cos(a) * r;
					double z = cz + Math.sin(a) * r;
					client.world.addParticleClient(ParticleTypes.REVERSE_PORTAL, x, cy + 3.5, z, (cx - x) * 0.11, 0.05, (cz - z) * 0.11);
				}
			}
			case HELIOS -> {
				for (int i = 0; i < 6; i++) {
					double a = t * 1.1 + i * 1.047197;
					double r = 16.0;
					client.world.addParticleClient(ParticleTypes.END_ROD, cx + Math.cos(a) * r, cy + 0.5 + (globalTick % 18) * 0.7, cz + Math.sin(a) * r, 0.0, 0.28, 0.0);
				}
			}
			case CHRONO -> {
				for (int i = 0; i < 6; i++) {
					double a = t * 0.8 + i * 1.047197;
					double r = 14.0;
					client.world.addParticleClient(ParticleTypes.SNOWFLAKE, cx + Math.cos(a) * r, cy + 2.2, cz + Math.sin(a) * r, 0.0, 0.0, 0.0);
				}
			}
			case TEMPEST -> {
				for (int i = 0; i < 5; i++) {
					double sx = cx + tempestOffsetX(42L, i);
					double sz = cz + tempestOffsetZ(42L, i);
					client.world.addParticleClient(ParticleTypes.ELECTRIC_SPARK, sx, cy + 0.8 + (globalTick % 8) * 0.5, sz, 0.0, 0.25, 0.0);
				}
			}
			case TUNNEL -> {
				for (int i = 0; i < 6; i++) {
					double a = t * 2.2 + i * 1.047197;
					client.world.addParticleClient(ParticleTypes.FLAME, cx + Math.cos(a) * 5.0, cy + 0.5 + i * 1.0, cz + Math.sin(a) * 5.0, 0.0, 0.25, 0.0);
				}
			}
			case SHRINE -> {
				for (int i = 0; i < 8; i++) {
					double a = t * 0.65 + i * 0.785398;
					client.world.addParticleClient(i % 2 == 0 ? ParticleTypes.FLAME : ParticleTypes.CAMPFIRE_COSY_SMOKE, cx + Math.cos(a) * 16.0, cy + 1.0, cz + Math.sin(a) * 16.0, 0.0, 0.22, 0.0);
				}
			}
		}
	}

	private static void spawnStrikeParticles(MinecraftClient client, ClientStrike s) {
		if (client.world == null) {
			return;
		}
		double cx = s.origin.getX() + 0.5;
		double cy = s.origin.getY() + 0.5;
		double cz = s.origin.getZ() + 0.5;
		float t = s.ageTicks / 20.0f;
		float imp = s.type.impactTick / 20.0f;
		switch (s.type) {
			case STARFALL -> {
				if (t >= 6.5f && t < imp) {
					float fallT = Math.max(0.0f, Math.min(1.0f, (t - 6.5f) / Math.max(imp - 6.5f, 0.1f)));
					float p = (float) Math.pow(fallT, 1.32);
					double mx = cx + 68.0 * (1.0 - p);
					double my = cy + 165.0 * (1.0 - p) + 2.0 * p;
					double mz = cz - 48.0 * (1.0 - p);
					for (int i = 0; i < 24; i++) {
						double ox = (client.world.random.nextDouble() - 0.5) * 14.0;
						double oy = (client.world.random.nextDouble() - 0.5) * 14.0;
						double oz = (client.world.random.nextDouble() - 0.5) * 14.0;
						client.world.addParticleClient(i % 3 == 0 ? ParticleTypes.LAVA : ParticleTypes.FLAME, mx + ox, my + oy, mz + oz, 0.18, 0.4, -0.12);
						if (i % 2 == 0) {
							client.world.addParticleClient(ParticleTypes.CAMPFIRE_COSY_SMOKE, mx + ox * 1.5, my + oy * 1.5, mz + oz * 1.5, 0.1, 0.24, -0.06);
						}
					}
				} else if (t >= imp) {
					for (int i = 0; i < 16; i++) {
						double a = client.world.random.nextDouble() * Math.PI * 2.0;
						double r = client.world.random.nextDouble() * 24.0;
						client.world.addParticleClient(i % 2 == 0 ? ParticleTypes.FLAME : ParticleTypes.CAMPFIRE_COSY_SMOKE, cx + Math.cos(a) * r, cy + 2.0 + client.world.random.nextDouble() * 18.0, cz + Math.sin(a) * r, Math.cos(a) * 0.35, 0.55, Math.sin(a) * 0.35);
					}
				}
			}
			case SINGULARITY -> {
				double coreY = cy + 22.0;
				if (t < imp) {
					float prog = t / Math.max(imp, 0.1f);
					boolean shrink = t > imp - 2.1f;
					double r = shrink ? Math.max(1.8, 22.0 * (imp - t) / 2.1) : 34.0 * (1.0 - prog * 0.45);
					for (int i = 0; i < 28; i++) {
						double a = t * (shrink ? 14.0 : 5.5) + i * (Math.PI * 2.0 / 28.0);
						double rr = r + (i % 3) * 4.0;
						double px = cx + Math.cos(a) * rr;
						double py = coreY + Math.sin(a * 2.0 + t * 4.0) * 8.0;
						double pz = cz + Math.sin(a) * rr;
						client.world.addParticleClient(i % 3 == 0 ? ParticleTypes.END_ROD : ParticleTypes.REVERSE_PORTAL, px, py, pz, (cx - px) * 0.2, (coreY - py) * 0.2, (cz - pz) * 0.2);
					}
				}
			}
			case HELIOS -> {
				if (t < imp) {
					float prog = t / Math.max(imp, 0.1f);
					double r = s.type.radius * (1.0 - prog * 0.65);
					for (int i = 0; i < 14; i++) {
						double a = Math.pow(prog, 2.2) * 14.0 + i * (Math.PI / 7.0);
						double px = cx + Math.cos(a) * r;
						double pz = cz + Math.sin(a) * r;
						client.world.addParticleClient(i % 2 == 0 ? ParticleTypes.END_ROD : ParticleTypes.FLAME, px, cy + 1.0 + client.world.random.nextDouble() * 42.0, pz, 0.0, 0.4, 0.0);
					}
				} else {
					for (int i = 0; i < 18; i++) {
						double a = t * 11.0 + i * 0.35;
						double r = 8.0 + client.world.random.nextDouble() * 6.0;
						client.world.addParticleClient(i % 2 == 0 ? ParticleTypes.END_ROD : ParticleTypes.FLAME, cx + Math.cos(a) * r, cy + client.world.random.nextDouble() * 70.0, cz + Math.sin(a) * r, 0.0, 0.65, 0.0);
					}
				}
			}
			case CHRONO -> {
				if (t < imp) {
					for (int i = 0; i < 18; i++) {
						double theta = client.world.random.nextDouble() * Math.PI * 2.0;
						double phi = client.world.random.nextDouble() * Math.PI * 0.5;
						double r = s.type.radius;
						client.world.addParticleClient(i % 2 == 0 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SNOWFLAKE, cx + Math.cos(theta) * Math.sin(phi) * r, cy + Math.cos(phi) * r, cz + Math.sin(theta) * Math.sin(phi) * r, 0.0, 0.0, 0.0);
					}
				}
			}
			case TEMPEST -> {
				for (int i = 0; i < 14; i++) {
					double a = t * 4.2 + i * (Math.PI / 7.0);
					client.world.addParticleClient(ParticleTypes.ELECTRIC_SPARK, cx + Math.cos(a) * 28.0, cy + 54.0, cz + Math.sin(a) * 28.0, 0.0, -0.45, 0.0);
				}
			}
			case TUNNEL -> {
				int variant = Math.floorMod((int) (s.seed ^ (s.seed >>> 32)), 3);
				double yawBase = variant * 2.0943951;
				double bx = Math.cos(yawBase);
				double bz = Math.sin(yawBase);
				if (t < imp) {
					float p = Math.min(1.0f, t / Math.max(imp, 0.1f));
					float fp = p * p;
					double ax = cx + bx * 68.0 * (1.0 - fp);
					double ay = cy + 84.0 * (1.0 - fp) + 1.0;
					double az = cz + bz * 68.0 * (1.0 - fp);
					for (int i = 0; i < 16; i++) {
						double a = t * 26.0 + i * 0.4;
						client.world.addParticleClient(i % 2 == 0 ? ParticleTypes.END_ROD : ParticleTypes.FLAME, ax + Math.cos(a) * 2.8, ay + Math.sin(a) * 2.8, az + Math.sin(a) * 2.8, 0.0, 0.1, 0.0);
					}
				} else if (t < imp + 5.2f) {
					float dp = (t - imp) / 5.2f;
					double dx = cx - bx * dp * 34.0;
					double dy = cy - dp * 72.0;
					double dz = cz - bz * dp * 34.0;
					for (int i = 0; i < 20; i++) {
						double a = client.world.random.nextDouble() * Math.PI * 2.0;
						client.world.addParticleClient(i % 3 == 0 ? ParticleTypes.LAVA : ParticleTypes.FLAME, dx + Math.cos(a) * 4.5, dy + 1.5, dz + Math.sin(a) * 4.5, Math.cos(a) * 0.65, 0.95, Math.sin(a) * 0.65);
					}
					trauma = Math.min(1.0f, Math.max(trauma, 0.6f));
				}
			}
			case SHRINE -> {
				double sz = cz + 11.5;
				if (t < 2.5f) {
					for (int i = 0; i < 20; i++) {
						double a = t * 5.0 + i * (Math.PI * 2.0 / 20.0);
						double r = 2.0 + t * 18.0;
						client.world.addParticleClient(i % 2 == 0 ? ParticleTypes.FLAME : ParticleTypes.CAMPFIRE_COSY_SMOKE, cx + Math.cos(a) * r, cy + 0.5, sz + Math.sin(a) * r, Math.cos(a) * 0.35, 0.18, Math.sin(a) * 0.35);
					}
				}
				for (int i = 0; i < 22; i++) {
					double a = client.world.random.nextDouble() * Math.PI * 2.0;
					double r = 8.0 + client.world.random.nextDouble() * 44.0;
					double y = cy + client.world.random.nextDouble() * 32.0;
					client.world.addParticleClient(i % 3 == 0 ? ParticleTypes.FLAME : ParticleTypes.CAMPFIRE_COSY_SMOKE, cx + Math.cos(a) * r, y, cz + Math.sin(a) * r, 0.0, 0.18, 0.0);
				}
			}
		}
	}

	private static void spawnImpactBurst(MinecraftClient client, ClientStrike s) {
		if (client.world == null) {
			return;
		}
		double cx = s.origin.getX() + 0.5;
		double cy = s.origin.getY() + 2.0;
		double cz = s.origin.getZ() + 0.5;
		int count = s.type == StrikeType.SINGULARITY ? 140 : 100;
		for (int i = 0; i < count; i++) {
			double a = client.world.random.nextDouble() * Math.PI * 2.0;
			double sp = 0.8 + client.world.random.nextDouble() * 2.4;
			double vy = 0.35 + client.world.random.nextDouble() * 1.8;
			var pt = switch (s.type) {
				case STARFALL -> i % 3 == 0 ? ParticleTypes.LAVA : ParticleTypes.FLAME;
				case SINGULARITY -> i % 2 == 0 ? ParticleTypes.END_ROD : ParticleTypes.REVERSE_PORTAL;
				case HELIOS -> i % 2 == 0 ? ParticleTypes.END_ROD : ParticleTypes.FLAME;
				case CHRONO -> i % 2 == 0 ? ParticleTypes.SNOWFLAKE : ParticleTypes.SOUL_FIRE_FLAME;
				case TEMPEST -> ParticleTypes.ELECTRIC_SPARK;
				case TUNNEL -> i % 2 == 0 ? ParticleTypes.FLAME : ParticleTypes.END_ROD;
				case SHRINE -> i % 2 == 0 ? ParticleTypes.FLAME : ParticleTypes.CAMPFIRE_COSY_SMOKE;
			};
			client.world.addParticleClient(pt, cx, cy + (s.type == StrikeType.SINGULARITY ? 16.0 : 0.0), cz, Math.cos(a) * sp, vy, Math.sin(a) * sp);
		}
	}

	private static void spawnTempestBurst(MinecraftClient client, ClientStrike s, int index) {
		if (client.world == null) {
			return;
		}
		double sx = s.origin.getX() + 0.5 + tempestOffsetX(s.seed, index);
		double sy = s.origin.getY() + 1.0;
		double sz = s.origin.getZ() + 0.5 + tempestOffsetZ(s.seed, index);
		for (int i = 0; i < 65; i++) {
			double a = client.world.random.nextDouble() * Math.PI * 2.0;
			double sp = 0.5 + client.world.random.nextDouble() * 1.6;
			client.world.addParticleClient(ParticleTypes.ELECTRIC_SPARK, sx, sy + client.world.random.nextDouble() * 8.0, sz, Math.cos(a) * sp, 0.5 + client.world.random.nextDouble(), Math.sin(a) * sp);
		}
	}

	public static void updateAimRaycast(MinecraftClient client, float tickDelta) {
		if (client.player == null) {
			aimHit = false;
			aimEntityId = -1;
			return;
		}
		double maxRange = 260.0;
		Vec3d eye = client.player.getCameraPosVec(tickDelta);
		Vec3d look = client.player.getRotationVec(tickDelta);
		Vec3d end = eye.add(look.multiply(maxRange));
		HitResult blockHr = client.player.raycast(maxRange, tickDelta, true);
		double maxDistSq = maxRange * maxRange;
		if (blockHr != null && blockHr.getType() != HitResult.Type.MISS) {
			maxDistSq = blockHr.getPos().squaredDistanceTo(eye);
		}
		Box box = client.player.getBoundingBox().stretch(look.multiply(maxRange)).expand(2.5);
		EntityHitResult entityHr = ProjectileUtil.raycast(client.player, eye, end, box, e -> e.isAlive() && !e.isSpectator() && e != client.player, maxDistSq);
		if (entityHr != null) {
			aimHit = true;
			aimEntityId = entityHr.getEntity().getId();
			aimBlock = entityHr.getEntity().getBlockPos();
		} else if (blockHr instanceof BlockHitResult bhr && blockHr.getType() == HitResult.Type.BLOCK) {
			aimHit = true;
			aimEntityId = -1;
			aimBlock = bhr.getBlockPos();
		} else {
			aimHit = false;
			aimEntityId = -1;
		}
	}

	private static void updateAimDanger(MinecraftClient client) {
		if (!aimHit || client.player == null || client.player.isCreative() || client.player.isSpectator() || aimType == StrikeType.CHRONO) {
			aimDanger = 0.0f;
			dangerHeartbeat = 0;
			return;
		}
		double warnR = aimType.radius + 8.0;
		double dist = client.player.getEntityPos().distanceTo(Vec3d.ofCenter(aimBlock));
		if (dist <= warnR) {
			aimDanger = (float) Math.max(0.25, Math.min(1.0, 1.0 - (dist / warnR)));
			dangerHeartbeat--;
			if (dangerHeartbeat <= 0) {
				dangerHeartbeat = Math.max(8, (int) Math.round(22.0 - aimDanger * 14.0));
				client.player.playSound(net.minecraft.sound.SoundEvents.ENTITY_WARDEN_HEARTBEAT, 0.85f * aimDanger + 0.25f, 0.75f + aimDanger * 0.45f);
			}
		} else {
			aimDanger = 0.0f;
			dangerHeartbeat = 0;
		}
	}

	public static float getAimDanger() {
		return aimDanger;
	}

	public static int getAimEntityId() {
		return aimEntityId;
	}

	public static boolean isEntityFrozenClient(Entity entity) {
		if (entity instanceof PlayerEntity) {
			return false;
		}
		RegistryKey<World> dim = entity.getEntityWorld().getRegistryKey();
		for (ClientStrike s : STRIKES) {
			if (s.type != StrikeType.CHRONO || s.dimension != dim) {
				continue;
			}
			if (s.ageTicks >= 2 && s.ageTicks < s.type.impactTick) {
				if (entity instanceof FallingBlockEntity && s.ageTicks < 44) {
					return false;
				}
				double r = s.type.radius;
				if (entity.getEntityPos().squaredDistanceTo(Vec3d.ofCenter(s.origin)) <= r * r) {
					return true;
				}
			}
		}
		return false;
	}

	public static boolean isAiming() {
		return aiming;
	}

	public static StrikeType getAimType() {
		return aimType;
	}

	public static float getAimTime(float tickDelta) {
		return (aimTicks + tickDelta) / 20.0f;
	}

	public static boolean isAimHit() {
		return aimHit;
	}

	public static BlockPos getAimBlock() {
		return aimBlock;
	}

	public static ClientStrike getPrimaryStrike(RegistryKey<World> dim) {
		ClientStrike latest = null;
		for (ClientStrike s : STRIKES) {
			if (s.dimension == dim) {
				latest = s;
			}
		}
		return latest;
	}

	public static float getShakeAmount() {
		return trauma * trauma;
	}

	public static float getFlash() {
		return flash;
	}

	public static float getImpactFrame() {
		return impactFrame;
	}

	public static float getCinemaBars() {
		return cinemaBars;
	}

	public static boolean isCinemaActive() {
		return cinemaActive;
	}

	public static float getChroma() {
		return chroma;
	}

	public static float getFovOffset(float tickDelta) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world != null) {
			ClientStrike s = getPrimaryStrike(client.world.getRegistryKey());
			if (s != null) {
				float st = (s.ageTicks + tickDelta) / 20.0f;
				float imp = s.type.impactTick / 20.0f;
				float dur = s.type.durationTicks / 20.0f;
				if (st < dur * 0.92f) {
					if (st < imp * 0.3f) {
						return 12.0f + fovKick;
					} else if (st < imp * 0.72f) {
						return -10.0f + fovKick;
					} else if (st < imp + 1.0f) {
						return -16.0f + fovKick;
					}
					return 18.0f + fovKick;
				}
			}
		}
		return (aiming ? -6.0f : 0.0f) + fovKick;
	}

	public static float getGlobalTime(float tickDelta) {
		return (globalTick + tickDelta) / 20.0f;
	}

	public static float tempestOffsetX(long seed, int index) {
		return ActiveStrike.tempestOffsetXf(seed, index);
	}

	public static float tempestOffsetZ(long seed, int index) {
		return ActiveStrike.tempestOffsetZf(seed, index);
	}

	private ClientStrikeState() {
	}
}
