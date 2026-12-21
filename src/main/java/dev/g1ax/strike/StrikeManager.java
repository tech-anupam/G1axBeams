package dev.g1ax.strike;

import dev.g1ax.StrikeType;
import dev.g1ax.entity.G1axBosses;
import dev.g1ax.entity.G1axEntities;
import dev.g1ax.entity.SukunaBossEntity;
import dev.g1ax.net.CancelStrikesPayload;
import dev.g1ax.net.SyncStrikePayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;

import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

public final class StrikeManager {
	private static final List<ActiveStrike> ACTIVE = new CopyOnWriteArrayList<>();
	private static final AtomicInteger NEXT_UID = new AtomicInteger(1);
	private static volatile boolean destructive = true;

	public static boolean isPositionFrozen(ServerWorld world, BlockPos pos) {
		int now = world.getServer().getTicks();
		for (ActiveStrike strike : ACTIVE) {
			if (strike.type != StrikeType.CHRONO || strike.dimension != world.getRegistryKey()) {
				continue;
			}
			int age = now - strike.startTick;
			if (age >= 2 && age < strike.type.impactTick) {
				double r = strike.type.radius;
				if (strike.origin.getSquaredDistance(pos) <= r * r) {
					return true;
				}
			}
		}
		return false;
	}

	public static boolean isEntityFrozen(ServerWorld world, Entity entity) {
		if (entity instanceof PlayerEntity) {
			return false;
		}
		int now = world.getServer().getTicks();
		for (ActiveStrike strike : ACTIVE) {
			if (strike.type != StrikeType.CHRONO || strike.dimension != world.getRegistryKey()) {
				continue;
			}
			int age = now - strike.startTick;
			if (age >= 2 && age < strike.type.impactTick) {
				if (entity instanceof FallingBlockEntity && strike.orbitingBlocks.contains(entity.getUuid()) && age < 44) {
					return false;
				}
				double r = strike.type.radius;
				if (entity.getEntityPos().squaredDistanceTo(Vec3d.ofCenter(strike.origin)) <= r * r) {
					return true;
				}
			}
		}
		return false;
	}

	public static boolean isDestructive() {
		return destructive;
	}

	public static void setDestructive(boolean value) {
		destructive = value;
	}

	public static ActiveStrike trigger(ServerWorld world, StrikeType type, BlockPos target, UUID owner) {
		return trigger(world, type, target, owner, -1);
	}

	public static ActiveStrike trigger(ServerWorld world, StrikeType type, BlockPos target, UUID owner, int lockedEntityId) {
		int uid = NEXT_UID.getAndIncrement();
		long seed = world.random.nextLong();
		ActiveStrike strike = new ActiveStrike(uid, type, target.toImmutable(), world.getRegistryKey(), world.getServer().getTicks(), seed, owner, lockedEntityId);
		ACTIVE.add(strike);

		SyncStrikePayload payload = new SyncStrikePayload(uid, (byte) type.id, strike.origin, seed, strike.dimension, lockedEntityId);
		for (ServerPlayerEntity player : world.getPlayers()) {
			ServerPlayNetworking.send(player, payload);
		}

		playInitialSound(world, type, strike.origin);
		if (type == StrikeType.SHRINE || type == StrikeType.TEMPEST || type == StrikeType.SINGULARITY) {
			world.setWeather(0, 320, true, true);
		}
		return strike;
	}

	public static void clearAll(MinecraftServer server) {
		for (ActiveStrike strike : ACTIVE) {
			ServerWorld world = server.getWorld(strike.dimension);
			if (world != null) {
				releaseFrozen(world, strike);
				releaseOrbitingBlocks(world, strike, null, 0.0, 0.0);
			}
		}
		ACTIVE.clear();
		for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
			ServerPlayNetworking.send(player, CancelStrikesPayload.INSTANCE);
		}
	}

	public static void tick(MinecraftServer server) {
		Iterator<ActiveStrike> it = ACTIVE.iterator();
		while (it.hasNext()) {
			ActiveStrike strike = it.next();
			ServerWorld world = server.getWorld(strike.dimension);
			if (world == null) {
				ACTIVE.remove(strike);
				continue;
			}
			int age = server.getTicks() - strike.startTick;
			if (age < 0) {
				continue;
			}
			tickStrike(world, strike, age);
			if (age >= strike.type.durationTicks) {
				releaseFrozen(world, strike);
				releaseOrbitingBlocks(world, strike, null, 0.0, 0.0);
				ACTIVE.remove(strike);
			}
		}
	}

	private static void playInitialSound(ServerWorld world, StrikeType type, BlockPos origin) {
		double x = origin.getX() + 0.5;
		double y = origin.getY() + 0.5;
		double z = origin.getZ() + 0.5;
		switch (type) {
			case STARFALL -> world.playSound(null, x, y, z, SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.AMBIENT, 7.0f, 0.45f);
			case SINGULARITY -> world.playSound(null, x, y, z, SoundEvents.BLOCK_END_PORTAL_SPAWN, SoundCategory.AMBIENT, 8.0f, 0.42f);
			case HELIOS -> world.playSound(null, x, y, z, SoundEvents.BLOCK_RESPAWN_ANCHOR_CHARGE, SoundCategory.AMBIENT, 7.0f, 0.55f);
			case CHRONO -> world.playSound(null, x, y, z, SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.AMBIENT, 7.0f, 0.6f);
			case TEMPEST -> world.playSound(null, x, y, z, SoundEvents.ITEM_TRIDENT_THUNDER.value(), SoundCategory.WEATHER, 7.0f, 0.65f);
			case TUNNEL -> world.playSound(null, x, y, z, SoundEvents.ITEM_ELYTRA_FLYING, SoundCategory.AMBIENT, 7.0f, 0.72f);
			case SHRINE -> world.playSound(null, x, y, z, SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.AMBIENT, 9.0f, 0.38f);
		}
	}

	private static void tickStrike(ServerWorld world, ActiveStrike strike, int age) {
		if (!strike.impactDone && strike.lockedEntityId >= 0) {
			Entity tracked = world.getEntityById(strike.lockedEntityId);
			if (tracked != null && tracked.isAlive()) {
				strike.origin = tracked.getBlockPos().toImmutable();
			}
		}
		Vec3d center = Vec3d.ofCenter(strike.origin);
		switch (strike.type) {
			case STARFALL -> tickStarfall(world, strike, center, age);
			case SINGULARITY -> tickSingularity(world, strike, center, age);
			case HELIOS -> tickHelios(world, strike, center, age);
			case CHRONO -> tickChrono(world, strike, center, age);
			case TEMPEST -> tickTempest(world, strike, center, age);
			case TUNNEL -> tickTunnel(world, strike, center, age);
			case SHRINE -> tickShrine(world, strike, center, age);
		}
	}

	private static void tickStarfall(ServerWorld world, ActiveStrike strike, Vec3d center, int age) {
		if (age == 135) {
			world.playSound(null, center.x, center.y, center.z, SoundEvents.ITEM_ELYTRA_FLYING, SoundCategory.AMBIENT, 8.0f, 0.25f);
			world.playSound(null, center.x, center.y, center.z, SoundEvents.ENTITY_ENDER_DRAGON_GROWL, SoundCategory.HOSTILE, 9.0f, 0.35f);
		}
		if (age == 210) {
			world.playSound(null, center.x, center.y, center.z, SoundEvents.ENTITY_GHAST_SCREAM, SoundCategory.AMBIENT, 9.0f, 0.28f);
		}
		if (age >= 130 && age < strike.type.impactTick) {
			double t = (age - 130.0) / Math.max(strike.type.impactTick - 130.0, 1.0);
			Vec3d meteorPos = center.add((1.0 - t) * 68.0, (1.0 - t) * 165.0, (1.0 - t) * -48.0);
			world.spawnParticles(ParticleTypes.FLAME, meteorPos.x, meteorPos.y, meteorPos.z, 30, 4.5, 4.5, 4.5, 0.18);
			world.spawnParticles(ParticleTypes.LAVA, meteorPos.x, meteorPos.y, meteorPos.z, 14, 3.5, 3.5, 3.5, 0.12);
			world.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, meteorPos.x, meteorPos.y, meteorPos.z, 22, 5.0, 5.0, 5.0, 0.09);
		}
		if (!strike.impactDone && age >= strike.type.impactTick) {
			strike.impactDone = true;
			world.playSound(null, center.x, center.y, center.z, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.BLOCKS, 10.0f, 0.3f);
			world.playSound(null, center.x, center.y, center.z, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.BLOCKS, 10.0f, 0.38f);
			world.playSound(null, center.x, center.y, center.z, SoundEvents.ENTITY_WITHER_DEATH, SoundCategory.HOSTILE, 9.0f, 0.42f);
			world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y + 2.0, center.z, 22, 16.0, 4.0, 16.0, 0.0);
			world.spawnParticles(ParticleTypes.SONIC_BOOM, center.x, center.y + 3.0, center.z, 12, 10.0, 2.0, 10.0, 0.0);
			world.spawnParticles(ParticleTypes.LAVA, center.x, center.y + 3.0, center.z, 160, 18.0, 8.0, 18.0, 0.65);
			world.spawnParticles(ParticleTypes.ASH, center.x, center.y + 12.0, center.z, 120, 22.0, 12.0, 22.0, 0.15);
			applyBlastDamage(world, strike, center, strike.type.radius + 14, 1500.0f, 3.0, 1.4);
			if (destructive) {
				carveStarfallCrater(world, strike);
				StrikeLoot.spawnStrikeChests(world, StrikeType.STARFALL, strike.origin);
			}
			strike.friendlyEntities.addAll(G1axBosses.spawnStrikeGuardians(world, StrikeType.STARFALL, center));
		} else if (strike.impactDone && age < strike.type.impactTick + 75 && age % 3 == 0) {
			world.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, center.x, center.y + 6.0, center.z, 24, 16.0, 9.0, 16.0, 0.11);
			world.spawnParticles(ParticleTypes.FLAME, center.x, center.y + 3.0, center.z, 20, 18.0, 5.0, 18.0, 0.18);
		}
	}

	private static void tickSingularity(ServerWorld world, ActiveStrike strike, Vec3d center, int age) {
		Vec3d core = center.add(0.0, 22.0, 0.0);
		int imp = strike.type.impactTick;
		int shrinkStart = imp - 42;
		if (age >= 6 && age < imp) {
			double strength = (age - 6.0) / Math.max(imp - 6.0, 1.0);
			boolean shrinking = age >= shrinkStart;
			double shrinkP = shrinking ? (age - shrinkStart) / 42.0 : 0.0;

			if (destructive && !shrinking && strike.orbitingBlocks.size() < 260) {
				pullTerrainBlock(world, strike, center, core, 10.0 + strength * 52.0, 22);
			}

			double targetOrbitR = shrinking ? Math.max(1.4, 22.0 * (1.0 - shrinkP)) : (24.0 - strength * 6.0);
			double spinSpeed = shrinking ? 0.52 + shrinkP * 0.9 : 0.24 + strength * 0.34;

			Iterator<UUID> bit = strike.orbitingBlocks.iterator();
			while (bit.hasNext()) {
				Entity e = world.getEntity(bit.next());
				if (!(e instanceof FallingBlockEntity fb) || !fb.isAlive()) {
					bit.remove();
					continue;
				}
				fb.timeFalling = 1;
				fb.setNoGravity(true);
				Vec3d rel = fb.getEntityPos().subtract(core);
				double dist = Math.max(rel.length(), 0.8);
				Vec3d dir = rel.multiply(1.0 / dist);
				Vec3d tangent = new Vec3d(-dir.z, 0.18 * Math.sin(age * 0.2 + fb.getId()), dir.x);
				double radialForce = (targetOrbitR - dist) * (shrinking ? 0.22 : 0.075);
				Vec3d desired = dir.multiply(radialForce).add(tangent.multiply(spinSpeed * Math.min(dist * 0.18, 2.2)));
				fb.setVelocity(desired.x, desired.y, desired.z);
				fb.velocityDirty = true;
			}

			RegistryEntry<DamageType> holeEntry = world.getRegistryManager().getOrThrow(RegistryKeys.DAMAGE_TYPE).getOrThrow(strike.type.damageKey);
			DamageSource holeSource = new DamageSource(holeEntry);
			double pullRadius = strike.type.radius + 20.0;
			List<Entity> entities = world.getOtherEntities(null, Box.of(core, pullRadius * 2.0, pullRadius * 2.0, pullRadius * 2.0), e -> !(e instanceof PlayerEntity p && p.isSpectator()) && !(e instanceof FallingBlockEntity && strike.orbitingBlocks.contains(e.getUuid())));
			for (Entity entity : entities) {
				Vec3d delta = core.subtract(entity.getEntityPos());
				double dist = Math.max(delta.length(), 0.8);
				if (dist > pullRadius) {
					continue;
				}
				Vec3d radial = delta.multiply(1.0 / dist);
				Vec3d tangent = new Vec3d(-radial.z, 0.14, radial.x);
				double mag = (0.14 + 0.42 * strength) * Math.min(26.0 / dist, 3.2);
				entity.addVelocity(radial.multiply(mag).add(tangent.multiply(mag * 0.65)));
				if (dist < 10.0) {
					entity.setVelocity(entity.getVelocity().multiply(0.84));
				}
				entity.fallDistance = 0.0f;
				entity.velocityDirty = true;
				if (entity instanceof LivingEntity living && !strike.friendlyEntities.contains(entity.getUuid()) && !(living instanceof PlayerEntity p && p.isCreative())) {
					if (dist <= 7.5 && age % 5 == 0) {
						living.timeUntilRegen = 0;
						living.damage(world, holeSource, 260.0f);
					} else if (dist <= 18.0 && age % 10 == 0) {
						living.timeUntilRegen = 0;
						living.damage(world, holeSource, 32.0f);
					}
				}
			}

			if (age % 18 == 0) {
				world.playSound(null, core.x, core.y, core.z, SoundEvents.BLOCK_RESPAWN_ANCHOR_AMBIENT, SoundCategory.AMBIENT, 8.0f, (float) (0.38 + strength * 1.1));
				world.playSound(null, core.x, core.y, core.z, SoundEvents.ENTITY_WARDEN_HEARTBEAT, SoundCategory.AMBIENT, 8.0f, (float) (0.6 + strength * 0.7));
			}
			if (age % 28 == 0) {
				world.playSound(null, core.x, core.y, core.z, SoundEvents.ENTITY_GHAST_SCREAM, SoundCategory.AMBIENT, 8.0f, (float) (0.24 + strength * 0.14));
				world.spawnParticles(ParticleTypes.SOUL, core.x, core.y - 12.0, core.z, 32, 18.0, 8.0, 18.0, 0.18);
			}
			if (shrinking && age % 6 == 0) {
				world.playSound(null, core.x, core.y, core.z, SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.AMBIENT, 9.0f, (float) (1.1 + shrinkP * 0.9));
				world.playSound(null, core.x, core.y, core.z, SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, SoundCategory.AMBIENT, 5.0f, 0.45f);
			}
		}

		if (!strike.impactDone && age >= imp) {
			strike.impactDone = true;
			world.playSound(null, core.x, core.y, core.z, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.BLOCKS, 10.0f, 0.25f);
			world.playSound(null, core.x, core.y, core.z, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.BLOCKS, 10.0f, 0.32f);
			world.playSound(null, core.x, core.y, core.z, SoundEvents.BLOCK_RESPAWN_ANCHOR_DEPLETE.value(), SoundCategory.BLOCKS, 10.0f, 0.3f);
			world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, core.x, core.y, core.z, 24, 10.0, 10.0, 10.0, 0.0);
			world.spawnParticles(ParticleTypes.END_ROD, core.x, core.y, core.z, 180, 6.0, 6.0, 6.0, 1.1);
			releaseOrbitingBlocks(world, strike, core, 3.1, 1.2);
			applyBlastDamage(world, strike, core, strike.type.radius + 18, 1200.0f, 3.8, 1.35);
			if (destructive) {
				carveSingularityCrater(world, strike, core);
				StrikeLoot.spawnStrikeChests(world, StrikeType.SINGULARITY, strike.origin);
			}
			strike.friendlyEntities.addAll(G1axBosses.spawnStrikeGuardians(world, StrikeType.SINGULARITY, center));
		}
	}

	private static void pullTerrainBlock(ServerWorld world, ActiveStrike strike, Vec3d center, Vec3d core, double maxR, int attempts) {
		Random rand = world.random != null ? new Random(world.random.nextLong()) : new Random(strike.seed);
		int minY = world.getBottomY() + 1;
		for (int i = 0; i < attempts; i++) {
			double a = rand.nextDouble() * Math.PI * 2.0;
			double r = 4.0 + rand.nextDouble() * maxR;
			int bx = (int) Math.floor(center.x + Math.cos(a) * r);
			int bz = (int) Math.floor(center.z + Math.sin(a) * r);
			int topY = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, bx, bz) - 1;
			if (topY <= minY) {
				continue;
			}
			BlockPos bp = new BlockPos(bx, topY, bz);
			BlockState state = world.getBlockState(bp);
			if (state.isAir() || state.isOf(Blocks.BEDROCK) || !state.getFluidState().isEmpty()) {
				continue;
			}
			FallingBlockEntity fb = FallingBlockEntity.spawnFromBlock(world, bp, state);
			fb.dropItem = false;
			fb.setNoGravity(true);
			fb.timeFalling = 1;
			fb.setVelocity(0.0, 0.65, 0.0);
			fb.velocityDirty = true;
			strike.orbitingBlocks.add(fb.getUuid());
		}
	}

	private static void releaseOrbitingBlocks(ServerWorld world, ActiveStrike strike, Vec3d burstOrigin, double radialPower, double upwardPower) {
		for (UUID id : strike.orbitingBlocks) {
			Entity e = world.getEntity(id);
			if (e instanceof FallingBlockEntity fb) {
				fb.setNoGravity(false);
				if (burstOrigin != null && radialPower > 0.0) {
					Vec3d delta = fb.getEntityPos().subtract(burstOrigin);
					double dist = Math.max(delta.length(), 0.5);
					Vec3d push = delta.multiply(1.0 / dist).multiply(radialPower * (0.65 + world.random.nextDouble() * 0.7));
					fb.setVelocity(push.x, push.y + upwardPower * world.random.nextDouble(), push.z);
					fb.velocityDirty = true;
				}
			}
		}
		strike.orbitingBlocks.clear();
	}

	private static void tickHelios(ServerWorld world, ActiveStrike strike, Vec3d center, int age) {
		if (age >= 12 && age < strike.type.impactTick) {
			double t = (age - 12.0) / (strike.type.impactTick - 12.0);
			double r = strike.type.radius * (1.0 - t * 0.45);
			for (int i = 0; i < 6; i++) {
				double a = age * 0.16 + i * (Math.PI / 3.0);
				double px = center.x + Math.cos(a) * r;
				double pz = center.z + Math.sin(a) * r;
				world.spawnParticles(ParticleTypes.END_ROD, px, center.y + 2.0, pz, 3, 0.2, 4.0, 0.2, 0.08);
				world.spawnParticles(ParticleTypes.FLAME, px, center.y + 1.0, pz, 2, 0.3, 0.3, 0.3, 0.03);
			}
			if (age % 24 == 0) {
				world.playSound(null, center.x, center.y, center.z, SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.AMBIENT, 7.0f, (float) (0.6 + t * 1.1));
				world.playSound(null, center.x, center.y, center.z, SoundEvents.BLOCK_AMETHYST_CLUSTER_STEP, SoundCategory.AMBIENT, 7.0f, (float) (0.5 + t * 1.3));
			}
			if (age == 48 || age == 74) {
				world.playSound(null, center.x, center.y, center.z, SoundEvents.ENTITY_ENDER_DRAGON_GROWL, SoundCategory.HOSTILE, 8.0f, 0.85f);
				for (int i = 0; i < 4; i++) {
					double a = age * 0.7 + i * (Math.PI / 2.0);
					spawnBolt(world, center.x + Math.cos(a) * 18.0, center.y, center.z + Math.sin(a) * 18.0, true);
				}
			}
		}
		if (!strike.impactDone && age >= strike.type.impactTick) {
			strike.impactDone = true;
			world.playSound(null, center.x, center.y, center.z, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.BLOCKS, 10.0f, 0.55f);
			world.playSound(null, center.x, center.y, center.z, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.BLOCKS, 10.0f, 0.42f);
			world.spawnParticles(ParticleTypes.FLAME, center.x, center.y + 3.0, center.z, 160, 16.0, 6.0, 16.0, 0.65);
			world.spawnParticles(ParticleTypes.END_ROD, center.x, center.y + 10.0, center.z, 130, 6.0, 32.0, 6.0, 0.22);
			applyBlastDamage(world, strike, center, strike.type.radius + 10, 1600.0f, 2.8, 1.5);
			if (destructive) {
				carveHeliosCrater(world, strike);
				StrikeLoot.spawnStrikeChests(world, StrikeType.HELIOS, strike.origin);
			}
			strike.friendlyEntities.addAll(G1axBosses.spawnStrikeGuardians(world, StrikeType.HELIOS, center));
		}
	}

	private static void tickChrono(ServerWorld world, ActiveStrike strike, Vec3d center, int age) {
		int radius = strike.type.radius;
		if (age >= 2 && age < strike.type.impactTick) {
			if (destructive && age % 4 == 0 && strike.orbitingBlocks.size() < 28) {
				pullTerrainBlock(world, strike, center, center.add(0.0, 10.0, 0.0), radius * 0.85, 1);
			}
			for (UUID id : strike.orbitingBlocks) {
				Entity e = world.getEntity(id);
				if (e instanceof FallingBlockEntity fb) {
					fb.timeFalling = 1;
					fb.setNoGravity(true);
					fb.setVelocity(0.0, age < 44 ? 0.14 : 0.0, 0.0);
					fb.velocityDirty = true;
				}
			}
			List<Entity> inside = world.getOtherEntities(null, Box.of(center, radius * 2.0, radius * 2.0, radius * 2.0), e -> !(e instanceof PlayerEntity) && !(e instanceof FallingBlockEntity && strike.orbitingBlocks.contains(e.getUuid())));
			for (Entity entity : inside) {
				if (entity.getEntityPos().squaredDistanceTo(center) <= radius * radius) {
					if (strike.frozenEntities.add(entity.getUuid())) {
						strike.frozenVelocities.put(entity.getUuid(), entity.getVelocity());
						entity.setNoGravity(true);
					}
					entity.fallDistance = 0.0f;
					entity.setVelocity(Vec3d.ZERO);
					entity.velocityDirty = true;
				}
			}
			if (age == 4) {
				world.playSound(null, center.x, center.y, center.z, SoundEvents.BLOCK_CONDUIT_DEACTIVATE, SoundCategory.AMBIENT, 9.0f, 0.35f);
				world.playSound(null, center.x, center.y, center.z, SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, SoundCategory.AMBIENT, 7.0f, 0.48f);
			}
			if (age % 20 == 0) {
				world.playSound(null, center.x, center.y, center.z, SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.AMBIENT, 6.0f, 0.85f + age * 0.005f);
				world.playSound(null, center.x, center.y, center.z, SoundEvents.ENTITY_WARDEN_HEARTBEAT, SoundCategory.AMBIENT, 7.0f, 0.45f);
				world.spawnParticles(ParticleTypes.SOUL, center.x, center.y + 4.0, center.z, 24, 18.0, 6.0, 18.0, 0.0);
			}
		}
		if (!strike.impactDone && age >= strike.type.impactTick) {
			strike.impactDone = true;
			releaseFrozen(world, strike);
			releaseOrbitingBlocks(world, strike, center, 1.2, 0.55);
			world.playSound(null, center.x, center.y, center.z, SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.BLOCKS, 10.0f, 0.45f);
			world.playSound(null, center.x, center.y, center.z, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.BLOCKS, 9.0f, 1.3f);
			world.spawnParticles(ParticleTypes.SNOWFLAKE, center.x, center.y + 5.0, center.z, 160, 18.0, 10.0, 18.0, 0.45);
			world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, center.x, center.y + 4.0, center.z, 120, 14.0, 8.0, 14.0, 0.3);
			if (destructive) {
				carveChronoFloor(world, strike);
				StrikeLoot.spawnStrikeChests(world, StrikeType.CHRONO, strike.origin);
			}
		}
	}

	private static void tickTempest(ServerWorld world, ActiveStrike strike, Vec3d center, int age) {
		int[] hitTicks = {40, 62, 84, 106, 128};
		for (int i = 0; i < hitTicks.length; i++) {
			if (age >= hitTicks[i] && (strike.subStrikeMask & (1 << i)) == 0) {
				strike.subStrikeMask |= (1 << i);
				double sx = center.x + ActiveStrike.tempestOffsetX(strike.seed, i);
				double sz = center.z + ActiveStrike.tempestOffsetZ(strike.seed, i);
				int sy = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(sx), (int) Math.floor(sz));
				Vec3d hitPos = new Vec3d(sx, sy, sz);
				spawnBolt(world, sx, sy, sz, false);
				world.playSound(null, sx, sy, sz, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.WEATHER, 10.0f, 0.72f - i * 0.05f);
				world.playSound(null, sx, sy, sz, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.BLOCKS, 8.0f, 0.6f);
				world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, sx, sy + 2.0, sz, 90, 6.0, 5.0, 6.0, 0.45);
				world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, sx, sy + 1.5, sz, 6, 4.0, 1.5, 4.0, 0.0);
				applyBlastDamage(world, strike, hitPos, 15.0, 750.0f, 2.2, 1.1);
				if (destructive) {
					carveTempestMiniCrater(world, BlockPos.ofFloored(sx, sy, sz), 11, strike.seed + i * 97L);
					if (i > 0) {
						double px = center.x + ActiveStrike.tempestOffsetX(strike.seed, i - 1);
						double pz = center.z + ActiveStrike.tempestOffsetZ(strike.seed, i - 1);
						carveTempestLink(world, (int) Math.floor(px), (int) Math.floor(pz), (int) Math.floor(sx), (int) Math.floor(sz));
					}
				}
			}
		}
		if (!strike.impactDone && age >= strike.type.impactTick) {
			strike.impactDone = true;
			world.playSound(null, center.x, center.y, center.z, SoundEvents.ITEM_TRIDENT_THUNDER.value(), SoundCategory.WEATHER, 10.0f, 0.4f);
			world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, center.x, center.y + 4.0, center.z, 150, 18.0, 7.0, 18.0, 0.65);
			applyBlastDamage(world, strike, center, strike.type.radius + 8, 900.0f, 3.0, 0.9);
			if (destructive) {
				StrikeLoot.spawnStrikeChests(world, StrikeType.TEMPEST, strike.origin);
			}
			strike.friendlyEntities.addAll(G1axBosses.spawnStrikeGuardians(world, StrikeType.TEMPEST, center));
		}
	}

	private static void tickTunnel(ServerWorld world, ActiveStrike strike, Vec3d center, int age) {
		int imp = strike.type.impactTick;
		int drillEnd = imp + 104;
		int variant = Math.floorMod((int) (strike.seed ^ (strike.seed >>> 32)), 3);
		double yawBase = variant * 2.0943951;
		double bx = Math.cos(yawBase);
		double bz = Math.sin(yawBase);
		if (age == imp) {
			world.playSound(null, center.x, center.y, center.z, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.BLOCKS, 10.0f, 0.5f);
			world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y + 1.5, center.z, 10, 5.0, 2.5, 5.0, 0.0);
			applyBlastDamage(world, strike, center, 20.0, 900.0f, 2.5, 1.2);
		}
		if (age >= imp && age <= drillEnd && destructive) {
			double dp = (age - imp) / 104.0;
			int minY = world.getBottomY() + 1;
			double tx = center.x - bx * dp * 34.0;
			double ty = Math.max(minY + 4, center.y - dp * Math.max(center.y - minY, 72.0));
			double tz = center.z - bz * dp * 34.0;
			BlockPos bore = BlockPos.ofFloored(tx, ty, tz);
			int br = 5;
			for (int dx = -br; dx <= br; dx++) {
				for (int dy = -br; dy <= br; dy++) {
					for (int dz = -br; dz <= br; dz++) {
						double d2 = dx * dx + dy * dy + dz * dz;
						if (d2 > br * br) {
							continue;
						}
						BlockPos p = bore.add(dx, dy, dz);
						BlockState current = world.getBlockState(p);
						if (p.getY() <= minY || current.isAir() || current.isOf(Blocks.BEDROCK)) {
							continue;
						}
						if (d2 >= (br - 1) * (br - 1)) {
							Block mat = ((dx + dy + dz) & 3) == 0 ? Blocks.MAGMA_BLOCK : Blocks.OBSIDIAN;
							world.setBlockState(p, mat.getDefaultState(), Block.NOTIFY_LISTENERS);
						} else {
							if (age % 5 == 0 && dx == 0 && dy == 2 && dz == 0) {
								FallingBlockEntity fb = FallingBlockEntity.spawnFromBlock(world, p, current);
								fb.dropItem = false;
								fb.setVelocity(bx * 0.8, 1.2, bz * 0.8);
								fb.velocityDirty = true;
							} else {
								world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
							}
						}
					}
				}
			}
			if (age % 8 == 0) {
				world.playSound(null, tx, ty, tz, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.BLOCKS, 7.0f, 0.65f + (float) dp * 0.45f);
				world.playSound(null, tx, ty, tz, SoundEvents.ENTITY_WARDEN_DIG, SoundCategory.BLOCKS, 8.0f, 0.5f + (float) dp * 0.3f);
				world.spawnParticles(ParticleTypes.LAVA, tx, ty, tz, 24, 3.0, 3.0, 3.0, 0.4);
			}
		}
		if (!strike.impactDone && age >= drillEnd) {
			strike.impactDone = true;
			int minY = world.getBottomY() + 1;
			double ex = center.x - bx * 34.0;
			double ey = Math.max(minY + 8, center.y - Math.max(center.y - minY, 72.0));
			double ez = center.z - bz * 34.0;
			Vec3d endPos = new Vec3d(ex, ey, ez);
			world.playSound(null, ex, ey, ez, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.BLOCKS, 10.0f, 0.42f);
			world.playSound(null, ex, ey, ez, SoundEvents.ENTITY_RAVAGER_ROAR, SoundCategory.HOSTILE, 9.0f, 0.38f);
			applyBlastDamage(world, strike, endPos, 30.0, 1500.0f, 3.2, 1.4);
			if (destructive) {
				BlockPos chamber = BlockPos.ofFloored(ex, ey, ez);
				int cr = 16;
				for (int dx = -cr; dx <= cr; dx++) {
					for (int dy = -cr; dy <= cr; dy++) {
						for (int dz = -cr; dz <= cr; dz++) {
							double d2 = dx * dx + dy * dy + dz * dz;
							if (d2 > cr * cr) {
								continue;
							}
							BlockPos p = chamber.add(dx, dy, dz);
							BlockState cur = world.getBlockState(p);
							if (p.getY() <= minY || cur.isAir() || cur.isOf(Blocks.BEDROCK)) {
								continue;
							}
							if (d2 >= (cr - 1.3) * (cr - 1.3)) {
								world.setBlockState(p, ((dx + dz) % 3 == 0 ? Blocks.MAGMA_BLOCK : Blocks.CRYING_OBSIDIAN).getDefaultState(), Block.NOTIFY_LISTENERS);
							} else {
								world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
							}
						}
					}
				}
				StrikeLoot.spawnStrikeChests(world, StrikeType.TUNNEL, chamber);
				strike.friendlyEntities.addAll(G1axBosses.spawnStrikeGuardians(world, StrikeType.TUNNEL, endPos));
			}
		}
	}

	private static void tickShrine(ServerWorld world, ActiveStrike strike, Vec3d center, int age) {
		int imp = strike.type.impactTick;
		Vec3d sukunaPos = center.add(0.0, 0.5, 14.5);
		if (age == 4) {
			world.playSound(null, sukunaPos.x, sukunaPos.y, sukunaPos.z, SoundEvents.BLOCK_BELL_RESONATE, SoundCategory.AMBIENT, 10.0f, 0.3f);
			world.playSound(null, sukunaPos.x, sukunaPos.y, sukunaPos.z, SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.AMBIENT, 10.0f, 0.36f);
			world.playSound(null, sukunaPos.x, sukunaPos.y, sukunaPos.z, SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, SoundCategory.AMBIENT, 8.0f, 0.38f);
			if (destructive) {
				placeShrinePedestal(world, strike.origin.add(0, 0, 14), 6);
			}
		}
		if (age == 22 || age == 58 || age == 96) {
			world.playSound(null, sukunaPos.x, sukunaPos.y + 8.0, sukunaPos.z, SoundEvents.ENTITY_GHAST_SCREAM, SoundCategory.AMBIENT, 9.0f, 0.25f + age * 0.002f);
			world.playSound(null, sukunaPos.x, sukunaPos.y + 4.0, sukunaPos.z, SoundEvents.ENTITY_EVOKER_PREPARE_SUMMON, SoundCategory.HOSTILE, 9.0f, 0.4f);
		}
		if (destructive && age >= 4 && age <= 56 && age % 2 == 0) {
			int waveR = 3 + (age - 4) * 2;
			corruptShrineGround(world, strike.origin.add(0, 0, 14), Math.min(waveR, 64), strike.seed + age * 53L);
		}
		if (age >= 4 && age < 48) {
			world.spawnParticles(ParticleTypes.FLAME, sukunaPos.x, sukunaPos.y + 1.0, sukunaPos.z, 24, 6.0, 0.8, 6.0, 0.1);
			world.spawnParticles(ParticleTypes.SOUL, sukunaPos.x, sukunaPos.y + 4.0, sukunaPos.z, 18, 7.0, 5.0, 7.0, 0.12);
			world.spawnParticles(ParticleTypes.CRIMSON_SPORE, sukunaPos.x, sukunaPos.y + 12.0, sukunaPos.z, 40, 10.0, 12.0, 10.0, 0.25);
			world.spawnParticles(ParticleTypes.ASH, sukunaPos.x, sukunaPos.y + 16.0, sukunaPos.z, 36, 14.0, 10.0, 14.0, 0.15);
		}
		if (destructive && age == 18) {
			int surfStart = TempleStructureLoader.getSurfaceStartIndex();
			if (surfStart > 0) {
				strike.templePlaced = TempleStructureLoader.placeRange(world, strike.origin, 0, surfStart);
			}
		}
		if (destructive && age >= 19 && age < imp) {
			int maxDy = (int) Math.floor(((age - 19.0) / Math.max(imp - 20.0, 1.0)) * 38.0);
			strike.templePlaced = TempleStructureLoader.placeUpToLayer(world, strike.origin, strike.templePlaced, maxDy);
			if (age % 6 == 0) {
				double layerY = center.y + Math.min(maxDy, 37);
				world.playSound(null, center.x, layerY, center.z, SoundEvents.BLOCK_ANVIL_PLACE, SoundCategory.BLOCKS, 7.5f, 0.38f + maxDy * 0.01f);
				world.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, center.x, layerY, center.z, 22, 16.0, 1.5, 16.0, 0.07);
				world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, center.x, layerY, center.z, 16, 15.0, 1.0, 15.0, 0.1);
			}
		}
		if (!strike.impactDone && age >= imp) {
			strike.impactDone = true;
			if (destructive) {
				int total = TempleStructureLoader.getBlockCount();
				if (total > 0 && strike.templePlaced < total) {
					strike.templePlaced = TempleStructureLoader.placeRange(world, strike.origin, strike.templePlaced, total);
				}
				corruptShrineGround(world, strike.origin, strike.type.radius + 8, strike.seed + 999L);
				if (!strike.lootSpawned) {
					strike.lootSpawned = true;
					StrikeLoot.spawnStrikeChests(world, StrikeType.SHRINE, strike.origin);
				}
			}
			if (!strike.bossSpawned) {
				strike.bossSpawned = true;
				SukunaBossEntity boss = new SukunaBossEntity(G1axEntities.SUKUNA_BOSS, world);
				boss.refreshPositionAndAngles(sukunaPos.x, strike.origin.getY() + 1.0, sukunaPos.z, 180.0f, 0.0f);
				world.spawnEntity(boss);
				strike.friendlyEntities.add(boss.getUuid());
				strike.friendlyEntities.addAll(G1axBosses.spawnStrikeGuardians(world, StrikeType.SHRINE, center));
			}
			world.playSound(null, center.x, center.y, center.z, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.BLOCKS, 10.0f, 0.25f);
			world.playSound(null, center.x, center.y, center.z, SoundEvents.ENTITY_ENDER_DRAGON_GROWL, SoundCategory.HOSTILE, 10.0f, 0.35f);
			world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, sukunaPos.x, sukunaPos.y + 4.0, sukunaPos.z, 18, 12.0, 6.0, 12.0, 0.0);
			world.spawnParticles(ParticleTypes.SOUL, sukunaPos.x, sukunaPos.y + 10.0, sukunaPos.z, 80, 18.0, 12.0, 18.0, 0.3);
		}
		if (age >= imp && age <= strike.type.durationTicks - 20 && age % 5 == 0) {
			world.playSound(null, center.x, center.y, center.z, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.BLOCKS, 8.0f, 1.4f);
			if (age % 15 == 0) {
				world.playSound(null, center.x, center.y, center.z, SoundEvents.ENTITY_GHAST_HURT, SoundCategory.AMBIENT, 8.0f, 0.32f);
			}
			applyBlastDamage(world, strike, center, strike.type.radius + 6, 360.0f, 1.1, 0.45);
			if (destructive) {
				carveShrineSlash(world, strike.origin, strike.seed + age * 137L, strike.type.radius);
			}
		}
	}

	private static void buildShrineLayer(ServerWorld world, BlockPos o, int layer) {
		if (layer == 0) {
			for (int dx = -22; dx <= 22; dx++) {
				for (int dz = -22; dz <= 22; dz++) {
					int d2 = dx * dx + dz * dz;
					if (d2 <= 484) {
						BlockPos p = new BlockPos(o.getX() + dx, o.getY(), o.getZ() + dz);
						if (!world.getBlockState(p).isOf(Blocks.BEDROCK)) {
							Block b;
							if (d2 <= 64) {
								b = (Math.abs(dx) == Math.abs(dz)) ? Blocks.MAGMA_BLOCK : Blocks.RED_NETHER_BRICKS;
							} else if (d2 <= 121) {
								b = Blocks.POLISHED_BLACKSTONE;
							} else if (d2 <= 324) {
								b = Blocks.WATER;
							} else {
								b = Blocks.BLACK_CONCRETE;
							}
							world.setBlockState(p, b.getDefaultState(), Block.NOTIFY_LISTENERS);
						}
					}
				}
			}
		} else if (layer == 1) {
			for (int i = 0; i < 24; i++) {
				double a = i * (Math.PI * 2.0 / 24.0);
				int bx = o.getX() + (int) Math.round(Math.cos(a) * 9.5);
				int bz = o.getZ() + (int) Math.round(Math.sin(a) * 9.5);
				world.setBlockState(new BlockPos(bx, o.getY() + 1, bz), Blocks.BONE_BLOCK.getDefaultState(), Block.NOTIFY_LISTENERS);
				if (i % 2 == 0) {
					world.setBlockState(new BlockPos(bx, o.getY() + 2, bz), Blocks.QUARTZ_BLOCK.getDefaultState(), Block.NOTIFY_LISTENERS);
				}
			}
		} else if (layer >= 2 && layer <= 11) {
			int y = o.getY() + layer - 1;
			int[][] pillars = {{-7, -7}, {7, -7}, {-7, 7}, {7, 7}};
			for (int[] pl : pillars) {
				for (int px = -1; px <= 1; px++) {
					for (int pz = -1; pz <= 1; pz++) {
						world.setBlockState(new BlockPos(o.getX() + pl[0] + px, y, o.getZ() + pl[1] + pz), (layer % 3 == 0 ? Blocks.CRIMSON_HYPHAE : Blocks.RED_NETHER_BRICKS).getDefaultState(), Block.NOTIFY_LISTENERS);
					}
				}
			}
			for (int dx = -5; dx <= 5; dx++) {
				for (int dz = -5; dz <= 5; dz++) {
					boolean edge = Math.abs(dx) == 5 || Math.abs(dz) == 5;
					if (!edge) {
						world.setBlockState(new BlockPos(o.getX() + dx, y, o.getZ() + dz), Blocks.BLACK_CONCRETE.getDefaultState(), Block.NOTIFY_LISTENERS);
					} else if (Math.abs(dx) <= 3 && dz == 5) {
						if (layer == 3 || layer == 9) {
							world.setBlockState(new BlockPos(o.getX() + dx, y, o.getZ() + dz), (dx % 2 == 0 ? Blocks.QUARTZ_BLOCK : Blocks.AIR).getDefaultState(), Block.NOTIFY_LISTENERS);
						} else if (layer == 2 || layer == 10) {
							world.setBlockState(new BlockPos(o.getX() + dx, y, o.getZ() + dz), Blocks.BONE_BLOCK.getDefaultState(), Block.NOTIFY_LISTENERS);
						} else {
							world.setBlockState(new BlockPos(o.getX() + dx, y, o.getZ() + dz), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
						}
					} else {
						world.setBlockState(new BlockPos(o.getX() + dx, y, o.getZ() + dz), (layer == 6 ? Blocks.GLOWSTONE : Blocks.NETHER_BRICKS).getDefaultState(), Block.NOTIFY_LISTENERS);
					}
				}
			}
			int ribY = layer - 1;
			double ribX = 14.0 - Math.abs(ribY - 5.5) * 0.7;
			world.setBlockState(new BlockPos(o.getX() + (int) Math.round(ribX), y, o.getZ() - 4), Blocks.BONE_BLOCK.getDefaultState(), Block.NOTIFY_LISTENERS);
			world.setBlockState(new BlockPos(o.getX() - (int) Math.round(ribX), y, o.getZ() - 4), Blocks.BONE_BLOCK.getDefaultState(), Block.NOTIFY_LISTENERS);
			world.setBlockState(new BlockPos(o.getX() + (int) Math.round(ribX), y, o.getZ() + 4), Blocks.BONE_BLOCK.getDefaultState(), Block.NOTIFY_LISTENERS);
			world.setBlockState(new BlockPos(o.getX() - (int) Math.round(ribX), y, o.getZ() + 4), Blocks.BONE_BLOCK.getDefaultState(), Block.NOTIFY_LISTENERS);
		} else if (layer >= 12 && layer <= 18) {
			int step = layer - 12;
			int y = o.getY() + layer - 1;
			int half = Math.max(2, 13 - step * 2);
			for (int dx = -half; dx <= half; dx++) {
				for (int dz = -half; dz <= half; dz++) {
					boolean rim = Math.abs(dx) >= half - 1 || Math.abs(dz) >= half - 1;
					if (rim || step == 6) {
						Block b = (Math.abs(dx) == half || Math.abs(dz) == half) ? Blocks.POLISHED_BLACKSTONE : Blocks.RED_NETHER_BRICKS;
						world.setBlockState(new BlockPos(o.getX() + dx, y, o.getZ() + dz), b.getDefaultState(), Block.NOTIFY_LISTENERS);
					}
				}
			}
			if (step <= 2) {
				int[][] corners = {{-half, -half}, {half, -half}, {-half, half}, {half, half}};
				for (int[] cn : corners) {
					world.setBlockState(new BlockPos(o.getX() + cn[0], y + 1, o.getZ() + cn[1]), Blocks.RED_NETHER_BRICKS.getDefaultState(), Block.NOTIFY_LISTENERS);
					world.setBlockState(new BlockPos(o.getX() + cn[0], y + 2, o.getZ() + cn[1]), Blocks.BONE_BLOCK.getDefaultState(), Block.NOTIFY_LISTENERS);
				}
			}
		} else if (layer >= 19 && layer <= 23) {
			int h = layer - 19;
			int y = o.getY() + 17 + h;
			int[][] horns = {{-6, -3}, {6, -3}, {-6, 3}, {6, 3}, {-3, -6}, {3, -6}};
			for (int[] hn : horns) {
				int sx = hn[0] + (hn[0] < 0 ? -h / 2 : h / 2);
				world.setBlockState(new BlockPos(o.getX() + sx, y, o.getZ() + hn[1]), (h >= 3 ? Blocks.BONE_BLOCK : Blocks.POLISHED_BLACKSTONE).getDefaultState(), Block.NOTIFY_LISTENERS);
			}
		}
	}

	private static void placeShrinePedestal(ServerWorld world, BlockPos center, int r) {
		int minY = world.getBottomY() + 1;
		if (center.getY() <= minY) {
			return;
		}
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				int d2 = dx * dx + dz * dz;
				if (d2 > r * r) {
					continue;
				}
				BlockPos p = new BlockPos(center.getX() + dx, center.getY(), center.getZ() + dz);
				if (!world.getBlockState(p).isOf(Blocks.BEDROCK)) {
					Block b = d2 <= 4 ? Blocks.MAGMA_BLOCK : (d2 <= 16 ? Blocks.RED_NETHER_BRICKS : Blocks.OBSIDIAN);
					world.setBlockState(p, b.getDefaultState(), Block.NOTIFY_LISTENERS);
				}
			}
		}
	}

	private static void corruptShrineGround(ServerWorld world, BlockPos o, int ringRadius, long seed) {
		int minY = world.getBottomY() + 1;
		Random rand = new Random(seed);
		int inner = Math.max(0, ringRadius - 4);
		int placed = 0;
		for (int dx = -ringRadius; dx <= ringRadius; dx++) {
			for (int dz = -ringRadius; dz <= ringRadius; dz++) {
				if (placed > 900) {
					return;
				}
				double d2 = dx * dx + dz * dz;
				if (d2 < inner * inner || d2 > ringRadius * ringRadius) {
					continue;
				}
				if (rand.nextFloat() > 0.65f) {
					continue;
				}
				int x = o.getX() + dx;
				int z = o.getZ() + dz;
				int sy = world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z) - 1;
				if (sy <= minY) {
					continue;
				}
				BlockPos p = new BlockPos(x, sy, z);
				BlockState cur = world.getBlockState(p);
				if (cur.isOf(Blocks.BEDROCK) || cur.isOf(Blocks.NETHERRACK) || cur.isOf(Blocks.CRIMSON_NYLIUM) || cur.isOf(Blocks.MAGMA_BLOCK) || cur.isOf(Blocks.BASALT) || cur.isOf(Blocks.CHEST)) {
					continue;
				}
				boolean wasWater = !cur.getFluidState().isEmpty();
				float f = rand.nextFloat();
				Block b;
				if (wasWater) {
					b = f < 0.45f ? Blocks.OBSIDIAN : (f < 0.8f ? Blocks.NETHERRACK : Blocks.MAGMA_BLOCK);
				} else {
					b = f < 0.52f ? Blocks.NETHERRACK : (f < 0.72f ? Blocks.CRIMSON_NYLIUM : (f < 0.86f ? Blocks.BASALT : Blocks.MAGMA_BLOCK));
				}
				world.setBlockState(p, b.getDefaultState(), Block.NOTIFY_LISTENERS);
				placed++;
				if (!wasWater && f > 0.88f && world.getBlockState(p.up()).isAir()) {
					world.setBlockState(p.up(), (rand.nextBoolean() ? Blocks.FIRE : Blocks.SOUL_FIRE).getDefaultState(), Block.NOTIFY_LISTENERS);
				}
			}
		}
	}

	private static void carveShrineSlash(ServerWorld world, BlockPos o, long seed, int r) {
		Random rand = new Random(seed);
		double a = rand.nextDouble() * Math.PI * 2.0;
		double ca = Math.cos(a);
		double sa = Math.sin(a);
		int minY = world.getBottomY() + 1;
		for (int dist = 23; dist <= r; dist++) {
			int cx = o.getX() + (int) Math.round(ca * dist);
			int cz = o.getZ() + (int) Math.round(sa * dist);
			for (int w = -1; w <= 1; w++) {
				int wx = cx + (int) Math.round(-sa * w);
				int wz = cz + (int) Math.round(ca * w);
				for (int y = o.getY() + 10; y > Math.max(minY, o.getY() - 22); y--) {
					BlockPos p = new BlockPos(wx, y, wz);
					if (!world.getBlockState(p).isOf(Blocks.BEDROCK)) {
						world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
					}
				}
			}
		}
	}

	private static void releaseFrozen(ServerWorld world, ActiveStrike strike) {
		for (UUID id : strike.frozenEntities) {
			Entity entity = world.getEntity(id);
			if (entity != null) {
				entity.setNoGravity(false);
				entity.fallDistance = 0.0f;
				Vec3d saved = strike.frozenVelocities.get(id);
				if (saved != null) {
					entity.setVelocity(saved);
					entity.velocityDirty = true;
				}
			}
		}
		strike.frozenEntities.clear();
		strike.frozenVelocities.clear();
	}

	private static void spawnBolt(ServerWorld world, double x, double y, double z, boolean cosmetic) {
		LightningEntity bolt = new LightningEntity(EntityType.LIGHTNING_BOLT, world);
		bolt.refreshPositionAfterTeleport(x, y, z);
		bolt.setCosmetic(cosmetic);
		world.spawnEntity(bolt);
	}

	private static void applyBlastDamage(ServerWorld world, ActiveStrike strike, Vec3d center, double radius, float damage, double knockback, double upward) {
		RegistryEntry<DamageType> entry = world.getRegistryManager().getOrThrow(RegistryKeys.DAMAGE_TYPE).getOrThrow(strike.type.damageKey);
		DamageSource source = new DamageSource(entry);
		double rSq = radius * radius;
		List<Entity> targets = world.getOtherEntities(null, Box.of(center, radius * 2.0, radius * 2.0, radius * 2.0), e -> !(e instanceof PlayerEntity p && p.isSpectator()));
		for (Entity entity : targets) {
			if (strike.friendlyEntities.contains(entity.getUuid()) || (strike.type == StrikeType.SHRINE && entity instanceof SukunaBossEntity)) {
				continue;
			}
			Vec3d delta = entity.getEntityPos().subtract(center);
			double dSq = delta.lengthSquared();
			if (dSq > rSq) {
				continue;
			}
			double dist = Math.max(Math.sqrt(dSq), 0.5);
			double falloff = 1.0 - (dist / radius);
			if (damage > 0.0f && entity instanceof LivingEntity) {
				if (entity instanceof PlayerEntity p && p.isCreative()) {
					continue;
				}
				entity.damage(world, source, (float) (damage * (0.25 + 0.75 * falloff)));
			}
			Vec3d push = delta.multiply(1.0 / dist).multiply(knockback * (0.3 + 0.7 * falloff));
			entity.addVelocity(push.x, upward * (0.3 + 0.7 * falloff), push.z);
			entity.velocityDirty = true;
		}
	}

	private static void carveStarfallCrater(ServerWorld world, ActiveStrike strike) {
		BlockPos o = strike.origin;
		int r = strike.type.radius;
		int minY = world.getBottomY() + 1;
		Random rand = new Random(strike.seed);
		int debrisCount = 0;
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d > r) {
					continue;
				}
				double norm = d / r;
				int bowlDepth = (int) Math.round((1.0 - norm * norm) * (o.getY() - minY));
				int top = o.getY() + 18;
				int floorY = Math.max(minY, o.getY() - bowlDepth);
				for (int y = top; y > floorY; y--) {
					BlockPos p = new BlockPos(o.getX() + dx, y, o.getZ() + dz);
					BlockState current = world.getBlockState(p);
					if (current.isAir() || current.isOf(Blocks.BEDROCK)) {
						continue;
					}
					if (debrisCount < 48 && y == o.getY() && rand.nextFloat() < 0.08f && d > 8.0) {
						FallingBlockEntity fb = FallingBlockEntity.spawnFromBlock(world, p, current);
						fb.dropItem = false;
						fb.setVelocity(dx / d * (0.8 + rand.nextDouble() * 0.9), 1.0 + rand.nextDouble() * 0.9, dz / d * (0.8 + rand.nextDouble() * 0.9));
						fb.velocityDirty = true;
						debrisCount++;
					} else {
						world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
					}
				}
				BlockPos floorPos = new BlockPos(o.getX() + dx, floorY, o.getZ() + dz);
				if (!world.getBlockState(floorPos).isOf(Blocks.BEDROCK)) {
					float f = rand.nextFloat();
					if (norm < 0.35) {
						world.setBlockState(floorPos, (f < 0.45 ? Blocks.MAGMA_BLOCK : f < 0.75 ? Blocks.OBSIDIAN : Blocks.CRYING_OBSIDIAN).getDefaultState(), Block.NOTIFY_LISTENERS);
					} else if (norm < 0.75) {
						world.setBlockState(floorPos, (f < 0.5 ? Blocks.BLACKSTONE : f < 0.8 ? Blocks.BASALT : Blocks.MAGMA_BLOCK).getDefaultState(), Block.NOTIFY_LISTENERS);
					} else if (f < 0.65) {
						world.setBlockState(floorPos, (f < 0.25 ? Blocks.GLASS : Blocks.SMOOTH_BASALT).getDefaultState(), Block.NOTIFY_LISTENERS);
					}
					if (norm < 0.65 && rand.nextFloat() < 0.16f && world.getBlockState(floorPos.up()).isAir()) {
						world.setBlockState(floorPos.up(), Blocks.FIRE.getDefaultState(), Block.NOTIFY_LISTENERS);
					}
				}
			}
		}
		BlockPos core = new BlockPos(o.getX(), Math.max(minY + 14, o.getY() - 22), o.getZ());
		int mr = 13;
		for (int dx = -mr; dx <= mr; dx++) {
			for (int dy = -mr; dy <= mr; dy++) {
				for (int dz = -mr; dz <= mr; dz++) {
					double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
					double jitter = 0.8 + 0.35 * Math.sin(dx * 0.7) * Math.cos(dy * 0.65) * Math.sin(dz * 0.7);
					if (d <= mr * jitter) {
						BlockPos p = core.add(dx, dy, dz);
						if (!world.getBlockState(p).isOf(Blocks.BEDROCK)) {
							float f = rand.nextFloat();
							Block b = d < 5.0 ? Blocks.MAGMA_BLOCK : (f < 0.38 ? Blocks.OBSIDIAN : f < 0.72 ? Blocks.GILDED_BLACKSTONE : Blocks.CRYING_OBSIDIAN);
							world.setBlockState(p, b.getDefaultState(), Block.NOTIFY_LISTENERS);
						}
					}
				}
			}
		}
	}

	private static void carveSingularityCrater(ServerWorld world, ActiveStrike strike, Vec3d core) {
		BlockPos c = BlockPos.ofFloored(core);
		int r = 52;
		int bottomVoid = world.getBottomY();
		Random rand = new Random(strike.seed);
		for (int dx = -30; dx <= 30; dx++) {
			for (int dz = -30; dz <= 30; dz++) {
				if (dx * dx + dz * dz <= 900) {
					for (int y = c.getY() + 18; y >= bottomVoid; y--) {
						world.setBlockState(new BlockPos(c.getX() + dx, y, c.getZ() + dz), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
					}
				}
			}
		}
		for (int dx = -r; dx <= r; dx++) {
			for (int dy = -r; dy <= r; dy++) {
				for (int dz = -r; dz <= r; dz++) {
					int y = c.getY() + dy;
					if (y < bottomVoid) {
						continue;
					}
					double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
					if (d > r + 0.5) {
						continue;
					}
					BlockPos p = new BlockPos(c.getX() + dx, y, c.getZ() + dz);
					if (world.getBlockState(p).isAir()) {
						continue;
					}
					if (d >= r - 1.8 && y > bottomVoid + 2) {
						float f = rand.nextFloat();
						Block shell = f < 0.4 ? Blocks.OBSIDIAN : f < 0.72 ? Blocks.CRYING_OBSIDIAN : (f < 0.9 ? Blocks.AMETHYST_BLOCK : Blocks.MAGMA_BLOCK);
						world.setBlockState(p, shell.getDefaultState(), Block.NOTIFY_LISTENERS);
					} else {
						world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
					}
				}
			}
		}
		for (int i = 0; i < 20; i++) {
			double a = i * (Math.PI / 10.0) + rand.nextDouble() * 0.25;
			double rad = 14.0 + rand.nextDouble() * 20.0;
			BlockPos sp = c.add((int) Math.round(Math.cos(a) * rad), (int) Math.round((rand.nextDouble() - 0.5) * 16.0), (int) Math.round(Math.sin(a) * rad));
			if (sp.getY() > bottomVoid + 2) {
				Block mat = i % 3 == 0 ? Blocks.AMETHYST_BLOCK : (i % 2 == 0 ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN);
				world.setBlockState(sp, mat.getDefaultState(), Block.NOTIFY_LISTENERS);
				world.setBlockState(sp.up(), Blocks.AMETHYST_CLUSTER.getDefaultState(), Block.NOTIFY_LISTENERS);
			}
		}
	}

	private static void carveHeliosCrater(ServerWorld world, ActiveStrike strike) {
		BlockPos o = strike.origin;
		int r = strike.type.radius;
		int minY = world.getBottomY() + 1;
		Random rand = new Random(strike.seed);
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d > r) {
					continue;
				}
				double norm = d / r;
				int depth = (int) Math.round((1.0 - norm) * 12.0);
				int floorY = Math.max(minY, o.getY() - depth);
				for (int y = o.getY() + 12; y > floorY; y--) {
					BlockPos p = new BlockPos(o.getX() + dx, y, o.getZ() + dz);
					if (!world.getBlockState(p).isAir() && !world.getBlockState(p).isOf(Blocks.BEDROCK)) {
						world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
					}
				}
				BlockPos floorPos = new BlockPos(o.getX() + dx, floorY, o.getZ() + dz);
				if (!world.getBlockState(floorPos).isOf(Blocks.BEDROCK)) {
					Block b = norm < 0.45 ? Blocks.MAGMA_BLOCK : (rand.nextFloat() < 0.45 ? Blocks.ORANGE_STAINED_GLASS : Blocks.SMOOTH_BASALT);
					world.setBlockState(floorPos, b.getDefaultState(), Block.NOTIFY_LISTENERS);
				}
			}
		}
		for (int y = o.getY() + 14; y >= world.getBottomY(); y--) {
			for (int dx = -16; dx <= 16; dx++) {
				for (int dz = -16; dz <= 16; dz++) {
					int d2 = dx * dx + dz * dz;
					if (d2 <= 256) {
						BlockPos p = new BlockPos(o.getX() + dx, y, o.getZ() + dz);
						if (d2 >= 225 && y > world.getBottomY() + 1) {
							world.setBlockState(p, (y % 4 == 0 ? Blocks.GLOWSTONE : Blocks.YELLOW_STAINED_GLASS).getDefaultState(), Block.NOTIFY_LISTENERS);
						} else {
							world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
						}
					}
				}
			}
		}
		for (int ray = 0; ray < 6; ray++) {
			double a = ray * (Math.PI / 3.0);
			double ca = Math.cos(a);
			double sa = Math.sin(a);
			int ox = o.getX() + (int) Math.round(ca * 21.0);
			int oz = o.getZ() + (int) Math.round(sa * 21.0);
			int baseY = Math.max(minY + 1, world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, ox, oz));
			for (int h = 0; h <= 22; h++) {
				for (int px = -1; px <= 1; px++) {
					for (int pz = -1; pz <= 1; pz++) {
						if (h > 14 && (Math.abs(px) + Math.abs(pz) > 1)) {
							continue;
						}
						BlockPos bp = new BlockPos(ox + px, baseY + h, oz + pz);
						Block mat;
						if (h >= 20) {
							mat = Blocks.GLOWSTONE;
						} else if (h % 5 == 0) {
							mat = Blocks.GOLD_BLOCK;
						} else if (Math.abs(px) == 1 && Math.abs(pz) == 1) {
							mat = Blocks.POLISHED_BLACKSTONE;
						} else {
							mat = (h % 2 == 0) ? Blocks.QUARTZ_BLOCK : Blocks.YELLOW_STAINED_GLASS;
						}
						world.setBlockState(bp, mat.getDefaultState(), Block.NOTIFY_LISTENERS);
					}
				}
			}
			for (int dist = 16; dist <= r + 22; dist++) {
				for (int w = -1; w <= 1; w++) {
					int rx = o.getX() + (int) Math.round(ca * dist - sa * w);
					int rz = o.getZ() + (int) Math.round(sa * dist + ca * w);
					int sy = Math.max(minY + 1, world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, rx, rz) - 1);
					BlockPos rp = new BlockPos(rx, sy, rz);
					if (!world.getBlockState(rp).isOf(Blocks.BEDROCK)) {
						world.setBlockState(rp, (w == 0 && dist % 3 == 0 ? Blocks.GLOWSTONE : (w == 0 ? Blocks.GOLD_BLOCK : Blocks.YELLOW_STAINED_GLASS)).getDefaultState(), Block.NOTIFY_LISTENERS);
					}
				}
			}
		}
	}

	private static void carveChronoFloor(ServerWorld world, ActiveStrike strike) {
		BlockPos o = strike.origin;
		int r = strike.type.radius;
		int minY = world.getBottomY() + 1;
		Random rand = new Random(strike.seed);
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d > r) {
					continue;
				}
				double norm = d / r;
				int sy = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, o.getX() + dx, o.getZ() + dz) - 1;
				if (sy <= minY) {
					continue;
				}
				BlockPos p = new BlockPos(o.getX() + dx, sy, o.getZ() + dz);
				if (world.getBlockState(p).isOf(Blocks.BEDROCK)) {
					continue;
				}
				double ring = Math.abs((norm * 5.0) - Math.round(norm * 5.0));
				Block b = ring < 0.16 ? Blocks.QUARTZ_BLOCK : (norm < 0.35 ? Blocks.BLUE_ICE : (rand.nextFloat() < 0.55 ? Blocks.PACKED_ICE : Blocks.TINTED_GLASS));
				world.setBlockState(p, b.getDefaultState(), Block.NOTIFY_LISTENERS);
			}
		}
		for (int i = 0; i < 8; i++) {
			double a = i * (Math.PI / 4.0);
			for (int step = 0; step <= 26; step++) {
				int sx = o.getX() + (int) Math.round(Math.cos(a) * (14.0 + step * 0.72));
				int sz = o.getZ() + (int) Math.round(Math.sin(a) * (14.0 + step * 0.72));
				BlockPos sp = new BlockPos(sx, o.getY() + step, sz);
				if (!world.getBlockState(sp).isOf(Blocks.BEDROCK) && world.getOtherEntities(null, new Box(sp).expand(0.6), e -> e instanceof LivingEntity).isEmpty()) {
					Block mat = step % 4 == 0 ? Blocks.SEA_LANTERN : (step % 2 == 0 ? Blocks.BLUE_ICE : Blocks.QUARTZ_BLOCK);
					world.setBlockState(sp, mat.getDefaultState(), Block.NOTIFY_LISTENERS);
					world.setBlockState(sp.down(), Blocks.PACKED_ICE.getDefaultState(), Block.NOTIFY_LISTENERS);
				}
			}
		}
	}

	private static void carveTempestMiniCrater(ServerWorld world, BlockPos o, int r, long seed) {
		int minY = world.getBottomY() + 1;
		Random rand = new Random(seed);
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d > r) {
					continue;
				}
				int depth = (int) Math.round((1.0 - (d / r)) * (o.getY() - minY) * 0.65);
				int floorY = Math.max(minY, o.getY() - depth);
				for (int y = o.getY() + 5; y > floorY; y--) {
					BlockPos p = new BlockPos(o.getX() + dx, y, o.getZ() + dz);
					if (!world.getBlockState(p).isOf(Blocks.BEDROCK)) {
						world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
					}
				}
				BlockPos f = new BlockPos(o.getX() + dx, floorY, o.getZ() + dz);
				if (!world.getBlockState(f).isOf(Blocks.BEDROCK)) {
					world.setBlockState(f, (rand.nextFloat() < 0.55 ? Blocks.BLACKSTONE : Blocks.BASALT).getDefaultState(), Block.NOTIFY_LISTENERS);
					if (rand.nextFloat() < 0.22f && world.getBlockState(f.up()).isAir()) {
						world.setBlockState(f.up(), Blocks.SOUL_FIRE.getDefaultState(), Block.NOTIFY_LISTENERS);
					}
				}
			}
		}
		for (int h = 1; h <= 6; h++) {
			BlockPos spike = o.add(0, h - 2, 0);
			if (spike.getY() > minY && !world.getBlockState(spike).isOf(Blocks.BEDROCK)) {
				world.setBlockState(spike, h == 6 ? Blocks.LIGHTNING_ROD.getDefaultState() : Blocks.BASALT.getDefaultState(), Block.NOTIFY_LISTENERS);
			}
		}
	}

	private static void carveTempestLink(ServerWorld world, int x0, int z0, int x1, int z1) {
		int minY = world.getBottomY() + 1;
		int steps = Math.max(Math.abs(x1 - x0), Math.abs(z1 - z0));
		for (int s = 0; s <= steps; s++) {
			double f = steps == 0 ? 0.0 : (double) s / steps;
			int x = (int) Math.round(x0 + (x1 - x0) * f);
			int z = (int) Math.round(z0 + (z1 - z0) * f);
			int sy = Math.max(minY + 1, world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z) - 1);
			BlockPos p = new BlockPos(x, sy, z);
			if (!world.getBlockState(p).isOf(Blocks.BEDROCK)) {
				world.setBlockState(p, Blocks.BASALT.getDefaultState(), Block.NOTIFY_LISTENERS);
				if (s % 3 == 0 && world.getBlockState(p.up()).isAir()) {
					world.setBlockState(p.up(), Blocks.SOUL_FIRE.getDefaultState(), Block.NOTIFY_LISTENERS);
				}
			}
		}
	}

	private StrikeManager() {
	}
}
