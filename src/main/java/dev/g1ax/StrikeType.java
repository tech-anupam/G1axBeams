package dev.g1ax;

import net.minecraft.entity.damage.DamageType;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

public enum StrikeType {
	STARFALL(0, "starfall_designator", "starfall", 190, 68, 46, 220, 2, 0xF97316, "ASTEROID"),
	SINGULARITY(1, "event_horizon_lens", "singularity", 230, 140, 46, 260, 1, 0xA855F7, "BLACK HOLE"),
	HELIOS(2, "helios_lance", "helios", 200, 98, 42, 240, 2, 0xFDE047, "SOLAR BEAM"),
	CHRONO(3, "chrono_spire", "chrono", 190, 112, 40, 220, 3, 0x2DD4BF, "TIME STOP"),
	TEMPEST(4, "tempest_relay", "tempest", 205, 148, 44, 230, 3, 0x38BDF8, "STORM CALL"),
	TUNNEL(5, "tunnel_arrow", "tunnel", 210, 54, 34, 200, 4, 0xFB7185, "TUNNEL ARROW"),
	SHRINE(6, "cursed_shrine", "shrine", 240, 108, 52, 280, 1, 0xDC2626, "SHRINE");

	public final int id;
	public final String itemName;
	public final String damageName;
	public final int durationTicks;
	public final int impactTick;
	public final int radius;
	public final int cooldownTicks;
	public final int maxUses;
	public final int accentRgb;
	public final String badge;
	public final RegistryKey<DamageType> damageKey;

	StrikeType(int id, String itemName, String damageName, int durationTicks, int impactTick, int radius, int cooldownTicks, int maxUses, int accentRgb, String badge) {
		this.id = id;
		this.itemName = itemName;
		this.damageName = damageName;
		this.durationTicks = durationTicks;
		this.impactTick = impactTick;
		this.radius = radius;
		this.cooldownTicks = cooldownTicks;
		this.maxUses = maxUses;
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
