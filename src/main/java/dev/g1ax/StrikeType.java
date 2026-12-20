package dev.g1ax;

import net.minecraft.entity.damage.DamageType;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

public enum StrikeType {
	STARFALL(0, "starfall_designator", "starfall", 180, 68, 38, 220, 0xF97316, "ASTEROID"),
	SINGULARITY(1, "event_horizon_lens", "singularity", 210, 128, 38, 260, 0xA855F7, "BLACK HOLE"),
	HELIOS(2, "helios_lance", "helios", 190, 98, 34, 240, 0xFDE047, "SOLAR BEAM"),
	CHRONO(3, "chrono_spire", "chrono", 180, 110, 32, 220, 0x2DD4BF, "TIME STOP"),
	TEMPEST(4, "tempest_relay", "tempest", 195, 148, 36, 230, 0x38BDF8, "STORM CALL"),
	ADAPTATION(5, "adaptation_wheel", "adaptation", 210, 108, 40, 260, 0xFACC15, "WHEEL"),
	TUNNEL(6, "tunnel_arrow", "tunnel", 200, 56, 30, 200, 0xFB7185, "TUNNEL ARROW"),
	SHRINE(7, "cursed_shrine", "shrine", 230, 96, 44, 280, 0xDC2626, "SHRINE");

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
