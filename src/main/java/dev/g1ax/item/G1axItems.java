package dev.g1ax.item;

import dev.g1ax.G1axbeams;
import dev.g1ax.StrikeType;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.text.Text;
import net.minecraft.util.Rarity;

import java.util.EnumMap;
import java.util.Map;

public final class G1axItems {
	public static final Map<StrikeType, BeamDesignatorItem> BY_TYPE = new EnumMap<>(StrikeType.class);

	public static final BeamDesignatorItem STARFALL_DESIGNATOR = register(StrikeType.STARFALL);
	public static final BeamDesignatorItem EVENT_HORIZON_LENS = register(StrikeType.SINGULARITY);
	public static final BeamDesignatorItem HELIOS_LANCE = register(StrikeType.HELIOS);
	public static final BeamDesignatorItem CHRONO_SPIRE = register(StrikeType.CHRONO);
	public static final BeamDesignatorItem TEMPEST_RELAY = register(StrikeType.TEMPEST);
	public static final BeamDesignatorItem ADAPTATION_WHEEL = register(StrikeType.ADAPTATION);
	public static final BeamDesignatorItem TUNNEL_ARROW = register(StrikeType.TUNNEL);
	public static final BeamDesignatorItem CURSED_SHRINE = register(StrikeType.SHRINE);

	public static final ItemGroup GROUP = Registry.register(
		Registries.ITEM_GROUP,
		G1axbeams.id("weapons"),
		FabricItemGroup.builder()
			.displayName(Text.translatable("itemGroup.g1axbeams.weapons"))
			.icon(() -> new ItemStack(STARFALL_DESIGNATOR))
			.entries((context, entries) -> {
				for (StrikeType type : StrikeType.values()) {
					entries.add(BY_TYPE.get(type));
				}
			})
			.build()
	);

	private static BeamDesignatorItem register(StrikeType type) {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, G1axbeams.id(type.itemName));
		BeamDesignatorItem item = new BeamDesignatorItem(
			type,
			new Item.Settings().registryKey(key).rarity(Rarity.EPIC).maxCount(1)
		);
		Registry.register(Registries.ITEM, key, item);
		BY_TYPE.put(type, item);
		return item;
	}

	public static void initialize() {
	}

	private G1axItems() {
	}
}
