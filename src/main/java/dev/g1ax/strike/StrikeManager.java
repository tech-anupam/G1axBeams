package dev.g1ax.strike;

import dev.g1ax.StrikeType;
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

	public static boolean isDestructive() {
		return destructive;
	}

	public static void setDestructive(boolean value) {
		destructive = value;
	}

	public static ActiveStrike trigger(ServerWorld world, StrikeType type, BlockPos target, UUID owner) {
		int uid = NEXT_UID.getAndIncrement();
		long seed = world.random.nextLong();
		ActiveStrike strike = new ActiveStrike(uid, type, target.toImmutable(), world.getRegistryKey(), world.getServer().getTicks(), seed, owner);
		ACTIVE.add(strike);

		SyncStrikePayload payload = new SyncStrikePayload(uid, (byte) type.id, strike.origin, seed, strike.dimension);
		for (ServerPlayerEntity player : world.getPlayers()) {
			ServerPlayNetworking.send(player, payload);
		}

		playInitialSound(world, type, strike.origin);
		return strike;
	}

	public static void clearAll(MinecraftServer server) {
		for (ActiveStrike strike : ACTIVE) {
			ServerWorld world = server.getWorld(strike.dimension);
			if (world != null) {
				releaseFrozen(world, strike);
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
				ACTIVE.remove(strike);
			}
		}
	}

	private static void playInitialSound(ServerWorld world, StrikeType type, BlockPos origin) {
		double x = origin.getX() + 0.5;
		double y = origin.getY() + 0.5;
		double z = origin.getZ() + 0.5;
		switch (type) {
			case STARFALL -> world.playSound(null, x, y, z, SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.AMBIENT, 6.0f, 0.55f);
			case SINGULARITY -> world.playSound(null, x, y, z, SoundEvents.BLOCK_END_PORTAL_SPAWN, SoundCategory.AMBIENT, 6.0f, 0.5f);
			case HELIOS -> world.playSound(null, x, y, z, SoundEvents.BLOCK_RESPAWN_ANCHOR_CHARGE, SoundCategory.AMBIENT, 6.0f, 0.6f);
			case CHRONO -> world.playSound(null, x, y, z, SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.AMBIENT, 6.0f, 0.65f);
			case TEMPEST -> world.playSound(null, x, y, z, SoundEvents.ITEM_TRIDENT_THUNDER.value(), SoundCategory.WEATHER, 6.0f, 0.7f);
		}
	}

	private static void tickStrike(ServerWorld world, ActiveStrike strike, int age) {
		Vec3d center = Vec3d.ofCenter(strike.origin);
		switch (strike.type) {
			case STARFALL -> tickStarfall(world, strike, center, age);
			case SINGULARITY -> tickSingularity(world, strike, center, age);
			case HELIOS -> tickHelios(world, strike, center, age);
			case CHRONO -> tickChrono(world, strike, center, age);
			case TEMPEST -> tickTempest(world, strike, center, age);
		}
	}

	private static void tickStarfall(ServerWorld world, ActiveStrike strike, Vec3d center, int age) {
		if (age == 32) {
			world.playSound(null, center.x, center.y, center.z, SoundEvents.ITEM_ELYTRA_FLYING, SoundCategory.AMBIENT, 7.0f, 0.4f);
		}
		if (age >= 24 && age < strike.type.impactTick) {
			double t = (age - 24.0) / (strike.type.impactTick - 24.0);
			Vec3d meteorPos = center.add((1.0 - t) * 42.0, (1.0 - t) * 120.0, (1.0 - t) * -28.0);
			world.spawnParticles(ParticleTypes.FLAME, meteorPos.x, meteorPos.y, meteorPos.z, 18, 2.2, 2.2, 2.2, 0.12);
			world.spawnParticles(ParticleTypes.LAVA, meteorPos.x, meteorPos.y, meteorPos.z, 8, 1.8, 1.8, 1.8, 0.08);
			world.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, meteorPos.x, meteorPos.y, meteorPos.z, 12, 2.5, 2.5, 2.5, 0.06);
		}
		if (!strike.impactDone && age >= strike.type.impactTick) {
			strike.impactDone = true;
			world.playSound(null, center.x, center.y, center.z, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.BLOCKS, 10.0f, 0.42f);
			world.playSound(null, center.x, center.y, center.z, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.BLOCKS, 8.0f, 0.55f);
			world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y + 1.5, center.z, 12, 8.0, 2.0, 8.0, 0.0);
			world.spawnParticles(ParticleTypes.SONIC_BOOM, center.x, center.y + 2.0, center.z, 6, 4.0, 1.0, 4.0, 0.0);
			world.spawnParticles(ParticleTypes.LAVA, center.x, center.y + 2.0, center.z, 90, 10.0, 5.0, 10.0, 0.45);
			applyBlastDamage(world, strike, center, strike.type.radius + 6, 950.0f, 2.2, 1.15);
			if (destructive) {
				carveStarfallCrater(world, strike);
			}
		} else if (strike.impactDone && age < strike.type.impactTick + 55 && age % 3 == 0) {
			world.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, center.x, center.y + 4.0, center.z, 18, 10.0, 6.0, 10.0, 0.09);
			world.spawnParticles(ParticleTypes.FLAME, center.x, center.y + 2.0, center.z, 14, 12.0, 3.0, 12.0, 0.14);
		}
	}

	private static void tickSingularity(ServerWorld world, ActiveStrike strike, Vec3d center, int age) {
		Vec3d core = center.add(0.0, 9.0, 0.0);
		if (age >= 18 && age < strike.type.impactTick) {
			double strength = (age - 18.0) / (strike.type.impactTick - 18.0);
			int count = 16;
			for (int i = 0; i < count; i++) {
				double a = age * 0.25 + (i * Math.PI * 2.0 / count);
				double r = 24.0 * (1.0 - strength * 0.65);
				double px = core.x + Math.cos(a) * r;
				double pz = core.z + Math.sin(a) * r;
				double py = core.y + Math.sin(a * 2.0 + age * 0.12) * 3.0;
				world.spawnParticles(i % 2 == 0 ? ParticleTypes.REVERSE_PORTAL : ParticleTypes.PORTAL, px, py, pz, 2, 0.2, 0.2, 0.2, 0.2);
			}
			double pullRadius = strike.type.radius + 14.0;
			List<Entity> entities = world.getOtherEntities(null, Box.of(core, pullRadius * 2.0, pullRadius * 2.0, pullRadius * 2.0), e -> !(e instanceof PlayerEntity p && p.isSpectator()));
			for (Entity entity : entities) {
				Vec3d delta = core.subtract(entity.getEntityPos());
				double dist = Math.max(delta.length(), 1.5);
				if (dist > pullRadius) {
					continue;
				}
				Vec3d radial = delta.multiply(1.0 / dist);
				Vec3d tangent = new Vec3d(-radial.z, 0.12, radial.x);
				double mag = (0.06 + 0.26 * strength) * Math.min(18.0 / dist, 2.2);
				entity.addVelocity(radial.multiply(mag).add(tangent.multiply(mag * 0.75)));
				entity.velocityDirty = true;
			}
			if (age % 22 == 0) {
				world.playSound(null, core.x, core.y, core.z, SoundEvents.BLOCK_RESPAWN_ANCHOR_AMBIENT, SoundCategory.AMBIENT, 5.0f, (float) (0.55 + strength * 0.9));
			}
		}
		if (!strike.impactDone && age >= strike.type.impactTick) {
			strike.impactDone = true;
			world.playSound(null, core.x, core.y, core.z, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.BLOCKS, 10.0f, 0.35f);
			world.playSound(null, core.x, core.y, core.z, SoundEvents.BLOCK_RESPAWN_ANCHOR_DEPLETE.value(), SoundCategory.BLOCKS, 8.0f, 0.45f);
			world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, core.x, core.y, core.z, 14, 6.0, 6.0, 6.0, 0.0);
			world.spawnParticles(ParticleTypes.END_ROD, core.x, core.y, core.z, 110, 4.0, 4.0, 4.0, 0.75);
			applyBlastDamage(world, strike, core, strike.type.radius + 8, 1200.0f, 2.8, 0.9);
			if (destructive) {
				carveSingularityCrater(world, strike, core);
			}
		}
	}

	private static void tickHelios(ServerWorld world, ActiveStrike strike, Vec3d center, int age) {
		if (age >= 15 && age < strike.type.impactTick) {
			double t = (age - 15.0) / (strike.type.impactTick - 15.0);
			double r = strike.type.radius * (1.0 - t * 0.45);
			for (int i = 0; i < 6; i++) {
				double a = age * 0.14 + i * (Math.PI / 3.0);
				double px = center.x + Math.cos(a) * r;
				double pz = center.z + Math.sin(a) * r;
				world.spawnParticles(ParticleTypes.END_ROD, px, center.y + 1.5, pz, 2, 0.15, 3.0, 0.15, 0.05);
				world.spawnParticles(ParticleTypes.FLAME, px, center.y + 0.8, pz, 2, 0.25, 0.25, 0.25, 0.02);
			}
			if (age == 55 || age == 78) {
				for (int i = 0; i < 3; i++) {
					double a = age * 0.7 + i * (Math.PI * 2.0 / 3.0);
					spawnBolt(world, center.x + Math.cos(a) * 14.0, center.y, center.z + Math.sin(a) * 14.0, true);
				}
			}
		}
		if (!strike.impactDone && age >= strike.type.impactTick) {
			strike.impactDone = true;
			world.playSound(null, center.x, center.y, center.z, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.BLOCKS, 10.0f, 0.65f);
			world.playSound(null, center.x, center.y, center.z, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.BLOCKS, 9.0f, 0.5f);
			world.spawnParticles(ParticleTypes.FLAME, center.x, center.y + 2.0, center.z, 120, 11.0, 4.0, 11.0, 0.55);
			world.spawnParticles(ParticleTypes.END_ROD, center.x, center.y + 6.0, center.z, 90, 4.0, 22.0, 4.0, 0.18);
			applyBlastDamage(world, strike, center, strike.type.radius + 5, 1000.0f, 2.0, 1.35);
			if (destructive) {
				carveHeliosCrater(world, strike);
			}
		}
	}

	private static void tickChrono(ServerWorld world, ActiveStrike strike, Vec3d center, int age) {
		int radius = strike.type.radius;
		if (age >= 18 && age < strike.type.impactTick) {
			if (age % 2 == 0) {
				for (int i = 0; i < 16; i++) {
					double a = age * 0.1 + i * (Math.PI * 2.0 / 16.0);
					double px = center.x + Math.cos(a) * radius;
					double pz = center.z + Math.sin(a) * radius;
					double py = center.y + Math.abs(Math.sin(a * 3.0 + age * 0.08)) * (radius * 0.6);
					world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, px, py, pz, 1, 0.1, 0.1, 0.1, 0.0);
				}
			}
			List<Entity> inside = world.getOtherEntities(null, Box.of(center, radius * 2.0, radius * 2.0, radius * 2.0), e -> !(e instanceof PlayerEntity p && p.isSpectator()));
			for (Entity entity : inside) {
				if (entity.getEntityPos().squaredDistanceTo(center) <= radius * radius) {
					if (strike.frozenEntities.add(entity.getUuid())) {
						entity.setNoGravity(true);
					}
					entity.setVelocity(Vec3d.ZERO);
					entity.velocityDirty = true;
				}
			}
			if (age % 25 == 0) {
				world.playSound(null, center.x, center.y, center.z, SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.AMBIENT, 5.0f, 0.9f + age * 0.008f);
			}
		}
		if (!strike.impactDone && age >= strike.type.impactTick) {
			strike.impactDone = true;
			releaseFrozen(world, strike);
			world.playSound(null, center.x, center.y, center.z, SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.BLOCKS, 10.0f, 0.55f);
			world.playSound(null, center.x, center.y, center.z, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.BLOCKS, 8.0f, 1.35f);
			world.spawnParticles(ParticleTypes.SNOWFLAKE, center.x, center.y + 4.0, center.z, 130, 12.0, 8.0, 12.0, 0.35);
			world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, center.x, center.y + 3.0, center.z, 90, 10.0, 6.0, 10.0, 0.25);
			applyBlastDamage(world, strike, center, radius + 4, 850.0f, 2.4, 0.95);
			if (destructive) {
				carveChronoFloor(world, strike);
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
				world.playSound(null, sx, sy, sz, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.WEATHER, 9.0f, 0.8f - i * 0.05f);
				world.playSound(null, sx, sy, sz, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.BLOCKS, 7.0f, 0.7f);
				world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, sx, sy + 1.5, sz, 65, 4.5, 4.0, 4.5, 0.35);
				world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, sx, sy + 1.0, sz, 4, 3.0, 1.0, 3.0, 0.0);
				applyBlastDamage(world, strike, hitPos, 11.0, 480.0f, 1.6, 0.85);
				if (destructive) {
					carveTempestMiniCrater(world, BlockPos.ofFloored(sx, sy, sz), 8, strike.seed + i * 97L);
				}
			}
		}
		if (!strike.impactDone && age >= strike.type.impactTick) {
			strike.impactDone = true;
			world.playSound(null, center.x, center.y, center.z, SoundEvents.ITEM_TRIDENT_THUNDER.value(), SoundCategory.WEATHER, 10.0f, 0.45f);
			world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, center.x, center.y + 3.0, center.z, 120, 14.0, 5.0, 14.0, 0.55);
			applyBlastDamage(world, strike, center, strike.type.radius + 4, 600.0f, 2.5, 0.65);
		}
	}

	private static void releaseFrozen(ServerWorld world, ActiveStrike strike) {
		for (UUID id : strike.frozenEntities) {
			Entity entity = world.getEntity(id);
			if (entity != null) {
				entity.setNoGravity(false);
			}
		}
		strike.frozenEntities.clear();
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
			Vec3d delta = entity.getEntityPos().subtract(center);
			double dSq = delta.lengthSquared();
			if (dSq > rSq) {
				continue;
			}
			double dist = Math.max(Math.sqrt(dSq), 0.5);
			double falloff = 1.0 - (dist / radius);
			if (entity instanceof LivingEntity) {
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
				int bowlDepth = (int) Math.round((1.0 - norm * norm) * 14.0);
				int top = o.getY() + 12;
				int floorY = Math.max(minY, o.getY() - bowlDepth);
				for (int y = top; y > floorY; y--) {
					BlockPos p = new BlockPos(o.getX() + dx, y, o.getZ() + dz);
					BlockState current = world.getBlockState(p);
					if (current.isAir() || current.isOf(Blocks.BEDROCK)) {
						continue;
					}
					if (debrisCount < 28 && y == o.getY() && rand.nextFloat() < 0.08f && d > 5.0) {
						FallingBlockEntity fb = FallingBlockEntity.spawnFromBlock(world, p, current);
						fb.dropItem = false;
						fb.setVelocity(dx / d * (0.5 + rand.nextDouble() * 0.6), 0.75 + rand.nextDouble() * 0.65, dz / d * (0.5 + rand.nextDouble() * 0.6));
						fb.velocityDirty = true;
						debrisCount++;
					} else {
						world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
					}
				}
				BlockPos floorPos = new BlockPos(o.getX() + dx, floorY, o.getZ() + dz);
				BlockState floorState = world.getBlockState(floorPos);
				if (!floorState.isOf(Blocks.BEDROCK)) {
					float f = rand.nextFloat();
					if (norm < 0.35) {
						world.setBlockState(floorPos, (f < 0.45 ? Blocks.MAGMA_BLOCK : f < 0.75 ? Blocks.OBSIDIAN : Blocks.CRYING_OBSIDIAN).getDefaultState(), Block.NOTIFY_LISTENERS);
					} else if (norm < 0.75) {
						world.setBlockState(floorPos, (f < 0.5 ? Blocks.BLACKSTONE : f < 0.8 ? Blocks.BASALT : Blocks.MAGMA_BLOCK).getDefaultState(), Block.NOTIFY_LISTENERS);
					} else if (f < 0.6) {
						world.setBlockState(floorPos, (f < 0.25 ? Blocks.GLASS : Blocks.SMOOTH_BASALT).getDefaultState(), Block.NOTIFY_LISTENERS);
					}
					if (norm < 0.6 && rand.nextFloat() < 0.14f) {
						BlockPos above = floorPos.up();
						if (world.getBlockState(above).isAir()) {
							world.setBlockState(above, Blocks.FIRE.getDefaultState(), Block.NOTIFY_LISTENERS);
						}
					}
				}
			}
		}
		BlockPos core = new BlockPos(o.getX(), Math.max(minY + 6, o.getY() - 5), o.getZ());
		int mr = 6;
		for (int dx = -mr; dx <= mr; dx++) {
			for (int dy = -mr; dy <= mr; dy++) {
				for (int dz = -mr; dz <= mr; dz++) {
					double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
					double jitter = 0.8 + 0.35 * Math.sin(dx * 0.9) * Math.cos(dy * 0.8) * Math.sin(dz * 0.9);
					if (d <= mr * jitter) {
						BlockPos p = core.add(dx, dy, dz);
						if (!world.getBlockState(p).isOf(Blocks.BEDROCK)) {
							float f = rand.nextFloat();
							Block b = d < 3.0 ? Blocks.MAGMA_BLOCK : (f < 0.4 ? Blocks.OBSIDIAN : f < 0.72 ? Blocks.GILDED_BLACKSTONE : Blocks.CRYING_OBSIDIAN);
							world.setBlockState(p, b.getDefaultState(), Block.NOTIFY_LISTENERS);
						}
					}
				}
			}
		}
	}

	private static void carveSingularityCrater(ServerWorld world, ActiveStrike strike, Vec3d core) {
		BlockPos c = BlockPos.ofFloored(core);
		int r = 19;
		int minY = world.getBottomY() + 1;
		Random rand = new Random(strike.seed);
		for (int dx = -r; dx <= r; dx++) {
			for (int dy = -r; dy <= r; dy++) {
				for (int dz = -r; dz <= r; dz++) {
					int y = c.getY() + dy;
					if (y <= minY) {
						continue;
					}
					double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
					if (d > r + 0.5) {
						continue;
					}
					BlockPos p = new BlockPos(c.getX() + dx, y, c.getZ() + dz);
					BlockState state = world.getBlockState(p);
					if (state.isAir() || state.isOf(Blocks.BEDROCK)) {
						continue;
					}
					if (d >= r - 1.2) {
						float f = rand.nextFloat();
						Block shell = f < 0.45 ? Blocks.OBSIDIAN : f < 0.8 ? Blocks.CRYING_OBSIDIAN : Blocks.AMETHYST_BLOCK;
						world.setBlockState(p, shell.getDefaultState(), Block.NOTIFY_LISTENERS);
					} else {
						world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
					}
				}
			}
		}
		for (int dx = -2; dx <= 2; dx++) {
			for (int dy = -2; dy <= 2; dy++) {
				for (int dz = -2; dz <= 2; dz++) {
					if (dx * dx + dy * dy + dz * dz <= 5) {
						BlockPos p = c.add(dx, dy, dz);
						if (!world.getBlockState(p).isOf(Blocks.BEDROCK)) {
							world.setBlockState(p, (rand.nextFloat() < 0.65 ? Blocks.OBSIDIAN : Blocks.CRYING_OBSIDIAN).getDefaultState(), Block.NOTIFY_LISTENERS);
						}
					}
				}
			}
		}
		for (int i = 0; i < 8; i++) {
			double a = i * (Math.PI / 4.0) + rand.nextDouble() * 0.2;
			double rad = 8.0 + rand.nextDouble() * 5.0;
			int sx = (int) Math.round(Math.cos(a) * rad);
			int sy = (int) Math.round((rand.nextDouble() - 0.5) * 6.0);
			int sz = (int) Math.round(Math.sin(a) * rad);
			BlockPos sp = c.add(sx, sy, sz);
			if (sp.getY() > minY && !world.getBlockState(sp).isOf(Blocks.BEDROCK)) {
				world.setBlockState(sp, (i % 2 == 0 ? Blocks.AMETHYST_BLOCK : Blocks.CRYING_OBSIDIAN).getDefaultState(), Block.NOTIFY_LISTENERS);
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
				int depth = norm < 0.35 ? 10 : (int) Math.round((1.0 - norm) * 8.0);
				int floorY = Math.max(minY, o.getY() - depth);
				for (int y = o.getY() + 10; y > floorY; y--) {
					BlockPos p = new BlockPos(o.getX() + dx, y, o.getZ() + dz);
					BlockState current = world.getBlockState(p);
					if (!current.isAir() && !current.isOf(Blocks.BEDROCK)) {
						world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
					}
				}
				BlockPos floorPos = new BlockPos(o.getX() + dx, floorY, o.getZ() + dz);
				if (!world.getBlockState(floorPos).isOf(Blocks.BEDROCK)) {
					Block b;
					if (norm < 0.25) {
						b = Blocks.YELLOW_STAINED_GLASS;
					} else if (norm < 0.42) {
						b = Blocks.MAGMA_BLOCK;
					} else if (norm < 0.68) {
						b = rand.nextFloat() < 0.4 ? Blocks.ORANGE_STAINED_GLASS : Blocks.SMOOTH_BASALT;
					} else {
						b = rand.nextFloat() < 0.5 ? Blocks.BLACKSTONE : Blocks.GLASS;
					}
					world.setBlockState(floorPos, b.getDefaultState(), Block.NOTIFY_LISTENERS);
					if (norm > 0.25 && norm < 0.5 && rand.nextFloat() < 0.16f && world.getBlockState(floorPos.up()).isAir()) {
						world.setBlockState(floorPos.up(), Blocks.FIRE.getDefaultState(), Block.NOTIFY_LISTENERS);
					}
				}
			}
		}
		for (int dy = 0; dy <= 22; dy++) {
			for (int dx = -4; dx <= 4; dx++) {
				for (int dz = -4; dz <= 4; dz++) {
					if (dx * dx + dz * dz <= 16 && o.getY() - dy > minY) {
						BlockPos p = new BlockPos(o.getX() + dx, o.getY() - dy, o.getZ() + dz);
						if (!world.getBlockState(p).isOf(Blocks.BEDROCK)) {
							world.setBlockState(p, dy == 22 ? Blocks.GLOWSTONE.getDefaultState() : Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
						}
					}
				}
			}
		}
		for (int ray = 0; ray < 6; ray++) {
			double a = ray * (Math.PI / 3.0);
			for (int dist = 5; dist <= r + 10; dist++) {
				int rx = (int) Math.round(Math.cos(a) * dist);
				int rz = (int) Math.round(Math.sin(a) * dist);
				int sy = Math.max(minY + 1, world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, o.getX() + rx, o.getZ() + rz) - 1);
				BlockPos rp = new BlockPos(o.getX() + rx, sy, o.getZ() + rz);
				if (!world.getBlockState(rp).isOf(Blocks.BEDROCK)) {
					world.setBlockState(rp, (dist % 3 == 0 ? Blocks.GLOWSTONE : Blocks.YELLOW_STAINED_GLASS).getDefaultState(), Block.NOTIFY_LISTENERS);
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
				double ring = Math.abs((norm * 4.0) - Math.round(norm * 4.0));
				Block b;
				if (ring < 0.16) {
					b = Blocks.QUARTZ_BLOCK;
				} else if (norm < 0.35) {
					b = Blocks.BLUE_ICE;
				} else if (norm < 0.72) {
					b = rand.nextFloat() < 0.55 ? Blocks.PACKED_ICE : Blocks.TINTED_GLASS;
				} else {
					b = Blocks.CYAN_STAINED_GLASS;
				}
				world.setBlockState(p, b.getDefaultState(), Block.NOTIFY_LISTENERS);
			}
		}
		for (int i = 0; i < 6; i++) {
			double a = i * (Math.PI / 3.0);
			for (int step = 0; step <= 14; step++) {
				int sx = o.getX() + (int) Math.round(Math.cos(a) * (10.0 + step * 0.65));
				int sz = o.getZ() + (int) Math.round(Math.sin(a) * (10.0 + step * 0.65));
				int sy = o.getY() + step;
				BlockPos sp = new BlockPos(sx, sy, sz);
				if (!world.getBlockState(sp).isOf(Blocks.BEDROCK)) {
					Block mat = step % 4 == 0 ? Blocks.SEA_LANTERN : (step % 2 == 0 ? Blocks.BLUE_ICE : Blocks.QUARTZ_BLOCK);
					world.setBlockState(sp, mat.getDefaultState(), Block.NOTIFY_LISTENERS);
					if (step < 10) {
						world.setBlockState(sp.down(), Blocks.PACKED_ICE.getDefaultState(), Block.NOTIFY_LISTENERS);
					}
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
				int depth = (int) Math.round((1.0 - (d / r)) * 5.0);
				int floorY = Math.max(minY, o.getY() - depth);
				for (int y = o.getY() + 4; y > floorY; y--) {
					BlockPos p = new BlockPos(o.getX() + dx, y, o.getZ() + dz);
					if (!world.getBlockState(p).isOf(Blocks.BEDROCK)) {
						world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
					}
				}
				BlockPos f = new BlockPos(o.getX() + dx, floorY, o.getZ() + dz);
				if (!world.getBlockState(f).isOf(Blocks.BEDROCK)) {
					world.setBlockState(f, (rand.nextFloat() < 0.55 ? Blocks.BLACKSTONE : Blocks.BASALT).getDefaultState(), Block.NOTIFY_LISTENERS);
					if (rand.nextFloat() < 0.18f && world.getBlockState(f.up()).isAir()) {
						world.setBlockState(f.up(), Blocks.SOUL_FIRE.getDefaultState(), Block.NOTIFY_LISTENERS);
					}
				}
			}
		}
		for (int h = 1; h <= 4; h++) {
			BlockPos spike = o.add(0, h - 2, 0);
			if (spike.getY() > minY && !world.getBlockState(spike).isOf(Blocks.BEDROCK)) {
				world.setBlockState(spike, h == 4 ? Blocks.LIGHTNING_ROD.getDefaultState() : Blocks.BASALT.getDefaultState(), Block.NOTIFY_LISTENERS);
			}
		}
	}

	private StrikeManager() {
	}
}
