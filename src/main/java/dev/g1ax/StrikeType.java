package dev.g1ax;

import net.minecraft.entity.damage.DamageType;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

public enum StrikeType {
	STARFALL(0, "starfall_designator", "starfall", 170, 62, 26, 220, 0xF97316, "STARFALL"),
	SINGULARITY(1, "event_horizon_lens", "singularity", 200, 125, 28, 260, 0xA855F7, "SINGULARITY"),
	HELIOS(2, "helios_lance", "helios", 180, 96, 24, 240, 0xFDE047, "HELIOS"),
	CHRONO(3, "chrono_spire", "chrono", 170, 108, 22, 220, 0x2DD4BF, "CHRONO"),
	TEMPEST(4, "tempest_relay", "tempest", 190, 145, 26, 230, 0x38BDF8, "TEMPEST");

	public final int id;
	public final String itemName;
	public final String damageName;
	public final int durationTicks;
	public final int impactTick;
	public final int radius;
	public final int cooldownTicks;
	public final int accentRgb;
	public final String badge;
	public final RegistryKey<DamageType> damageKey;

	StrikeType(int id, String itemName, String damageName, int durationTicks, int impactTick, int radius, int cooldownTicks, int accentRgb, String badge) {
		this.id = id;
		this.itemName = itemName;
		this.damageName = damageName;
		this.durationTicks = durationTicks;
		this.impactTick = impactTick;
		this.radius = radius;
		this.cooldownTicks = cooldownTicks;
		this.accentRgb = accentRgb;
		this.badge = badge;
		this.damageKey = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Identifier.of(G1axbeams.MOD_ID, damageName));
	}

	public static StrikeType byId(int id) {
		StrikeType[] values = values();
		if (id < 0 || id >= values.length) {
			return STARFALL;
		}
		return values[id];
	}

	public static StrikeType byName(String name) {
		for (StrikeType type : values()) {
			if (type.damageName.equalsIgnoreCase(name) || type.itemName.equalsIgnoreCase(name)) {
				return type;
			}
		}
		return null;
	}
}
