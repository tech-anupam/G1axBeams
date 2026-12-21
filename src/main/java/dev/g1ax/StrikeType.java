package dev.g1ax;

import net.minecraft.entity.damage.DamageType;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

import java.util.Locale;

public enum StrikeType {
	STARFALL(0, "starfall_designator", "starfall", "asteroid_crash", "Asteroid Crash", 440, 280, 48, 220, 2, 0xF97316, "ASTEROID"),
	SINGULARITY(1, "event_horizon_lens", "singularity", "black_hole", "Black Hole", 260, 160, 64, 260, 1, 0xA855F7, "BLACK HOLE"),
	HELIOS(2, "helios_lance", "helios", "solar_beam", "Solar Beam", 200, 98, 42, 240, 2, 0xFDE047, "SOLAR BEAM"),
	CHRONO(3, "chrono_spire", "chrono", "time_stop", "Time Stop", 290, 200, 42, 220, 3, 0x2DD4BF, "TIME STOP"),
	TEMPEST(4, "tempest_relay", "tempest", "storm_call", "Storm Call", 205, 148, 44, 230, 3, 0x38BDF8, "STORM CALL"),
	TUNNEL(5, "tunnel_arrow", "tunnel", "tunnel_arrow", "Tunnel Arrow", 210, 54, 34, 200, 4, 0xFB7185, "TUNNEL ARROW"),
	SHRINE(6, "cursed_shrine", "shrine", "cursed_shrine", "Cursed Shrine", 260, 140, 56, 280, 1, 0xDC2626, "SHRINE");

	public final int id;
	public final String itemName;
	public final String damageName;
	public final String commandName;
	public final String displayName;
	public final int durationTicks;
	public final int impactTick;
	public final int radius;
	public final int cooldownTicks;
	public final int maxUses;
	public final int accentRgb;
	public final String badge;
	public final RegistryKey<DamageType> damageKey;

	StrikeType(int id, String itemName, String damageName, String commandName, String displayName, int durationTicks, int impactTick, int radius, int cooldownTicks, int maxUses, int accentRgb, String badge) {
		this.id = id;
		this.itemName = itemName;
		this.damageName = damageName;
		this.commandName = commandName;
		this.displayName = displayName;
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
		if (name == null || name.isBlank()) {
			return null;
		}
		String key = normalize(name);
		for (StrikeType type : values()) {
			if (key.equals(normalize(type.commandName))
				|| key.equals(normalize(type.displayName))
				|| key.equals(normalize(type.damageName))
				|| key.equals(normalize(type.itemName))
				|| key.equals(normalize(type.badge))) {
				return type;
			}
		}
		return switch (key) {
			case "meteor", "meteorite" -> STARFALL;
			case "hole" -> SINGULARITY;
			case "solar", "beam", "sun" -> HELIOS;
			case "time", "timelock", "freeze" -> CHRONO;
			case "storm", "lightning" -> TEMPEST;
			case "arrow", "drill" -> TUNNEL;
			case "domain", "temple" -> SHRINE;
			default -> null;
		};
	}

	private static String normalize(String s) {
		return s.toLowerCase(Locale.ROOT).replace("_", "").replace("-", "").replace(" ", "");
	}
}
