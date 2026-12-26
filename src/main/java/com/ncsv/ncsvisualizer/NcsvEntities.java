package com.ncsv.ncsvisualizer;

import com.ncsv.ncsvisualizer.entity.NcsvRingEntity;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/**
 * Registration of the visualizer ring entity type.
 */
public final class NcsvEntities {
	public static final ResourceKey<EntityType<?>> RING_KEY = ResourceKey.create(
			Registries.ENTITY_TYPE,
			Identifier.fromNamespaceAndPath(NcsvMod.MOD_ID, "ring"));

	public static final EntityType<NcsvRingEntity> RING = Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			RING_KEY,
			EntityType.Builder.<NcsvRingEntity>of(NcsvRingEntity::new, MobCategory.MISC)
					.sized(0.4F, 0.4F)
					.eyeHeight(0.0F)
					.clientTrackingRange(32)
					.updateInterval(1)
					.noLootTable()
					.build(RING_KEY));

	static {
		// Touching the tracked data forces the class initialisation of the entity
		// before the first instance is created.
		NcsvRingEntity.RING_NAME.id();
	}

	private NcsvEntities() {
	}
}
