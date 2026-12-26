package com.ncsv.ncsvisualizer;

import com.ncsv.ncsvisualizer.entity.NcsvRingEntity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

/**
 * Registration of the visualizer ring entity type.
 */
public final class NcsvEntities {
	public static final RegistryKey<EntityType<?>> RING_KEY = RegistryKey.of(
			RegistryKeys.ENTITY_TYPE,
			Identifier.of(NcsvMod.MOD_ID, "ring"));

	public static final EntityType<NcsvRingEntity> RING = Registry.register(
			Registries.ENTITY_TYPE,
			RING_KEY,
			EntityType.Builder.<NcsvRingEntity>create(NcsvRingEntity::new, SpawnGroup.MISC)
					.dimensions(0.4F, 0.4F)
					.eyeHeight(0.0F)
					.nameTagAttachment(1.4F)
					.maxTrackingRange(32)
					.trackingTickInterval(1)
					.dropsNothing()
					.build(RING_KEY));

	static {
		// Touching the tracked data forces the class initialisation of the entity
		// before the first instance is created.
		NcsvRingEntity.RING_NAME.id();
	}

	private NcsvEntities() {
	}
}
