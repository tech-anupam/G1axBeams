package dev.g1ax.strike;

import dev.g1ax.StrikeType;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class ActiveStrike {
	public final int uid;
	public final StrikeType type;
	public BlockPos origin;
	public final RegistryKey<World> dimension;
	public final int startTick;
	public final long seed;
	public final UUID owner;
	public final int lockedEntityId;
	public final Set<UUID> frozenEntities = new HashSet<>();
	public final Map<UUID, net.minecraft.util.math.Vec3d> frozenVelocities = new HashMap<>();
	public final Set<UUID> orbitingBlocks = new HashSet<>();
	public final Set<UUID> friendlyEntities = new HashSet<>();
	public int subStrikeMask = 0;
	public boolean impactDone = false;
	public int templePlaced = 0;
	public boolean lootSpawned = false;
	public boolean bossSpawned = false;

	public ActiveStrike(int uid, StrikeType type, BlockPos origin, RegistryKey<World> dimension, int startTick, long seed, UUID owner, int lockedEntityId) {
		this.uid = uid;
		this.type = type;
		this.origin = origin;
		this.dimension = dimension;
		this.startTick = startTick;
		this.seed = seed;
		this.owner = owner;
		this.lockedEntityId = lockedEntityId;
	}

	public static double tempestOffsetX(long seed, int index) {
		long h = mix(seed ^ (index * 0x9E3779B97F4A7C15L));
		double angle = ((h & 0xFFFFL) / 65535.0) * Math.PI * 2.0;
		double dist = index == 0 ? 0.0 : 12.0 + (((h >>> 16) & 0xFFFFL) / 65535.0) * 18.0;
		return Math.cos(angle) * dist;
	}

	public static double tempestOffsetZ(long seed, int index) {
		long h = mix(seed ^ (index * 0x9E3779B97F4A7C15L));
		double angle = ((h & 0xFFFFL) / 65535.0) * Math.PI * 2.0;
		double dist = index == 0 ? 0.0 : 12.0 + (((h >>> 16) & 0xFFFFL) / 65535.0) * 18.0;
		return Math.sin(angle) * dist;
	}

	public static float tempestOffsetXf(long seed, int index) {
		return (float) tempestOffsetX(seed, index);
	}

	public static float tempestOffsetZf(long seed, int index) {
		return (float) tempestOffsetZ(seed, index);
	}

	private static long mix(long z) {
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		return z ^ (z >>> 31);
	}
}
