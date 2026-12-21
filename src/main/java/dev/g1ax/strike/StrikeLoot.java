package dev.g1ax.strike;

import dev.g1ax.StrikeType;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;

import java.util.ArrayList;
import java.util.List;

public final class StrikeLoot {
	public static void spawnStrikeChests(ServerWorld world, StrikeType type, BlockPos origin) {
		switch (type) {
			case SHRINE -> {
				placeChest(world, origin.add(-4, 1, -3), buildShrineLoot(world, 0));
				placeChest(world, origin.add(4, 1, -3), buildShrineLoot(world, 1));
				placeChest(world, origin.add(-4, 1, 3), buildShrineLoot(world, 2));
				placeChest(world, origin.add(4, 1, 3), buildShrineLoot(world, 3));
			}
			case SINGULARITY -> {
				placeChestAtSurface(world, origin.add(28, 0, 0), buildSingularityLoot(world, 0));
				placeChestAtSurface(world, origin.add(-28, 0, 0), buildSingularityLoot(world, 1));
			}
			case STARFALL -> {
				placeChestAtSurface(world, origin.add(16, 0, 0), buildStarfallLoot(world, 0));
				placeChestAtSurface(world, origin.add(-16, 0, 0), buildStarfallLoot(world, 1));
			}
			case HELIOS -> {
				placeChestAtSurface(world, origin.add(24, 0, 0), buildHeliosLoot(world));
				placeChestAtSurface(world, origin.add(-24, 0, 0), buildHeliosLoot(world));
			}
			case CHRONO -> placeChestAtSurface(world, origin.add(0, 0, 8), buildChronoLoot(world));
			case TEMPEST -> {
				placeChestAtSurface(world, origin.add(10, 0, 10), buildTempestLoot(world));
				placeChestAtSurface(world, origin.add(-10, 0, -10), buildTempestLoot(world));
			}
			case TUNNEL -> placeChest(world, origin.add(0, 1, 0), buildTunnelLoot(world));
		}
	}

	public static ItemStack createSukunaDrop(ServerWorld world) {
		Registry<Enchantment> reg = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
		ItemStack blade = new ItemStack(Items.NETHERITE_SWORD);
		nameAndLore(blade, "Malevolent Cleaver", Formatting.DARK_RED, "Forged inside the King of Curses' shrine", "Cursed Enchant: Dismantle VIII");
		ItemEnchantmentsComponent.Builder b = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
		addEnch(b, reg, Enchantments.SHARPNESS, 8);
		addEnch(b, reg, Enchantments.SWEEPING_EDGE, 5);
		addEnch(b, reg, Enchantments.FIRE_ASPECT, 3);
		addEnch(b, reg, Enchantments.LOOTING, 5);
		addEnch(b, reg, Enchantments.UNBREAKING, 5);
		addEnch(b, reg, Enchantments.MENDING, 1);
		blade.set(DataComponentTypes.ENCHANTMENTS, b.build());
		return blade;
	}

	public static ItemStack createSukunaFinger() {
		ItemStack finger = new ItemStack(Items.ECHO_SHARD, 3);
		nameAndLore(finger, "Cursed Relic Shard", Formatting.RED, "Radiates dense crimson energy");
		return finger;
	}

	private static List<ItemStack> buildShrineLoot(ServerWorld world, int idx) {
		Registry<Enchantment> reg = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
		List<ItemStack> list = new ArrayList<>();
		if (idx == 0) {
			list.add(createSukunaDrop(world));
			list.add(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 4));
			list.add(new ItemStack(Items.TOTEM_OF_UNDYING, 2));
		} else if (idx == 1) {
			ItemStack plate = new ItemStack(Items.NETHERITE_CHESTPLATE);
			nameAndLore(plate, "Shrine Ward Plate", Formatting.DARK_RED, "Endures endless slashes");
			ItemEnchantmentsComponent.Builder b = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
			addEnch(b, reg, Enchantments.PROTECTION, 6);
			addEnch(b, reg, Enchantments.THORNS, 4);
			addEnch(b, reg, Enchantments.UNBREAKING, 5);
			addEnch(b, reg, Enchantments.MENDING, 1);
			plate.set(DataComponentTypes.ENCHANTMENTS, b.build());
			list.add(plate);
			list.add(new ItemStack(Items.NETHERITE_INGOT, 8));
			list.add(new ItemStack(Items.NETHER_STAR, 2));
		} else if (idx == 2) {
			ItemStack bow = new ItemStack(Items.BOW);
			nameAndLore(bow, "Cleave Greatbow", Formatting.RED, "Fires armor-piercing cursed shafts");
			ItemEnchantmentsComponent.Builder b = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
			addEnch(b, reg, Enchantments.POWER, 7);
			addEnch(b, reg, Enchantments.FLAME, 2);
			addEnch(b, reg, Enchantments.INFINITY, 1);
			addEnch(b, reg, Enchantments.PUNCH, 3);
			addEnch(b, reg, Enchantments.UNBREAKING, 5);
			bow.set(DataComponentTypes.ENCHANTMENTS, b.build());
			list.add(bow);
			list.add(new ItemStack(Items.ARROW, 1));
			list.add(new ItemStack(Items.GOLDEN_APPLE, 12));
		} else {
			ItemStack helm = new ItemStack(Items.NETHERITE_HELMET);
			nameAndLore(helm, "Domain Crown", Formatting.DARK_RED, "Worn by survivors of the shrine");
			ItemEnchantmentsComponent.Builder b = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
			addEnch(b, reg, Enchantments.PROTECTION, 6);
			addEnch(b, reg, Enchantments.RESPIRATION, 4);
			addEnch(b, reg, Enchantments.UNBREAKING, 5);
			addEnch(b, reg, Enchantments.MENDING, 1);
			helm.set(DataComponentTypes.ENCHANTMENTS, b.build());
			list.add(helm);
			list.add(createSukunaFinger());
			list.add(new ItemStack(Items.DIAMOND_BLOCK, 4));
		}
		return list;
	}

	private static List<ItemStack> buildSingularityLoot(ServerWorld world, int idx) {
		Registry<Enchantment> reg = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
		List<ItemStack> list = new ArrayList<>();
		if (idx == 0) {
			ItemStack sword = new ItemStack(Items.NETHERITE_SWORD);
			nameAndLore(sword, "Event Horizon Blade", Formatting.LIGHT_PURPLE, "Torn free from a collapsing void");
			ItemEnchantmentsComponent.Builder b = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
			addEnch(b, reg, Enchantments.SHARPNESS, 7);
			addEnch(b, reg, Enchantments.KNOCKBACK, 4);
			addEnch(b, reg, Enchantments.LOOTING, 4);
			addEnch(b, reg, Enchantments.UNBREAKING, 5);
			addEnch(b, reg, Enchantments.MENDING, 1);
			sword.set(DataComponentTypes.ENCHANTMENTS, b.build());
			list.add(sword);
			list.add(new ItemStack(Items.NETHERITE_BLOCK, 2));
			list.add(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 3));
		} else {
			ItemStack boots = new ItemStack(Items.NETHERITE_BOOTS);
			nameAndLore(boots, "Voidwalker Boots", Formatting.DARK_PURPLE, "Step past gravity itself");
			ItemEnchantmentsComponent.Builder b = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
			addEnch(b, reg, Enchantments.PROTECTION, 5);
			addEnch(b, reg, Enchantments.FEATHER_FALLING, 6);
			addEnch(b, reg, Enchantments.SOUL_SPEED, 4);
			addEnch(b, reg, Enchantments.UNBREAKING, 5);
			b.set(reg.getOrThrow(Enchantments.MENDING), 1);
			boots.set(DataComponentTypes.ENCHANTMENTS, b.build());
			list.add(boots);
			list.add(new ItemStack(Items.ECHO_SHARD, 8));
			list.add(new ItemStack(Items.CRYING_OBSIDIAN, 32));
			list.add(new ItemStack(Items.AMETHYST_BLOCK, 16));
		}
		return list;
	}

	private static List<ItemStack> buildStarfallLoot(ServerWorld world, int idx) {
		Registry<Enchantment> reg = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
		List<ItemStack> list = new ArrayList<>();
		if (idx == 0) {
			ItemStack mace = new ItemStack(Items.MACE);
			nameAndLore(mace, "Starfall Hammer", Formatting.GOLD, "Carries the weight of a falling rock");
			ItemEnchantmentsComponent.Builder b = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
			addEnch(b, reg, Enchantments.DENSITY, 6);
			addEnch(b, reg, Enchantments.BREACH, 4);
			addEnch(b, reg, Enchantments.WIND_BURST, 3);
			addEnch(b, reg, Enchantments.UNBREAKING, 5);
			addEnch(b, reg, Enchantments.MENDING, 1);
			mace.set(DataComponentTypes.ENCHANTMENTS, b.build());
			list.add(mace);
		} else {
			ItemStack pick = new ItemStack(Items.NETHERITE_PICKAXE);
			nameAndLore(pick, "Magma Forged Pickaxe", Formatting.GOLD, "Tempered in the impact crater");
			ItemEnchantmentsComponent.Builder b = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
			addEnch(b, reg, Enchantments.EFFICIENCY, 7);
			addEnch(b, reg, Enchantments.FORTUNE, 4);
			addEnch(b, reg, Enchantments.UNBREAKING, 5);
			addEnch(b, reg, Enchantments.MENDING, 1);
			pick.set(DataComponentTypes.ENCHANTMENTS, b.build());
			list.add(pick);
		}
		list.add(new ItemStack(Items.NETHERITE_INGOT, 4));
		list.add(new ItemStack(Items.GOLD_BLOCK, 8));
		list.add(new ItemStack(Items.GOLDEN_APPLE, 8));
		return list;
	}

	private static List<ItemStack> buildHeliosLoot(ServerWorld world) {
		Registry<Enchantment> reg = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
		List<ItemStack> list = new ArrayList<>();
		ItemStack blade = new ItemStack(Items.GOLDEN_SWORD);
		nameAndLore(blade, "Helios Sunblade", Formatting.YELLOW, "Charged with orbital light");
		ItemEnchantmentsComponent.Builder b = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
		addEnch(b, reg, Enchantments.SHARPNESS, 7);
		addEnch(b, reg, Enchantments.FIRE_ASPECT, 4);
		addEnch(b, reg, Enchantments.UNBREAKING, 10);
		addEnch(b, reg, Enchantments.MENDING, 1);
		blade.set(DataComponentTypes.ENCHANTMENTS, b.build());
		list.add(blade);
		list.add(new ItemStack(Items.GOLD_BLOCK, 12));
		list.add(new ItemStack(Items.BLAZE_ROD, 12));
		list.add(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 2));
		return list;
	}

	private static List<ItemStack> buildChronoLoot(ServerWorld world) {
		Registry<Enchantment> reg = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
		List<ItemStack> list = new ArrayList<>();
		ItemStack legs = new ItemStack(Items.DIAMOND_LEGGINGS);
		nameAndLore(legs, "Chrono Greaves", Formatting.AQUA, "Sealed in motionless ice");
		ItemEnchantmentsComponent.Builder b = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
		addEnch(b, reg, Enchantments.PROTECTION, 5);
		addEnch(b, reg, Enchantments.UNBREAKING, 5);
		addEnch(b, reg, Enchantments.MENDING, 1);
		legs.set(DataComponentTypes.ENCHANTMENTS, b.build());
		list.add(legs);
		list.add(new ItemStack(Items.CLOCK, 1));
		list.add(new ItemStack(Items.ECHO_SHARD, 6));
		list.add(new ItemStack(Items.BLUE_ICE, 32));
		return list;
	}

	private static List<ItemStack> buildTempestLoot(ServerWorld world) {
		Registry<Enchantment> reg = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
		List<ItemStack> list = new ArrayList<>();
		ItemStack trident = new ItemStack(Items.TRIDENT);
		nameAndLore(trident, "Tempest Spear", Formatting.BLUE, "Calls forked thunder");
		ItemEnchantmentsComponent.Builder b = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
		addEnch(b, reg, Enchantments.CHANNELING, 1);
		addEnch(b, reg, Enchantments.LOYALTY, 5);
		addEnch(b, reg, Enchantments.IMPALING, 7);
		addEnch(b, reg, Enchantments.UNBREAKING, 5);
		trident.set(DataComponentTypes.ENCHANTMENTS, b.build());
		list.add(trident);
		list.add(new ItemStack(Items.DIAMOND, 16));
		list.add(new ItemStack(Items.COPPER_BLOCK, 12));
		return list;
	}

	private static List<ItemStack> buildTunnelLoot(ServerWorld world) {
		Registry<Enchantment> reg = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
		List<ItemStack> list = new ArrayList<>();
		ItemStack pick = new ItemStack(Items.NETHERITE_PICKAXE);
		nameAndLore(pick, "Core Bore Pickaxe", Formatting.LIGHT_PURPLE, "Carves bedrock chambers clean");
		ItemEnchantmentsComponent.Builder b = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
		addEnch(b, reg, Enchantments.EFFICIENCY, 8);
		addEnch(b, reg, Enchantments.FORTUNE, 5);
		addEnch(b, reg, Enchantments.UNBREAKING, 6);
		addEnch(b, reg, Enchantments.MENDING, 1);
		pick.set(DataComponentTypes.ENCHANTMENTS, b.build());
		list.add(pick);
		list.add(new ItemStack(Items.ANCIENT_DEBRIS, 12));
		list.add(new ItemStack(Items.DIAMOND_BLOCK, 3));
		list.add(new ItemStack(Items.TNT, 24));
		return list;
	}

	private static void addEnch(ItemEnchantmentsComponent.Builder b, Registry<Enchantment> reg, RegistryKey<Enchantment> key, int lvl) {
		reg.getOptional(key).ifPresent(entry -> b.set(entry, lvl));
	}

	private static void nameAndLore(ItemStack stack, String name, Formatting color, String... loreLines) {
		stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal(name).formatted(color, Formatting.BOLD));
		List<Text> lore = new ArrayList<>();
		for (String line : loreLines) {
			lore.add(Text.literal(line).formatted(Formatting.GRAY));
		}
		stack.set(DataComponentTypes.LORE, new LoreComponent(lore));
	}

	private static void placeChestAtSurface(ServerWorld world, BlockPos approx, List<ItemStack> items) {
		int y = Math.max(world.getBottomY() + 2, world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, approx.getX(), approx.getZ()));
		placeChest(world, new BlockPos(approx.getX(), y, approx.getZ()), items);
	}

	private static void placeChest(ServerWorld world, BlockPos pos, List<ItemStack> items) {
		if (pos.getY() <= world.getBottomY() + 1 || world.getBlockState(pos).isOf(Blocks.BEDROCK)) {
			return;
		}
		world.setBlockState(pos, Blocks.CHEST.getDefaultState(), Block.NOTIFY_LISTENERS);
		world.setBlockState(pos.up(), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
		if (world.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
			int slot = 0;
			for (ItemStack stack : items) {
				if (slot >= chest.size()) {
					break;
				}
				chest.setStack(slot++, stack);
			}
			chest.markDirty();
		}
	}

	private StrikeLoot() {
	}
}
