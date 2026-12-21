package dev.g1ax.entity;

import dev.g1ax.G1axbeams;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;

public final class G1axEntities {
	public static final RegistryKey<EntityType<?>> SUKUNA_KEY = RegistryKey.of(RegistryKeys.ENTITY_TYPE, G1axbeams.id("sukuna_boss"));
	public static final EntityType<SukunaBossEntity> SUKUNA_BOSS = Registry.register(
		Registries.ENTITY_TYPE,
		SUKUNA_KEY,
		EntityType.Builder.create(SukunaBossEntity::new, SpawnGroup.MONSTER)
			.dimensions(1.25f, 3.85f)
			.maxTrackingRange(128)
			.makeFireImmune()
			.build(SUKUNA_KEY)
	);

	public static void initialize() {
		FabricDefaultAttributeRegistry.register(SUKUNA_BOSS, SukunaBossEntity.createBossAttributes());
	}

	private G1axEntities() {
	}
}
