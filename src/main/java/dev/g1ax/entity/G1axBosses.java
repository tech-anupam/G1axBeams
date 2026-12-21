package dev.g1ax.entity;

import dev.g1ax.StrikeType;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.WitherSkeletonEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;

public final class G1axBosses {
	public static void spawnStrikeGuardians(ServerWorld world, StrikeType type, Vec3d origin) {
		switch (type) {
			case SHRINE -> {
				for (int i = 0; i < 3; i++) {
					double a = i * (Math.PI * 2.0 / 3.0) + 0.5;
					spawnElite(world, origin.add(Math.cos(a) * 14.0, 1.5, Math.sin(a) * 14.0), "Shrine Acolyte", Formatting.RED, 110.0, 10.0, Items.NETHERITE_SWORD, Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE);
				}
			}
			case STARFALL -> spawnElite(world, origin.add(12.0, 2.0, 0.0), "Starfall Colossus", Formatting.GOLD, 180.0, 14.0, Items.MACE, Items.GOLDEN_HELMET, Items.NETHERITE_CHESTPLATE);
			case SINGULARITY -> {
				spawnElite(world, origin.add(24.0, 2.0, 8.0), "Abyssal Sentinel", Formatting.DARK_PURPLE, 200.0, 15.0, Items.NETHERITE_AXE, Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE);
				spawnElite(world, origin.add(-24.0, 2.0, -8.0), "Void Reaver", Formatting.LIGHT_PURPLE, 140.0, 12.0, Items.NETHERITE_SWORD, Items.IRON_HELMET, Items.NETHERITE_CHESTPLATE);
			}
			case HELIOS -> {
				spawnElite(world, origin.add(18.0, 2.0, 0.0), "Helios Sentinel", Formatting.YELLOW, 160.0, 12.0, Items.GOLDEN_SWORD, Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE);
				spawnElite(world, origin.add(-18.0, 2.0, 0.0), "Solar Warden", Formatting.GOLD, 140.0, 11.0, Items.GOLDEN_AXE, Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE);
			}
			case TEMPEST -> {
				spawnElite(world, origin.add(12.0, 2.0, 12.0), "Tempest Herald", Formatting.AQUA, 165.0, 12.0, Items.TRIDENT, Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE);
				spawnElite(world, origin.add(-12.0, 2.0, -12.0), "Storm Striker", Formatting.BLUE, 130.0, 10.0, Items.TRIDENT, Items.IRON_HELMET, Items.DIAMOND_CHESTPLATE);
			}
			case TUNNEL -> spawnElite(world, origin.add(2.0, 1.5, 2.0), "Core Juggernaut", Formatting.LIGHT_PURPLE, 190.0, 14.0, Items.NETHERITE_PICKAXE, Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE);
			case CHRONO -> {
			}
		}
	}

	private static void spawnElite(ServerWorld world, Vec3d pos, String name, Formatting color, double hp, double dmg, net.minecraft.item.Item weapon, net.minecraft.item.Item helm, net.minecraft.item.Item chest) {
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
			mob.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE).setBaseValue(0.6);
		}
		if (mob.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED) != null) {
			mob.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED).setBaseValue(0.31);
		}
		mob.setHealth((float) hp);
		mob.equipStack(EquipmentSlot.MAINHAND, new ItemStack(weapon));
		mob.equipStack(EquipmentSlot.HEAD, new ItemStack(helm));
		mob.equipStack(EquipmentSlot.CHEST, new ItemStack(chest));
		mob.setEquipmentDropChance(EquipmentSlot.MAINHAND, 0.15f);
		world.spawnEntity(mob);
	}

	private G1axBosses() {
	}
}
