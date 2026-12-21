package dev.g1ax.entity;

import dev.g1ax.StrikeType;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.WitherSkeletonEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class G1axBosses {
	public static List<UUID> spawnStrikeGuardians(ServerWorld world, StrikeType type, Vec3d origin) {
		List<UUID> ids = new ArrayList<>();
		switch (type) {
			case SHRINE -> {
				int count = 1 + world.random.nextInt(3);
				for (int i = 0; i < count; i++) {
					double a = i * (Math.PI * 2.0 / count) + 0.5;
					Vec3d p = surfaceAt(world, origin.x + Math.cos(a) * 14.0, origin.z + Math.sin(a) * 14.0, origin.y + 1.0);
					ids.add(spawnElite(world, p, "Shrine Acolyte", Formatting.RED, 65.0, 7.0, Items.IRON_SWORD, Items.IRON_HELMET, Items.CHAINMAIL_CHESTPLATE));
				}
			}
			case STARFALL -> {
				if (world.random.nextFloat() < 0.55f) {
					Vec3d p = surfaceAt(world, origin.x + 18.0, origin.z, origin.y + 1.0);
					ids.add(spawnElite(world, p, "Starfall Colossus", Formatting.GOLD, 110.0, 9.0, Items.MACE, Items.GOLDEN_HELMET, Items.IRON_CHESTPLATE));
				}
			}
			case SINGULARITY -> {
				if (world.random.nextFloat() < 0.55f) {
					Vec3d p = surfaceAt(world, origin.x + 60.0, origin.z + 6.0, origin.y + 1.0);
					ids.add(spawnElite(world, p, "Abyssal Sentinel", Formatting.DARK_PURPLE, 115.0, 9.0, Items.DIAMOND_AXE, Items.IRON_HELMET, Items.DIAMOND_CHESTPLATE));
				}
			}
			case HELIOS -> {
				if (world.random.nextFloat() < 0.55f) {
					Vec3d p = surfaceAt(world, origin.x + 22.0, origin.z, origin.y + 1.0);
					ids.add(spawnElite(world, p, "Helios Sentinel", Formatting.YELLOW, 90.0, 8.0, Items.GOLDEN_SWORD, Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE));
				}
			}
			case TEMPEST -> {
				if (world.random.nextFloat() < 0.55f) {
					Vec3d p = surfaceAt(world, origin.x + 16.0, origin.z + 14.0, origin.y + 1.0);
					ids.add(spawnElite(world, p, "Tempest Herald", Formatting.AQUA, 95.0, 8.0, Items.TRIDENT, Items.IRON_HELMET, Items.IRON_CHESTPLATE));
				}
			}
			case TUNNEL -> {
				if (world.random.nextFloat() < 0.6f) {
					ids.add(spawnElite(world, origin.add(3.0, 1.0, 3.0), "Core Juggernaut", Formatting.LIGHT_PURPLE, 105.0, 9.0, Items.IRON_PICKAXE, Items.IRON_HELMET, Items.DIAMOND_CHESTPLATE));
				}
			}
			case CHRONO -> {
			}
		}
		return ids;
	}

	private static Vec3d surfaceAt(ServerWorld world, double x, double z, double fallbackY) {
		int bx = (int) Math.floor(x);
		int bz = (int) Math.floor(z);
		int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, bx, bz);
		return new Vec3d(x, Math.max(world.getBottomY() + 2, y > world.getBottomY() + 2 ? y : fallbackY), z);
	}

	private static UUID spawnElite(ServerWorld world, Vec3d pos, String name, Formatting color, double hp, double dmg, Item weapon, Item helm, Item chest) {
		WitherSkeletonEntity mob = new WitherSkeletonEntity(EntityType.WITHER_SKELETON, world);
		mob.refreshPositionAndAngles(pos.x, pos.y, pos.z, world.random.nextFloat() * 360.0f, 0.0f);
		mob.setCustomName(Text.literal(name).formatted(color, Formatting.BOLD));
		mob.setCustomNameVisible(true);
		mob.setPersistent();
		if (mob.getAttributeInstance(EntityAttributes.MAX_HEALTH) != null) {
			mob.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(hp);
		}
		if (mob.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE) != null) {
			mob.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE).setBaseValue(dmg);
		}
		if (mob.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE) != null) {
			mob.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE).setBaseValue(0.45);
		}
		if (mob.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED) != null) {
			mob.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED).setBaseValue(0.29);
		}
		mob.setHealth((float) hp);
		mob.equipStack(EquipmentSlot.MAINHAND, new ItemStack(weapon));
		mob.equipStack(EquipmentSlot.HEAD, new ItemStack(helm));
		mob.equipStack(EquipmentSlot.CHEST, new ItemStack(chest));
		mob.setEquipmentDropChance(EquipmentSlot.MAINHAND, 0.1f);
		world.spawnEntity(mob);
		return mob.getUuid();
	}

	private G1axBosses() {
	}
}
