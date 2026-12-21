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
import java.util.Random;

public final class StrikeLoot {
	public static void spawnStrikeChests(ServerWorld world, StrikeType type, BlockPos origin) {
		Random rand = new Random(world.random.nextLong());
		switch (type) {
			case SHRINE -> {
				BlockPos[] slots = {
					origin.add(-5, 1, -4),
					origin.add(5, 1, -4),
					origin.add(-5, 1, 4),
					origin.add(5, 1, 4)
				};
				int placed = 0;
				for (int i = 0; i < slots.length; i++) {
					if (rand.nextFloat() < 0.45f) {
						placeChest(world, slots[i], buildShrineLoot(world, rand));
						placed++;
					}
				}
				if (placed == 0 && rand.nextFloat() < 0.65f) {
					placeChest(world, slots[rand.nextInt(slots.length)], buildShrineLoot(world, rand));
				}
			}
			case SINGULARITY -> {
				if (rand.nextFloat() < 0.6f) {
					double a = rand.nextDouble() * Math.PI * 2.0;
					placeChestAtSurface(world, origin.add((int) Math.round(Math.cos(a) * 58.0), 0, (int) Math.round(Math.sin(a) * 58.0)), buildSingularityLoot(world, rand));
				}
			}
			case STARFALL -> {
				if (rand.nextFloat() < 0.55f) {
					double a = rand.nextDouble() * Math.PI * 2.0;
					placeChestAtSurface(world, origin.add((int) Math.round(Math.cos(a) * 20.0), 0, (int) Math.round(Math.sin(a) * 20.0)), buildStarfallLoot(world, rand));
				}
			}
			case HELIOS -> {
				if (rand.nextFloat() < 0.55f) {
					double a = rand.nextDouble() * Math.PI * 2.0;
					placeChestAtSurface(world, origin.add((int) Math.round(Math.cos(a) * 24.0), 0, (int) Math.round(Math.sin(a) * 24.0)), buildHeliosLoot(world, rand));
				}
			}
			case CHRONO -> {
				if (rand.nextFloat() < 0.5f) {
					placeChestAtSurface(world, origin.add(rand.nextInt(15) - 7, 0, rand.nextInt(15) - 7), buildChronoLoot(world, rand));
				}
			}
			case TEMPEST -> {
				if (rand.nextFloat() < 0.55f) {
					placeChestAtSurface(world, origin.add(rand.nextInt(21) - 10, 0, rand.nextInt(21) - 10), buildTempestLoot(world, rand));
				}
			}
			case TUNNEL -> {
				if (rand.nextFloat() < 0.65f) {
					placeChest(world, origin.add(0, 1, 0), buildTunnelLoot(world, rand));
				}
			}
		}
	}

	public static ItemStack createSukunaDrop(ServerWorld world) {
		Registry<Enchantment> reg = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
		int sharp = world.random.nextFloat() < 0.25f ? 6 : 5;
		ItemStack blade = new ItemStack(Items.NETHERITE_SWORD);
		nameAndLore(blade, "Malevolent Cleaver", Formatting.DARK_RED, "Relic of the cursed shrine");
		ItemEnchantmentsComponent.Builder b = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
		addEnch(b, reg, Enchantments.SHARPNESS, sharp);
		addEnch(b, reg, Enchantments.SWEEPING_EDGE, 3);
		addEnch(b, reg, Enchantments.FIRE_ASPECT, 2);
		addEnch(b, reg, Enchantments.UNBREAKING, 3);
		blade.set(DataComponentTypes.ENCHANTMENTS, b.build());
		return blade;
	}

	public static ItemStack createSukunaFinger(int count) {
		ItemStack finger = new ItemStack(Items.ECHO_SHARD, Math.max(1, count));
		nameAndLore(finger, "Cursed Relic Shard", Formatting.RED, "Radiates faint crimson energy");
		return finger;
	}

	private static List<ItemStack> buildShrineLoot(ServerWorld world, Random rand) {
		Registry<Enchantment> reg = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
		List<ItemStack> list = new ArrayList<>();
		list.add(new ItemStack(Items.BONE, 4 + rand.nextInt(10)));
		if (rand.nextFloat() < 0.7f) {
			list.add(new ItemStack(Items.GOLD_INGOT, 2 + rand.nextInt(6)));
		}
		if (rand.nextFloat() < 0.55f) {
			list.add(new ItemStack(Items.IRON_INGOT, 3 + rand.nextInt(7)));
		}
		if (rand.nextFloat() < 0.35f) {
			list.add(new ItemStack(Items.GOLDEN_APPLE, 1 + rand.nextInt(2)));
		}
		if (rand.nextFloat() < 0.25f) {
			list.add(createSukunaFinger(1 + rand.nextInt(2)));
		}
		if (rand.nextFloat() < 0.14f) {
			list.add(new ItemStack(Items.TOTEM_OF_UNDYING, 1));
		}
		float relic = rand.nextFloat();
		if (relic < 0.12f) {
			list.add(createSukunaDrop(world));
		} else if (relic < 0.24f) {
			ItemStack plate = new ItemStack(Items.NETHERITE_CHESTPLATE);
			nameAndLore(plate, "Shrine Ward Plate", Formatting.DARK_RED, "Forged in dark flame");
			ItemEnchantmentsComponent.Builder b = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
			addEnch(b, reg, Enchantments.PROTECTION, 3 + (rand.nextFloat() < 0.35f ? 1 : 0));
			addEnch(b, reg, Enchantments.THORNS, 2);
			addEnch(b, reg, Enchantments.UNBREAKING, 3);
			plate.set(DataComponentTypes.ENCHANTMENTS, b.build());
			list.add(plate);
		} else if (relic < 0.36f) {
			ItemStack bow = new ItemStack(Items.BOW);
			nameAndLore(bow, "Cleave Bow", Formatting.RED, "Carries sharp winds");
			ItemEnchantmentsComponent.Builder b = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
			addEnch(b, reg, Enchantments.POWER, 4 + (rand.nextFloat() < 0.3f ? 1 : 0));
			addEnch(b, reg, Enchantments.FLAME, 1);
			addEnch(b, reg, Enchantments.UNBREAKING, 3);
			bow.set(DataComponentTypes.ENCHANTMENTS, b.build());
			list.add(bow);
		}
		if (rand.nextFloat() < 0.45f) {
			list.add(new ItemStack(Items.NETHERRACK, 12 + rand.nextInt(20)));
		}
		if (rand.nextFloat() < 0.08f) {
			list.add(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 1));
		}
		return list;
	}

	private static List<ItemStack> buildSingularityLoot(ServerWorld world, Random rand) {
		Registry<Enchantment> reg = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
		List<ItemStack> list = new ArrayList<>();
		list.add(new ItemStack(Items.CRYING_OBSIDIAN, 4 + rand.nextInt(10)));
		list.add(new ItemStack(Items.AMETHYST_SHARD, 3 + rand.nextInt(6)));
		if (rand.nextFloat() < 0.5f) {
			list.add(new ItemStack(Items.ECHO_SHARD, 1 + rand.nextInt(2)));
		}
		if (rand.nextFloat() < 0.25f) {
			list.add(new ItemStack(Items.NETHERITE_SCRAP, 1 + rand.nextInt(2)));
		}
		if (rand.nextFloat() < 0.22f) {
			ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
			nameAndLore(sword, "Event Horizon Blade", Formatting.LIGHT_PURPLE, "Touched by the void");
			ItemEnchantmentsComponent.Builder b = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
			addEnch(b, reg, Enchantments.SHARPNESS, 4 + (rand.nextFloat() < 0.3f ? 1 : 0));
			addEnch(b, reg, Enchantments.KNOCKBACK, 2);
			addEnch(b, reg, Enchantments.UNBREAKING, 3);
			sword.set(DataComponentTypes.ENCHANTMENTS, b.build());
			list.add(sword);
		}
		if (rand.nextFloat() < 0.18f) {
			ItemStack boots = new ItemStack(Items.DIAMOND_BOOTS);
			nameAndLore(boots, "Voidwalker Boots", Formatting.DARK_PURPLE, "Lightens your step");
			ItemEnchantmentsComponent.Builder b = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
			addEnch(b, reg, Enchantments.FEATHER_FALLING, 4);
			addEnch(b, reg, Enchantments.PROTECTION, 3);
			addEnch(b, reg, Enchantments.UNBREAKING, 3);
			boots.set(DataComponentTypes.ENCHANTMENTS, b.build());
			list.add(boots);
		}
		return list;
	}

	private static List<ItemStack> buildStarfallLoot(ServerWorld world, Random rand) {
		Registry<Enchantment> reg = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
		List<ItemStack> list = new ArrayList<>();
		list.add(new ItemStack(Items.GOLD_INGOT, 3 + rand.nextInt(6)));
		list.add(new ItemStack(Items.FIRE_CHARGE, 2 + rand.nextInt(4)));
		if (rand.nextFloat() < 0.35f) {
			list.add(new ItemStack(Items.IRON_BLOCK, 1 + rand.nextInt(2)));
		}
		if (rand.nextFloat() < 0.25f) {
			list.add(new ItemStack(Items.GOLDEN_APPLE, 1));
		}
		if (rand.nextFloat() < 0.18f) {
			ItemStack mace = new ItemStack(Items.MACE);
			nameAndLore(mace, "Starfall Hammer", Formatting.GOLD, "Weighted like meteor iron");
			ItemEnchantmentsComponent.Builder b = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
			addEnch(b, reg, Enchantments.DENSITY, 3 + (rand.nextFloat() < 0.3f ? 1 : 0));
			addEnch(b, reg, Enchantments.BREACH, 2);
			addEnch(b, reg, Enchantments.UNBREAKING, 3);
			mace.set(DataComponentTypes.ENCHANTMENTS, b.build());
			list.add(mace);
		}
		return list;
	}

	private static List<ItemStack> buildHeliosLoot(ServerWorld world, Random rand) {
		Registry<Enchantment> reg = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
		List<ItemStack> list = new ArrayList<>();
		list.add(new ItemStack(Items.GOLD_INGOT, 4 + rand.nextInt(8)));
		list.add(new ItemStack(Items.GLOWSTONE_DUST, 6 + rand.nextInt(10)));
		if (rand.nextFloat() < 0.45f) {
			list.add(new ItemStack(Items.BLAZE_ROD, 1 + rand.nextInt(3)));
		}
		if (rand.nextFloat() < 0.2f) {
			ItemStack blade = new ItemStack(Items.GOLDEN_SWORD);
			nameAndLore(blade, "Helios Sunblade", Formatting.YELLOW, "Warm with stored daylight");
			ItemEnchantmentsComponent.Builder b = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
			addEnch(b, reg, Enchantments.SHARPNESS, 4);
			addEnch(b, reg, Enchantments.FIRE_ASPECT, 2);
			addEnch(b, reg, Enchantments.UNBREAKING, 5);
			blade.set(DataComponentTypes.ENCHANTMENTS, b.build());
			list.add(blade);
		}
		return list;
	}

	private static List<ItemStack> buildChronoLoot(ServerWorld world, Random rand) {
		Registry<Enchantment> reg = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
		List<ItemStack> list = new ArrayList<>();
		list.add(new ItemStack(Items.BLUE_ICE, 6 + rand.nextInt(10)));
		if (rand.nextFloat() < 0.4f) {
			list.add(new ItemStack(Items.CLOCK, 1));
		}
		if (rand.nextFloat() < 0.3f) {
			list.add(new ItemStack(Items.ECHO_SHARD, 1));
		}
		if (rand.nextFloat() < 0.18f) {
			ItemStack legs = new ItemStack(Items.DIAMOND_LEGGINGS);
			nameAndLore(legs, "Chrono Greaves", Formatting.AQUA, "Still and unbroken");
			ItemEnchantmentsComponent.Builder b = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
			addEnch(b, reg, Enchantments.PROTECTION, 3);
			addEnch(b, reg, Enchantments.UNBREAKING, 3);
			legs.set(DataComponentTypes.ENCHANTMENTS, b.build());
			list.add(legs);
		}
		return list;
	}

	private static List<ItemStack> buildTempestLoot(ServerWorld world, Random rand) {
		Registry<Enchantment> reg = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
		List<ItemStack> list = new ArrayList<>();
		list.add(new ItemStack(Items.COPPER_INGOT, 6 + rand.nextInt(10)));
		if (rand.nextFloat() < 0.45f) {
			list.add(new ItemStack(Items.DIAMOND, 1 + rand.nextInt(2)));
		}
		if (rand.nextFloat() < 0.2f) {
			ItemStack trident = new ItemStack(Items.TRIDENT);
			nameAndLore(trident, "Tempest Spear", Formatting.BLUE, "Hums before a storm");
			ItemEnchantmentsComponent.Builder b = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
			addEnch(b, reg, Enchantments.LOYALTY, 3);
			addEnch(b, reg, Enchantments.IMPALING, 4);
			if (rand.nextFloat() < 0.4f) {
				addEnch(b, reg, Enchantments.CHANNELING, 1);
			}
			addEnch(b, reg, Enchantments.UNBREAKING, 3);
			trident.set(DataComponentTypes.ENCHANTMENTS, b.build());
			list.add(trident);
		}
		return list;
	}

	private static List<ItemStack> buildTunnelLoot(ServerWorld world, Random rand) {
		Registry<Enchantment> reg = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
		List<ItemStack> list = new ArrayList<>();
		list.add(new ItemStack(Items.COAL, 6 + rand.nextInt(12)));
		if (rand.nextFloat() < 0.55f) {
			list.add(new ItemStack(Items.DIAMOND, 1 + rand.nextInt(3)));
		}
		if (rand.nextFloat() < 0.3f) {
			list.add(new ItemStack(Items.ANCIENT_DEBRIS, 1 + rand.nextInt(2)));
		}
		if (rand.nextFloat() < 0.2f) {
			ItemStack pick = new ItemStack(Items.DIAMOND_PICKAXE);
			nameAndLore(pick, "Core Bore Pickaxe", Formatting.LIGHT_PURPLE, "Built for deep rock");
			ItemEnchantmentsComponent.Builder b = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
			addEnch(b, reg, Enchantments.EFFICIENCY, 5);
			addEnch(b, reg, Enchantments.FORTUNE, 2 + (rand.nextFloat() < 0.3f ? 1 : 0));
			addEnch(b, reg, Enchantments.UNBREAKING, 3);
			pick.set(DataComponentTypes.ENCHANTMENTS, b.build());
			list.add(pick);
		}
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
