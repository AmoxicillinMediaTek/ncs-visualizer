package com.ncsv.ncsvisualizer.entity;

import com.ncsv.ncsvisualizer.util.NcsvColors;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * A single audio visualizer ring.
 *
 * <p>The entity is completely inert: it has no gravity, no collision, cannot be
 * pushed, cannot be hit, cannot be interacted with and is invulnerable. It only
 * carries a name, a colour and the audio state that is synchronised to every
 * client through the data tracker.
 */
public class NcsvRingEntity extends Entity {
	private static final String NBT_NAME = "RingName";
	private static final String NBT_COLOR = "RingColor";
	private static final String NBT_AUDIO = "AudioFile";
	private static final String NBT_AUDIO_START = "AudioStartTime";

	/** Display name of the ring. Unique across all rings of a server. */
	public static final EntityDataAccessor<String> RING_NAME = SynchedEntityData.defineId(NcsvRingEntity.class, EntityDataSerializers.STRING);
	/** Packed RGB colour of the ring. */
	public static final EntityDataAccessor<Integer> RING_COLOR = SynchedEntityData.defineId(NcsvRingEntity.class, EntityDataSerializers.INT);
	/** Name of the audio file that should be played, empty when nothing is playing. */
	public static final EntityDataAccessor<String> AUDIO_FILE = SynchedEntityData.defineId(NcsvRingEntity.class, EntityDataSerializers.STRING);
	/** World time (in ticks) at which the current audio file was started. */
	public static final EntityDataAccessor<Long> AUDIO_START_TIME = SynchedEntityData.defineId(NcsvRingEntity.class, EntityDataSerializers.LONG);

	public NcsvRingEntity(EntityType<? extends NcsvRingEntity> type, Level level) {
		super(type, level);

		this.setNoGravity(true);
		this.setInvulnerable(true);
		this.noPhysics = true;
		this.setCustomNameVisible(true);
	}

	/** Registers the tracked data of this entity. Called once per entity instance. */
	public static void bootstrap() {
		// The tracked data is registered in the static initialisers above, this
		// method only exists so the registration happens at a well defined point.
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(RING_NAME, "");
		builder.define(RING_COLOR, NcsvColors.DEFAULT);
		builder.define(AUDIO_FILE, "");
		builder.define(AUDIO_START_TIME, 0L);
	}

	// ------------------------------------------------------------------
	// Inert behaviour
	// ------------------------------------------------------------------

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean isAttackable() {
		return false;
	}

	@Override
	public boolean canBeHitByProjectile() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean canCollideWith(Entity other) {
		return false;
	}

	@Override
	public boolean canBeCollidedWith(Entity other) {
		return false;
	}

	@Override
	public boolean isInvulnerable() {
		return true;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		// Rings can never be damaged.
		return false;
	}

	@Override
	protected boolean isAffectedByBlocks() {
		return false;
	}

	@Override
	public void tick() {
		super.tick();

		if (this.level() instanceof ServerLevel serverLevel) {
			NcsvRingIndex.register(serverLevel, this);
		}
	}

	@Override
	public void onRemoval(Entity.RemovalReason reason) {
		super.onRemoval(reason);

		if (this.level() instanceof ServerLevel) {
			NcsvRingIndex.unregister(this);
		}
	}

	// ------------------------------------------------------------------
	// State
	// ------------------------------------------------------------------

	public String getRingName() {
		return this.getEntityData().get(RING_NAME);
	}

	public void setRingName(String name) {
		this.getEntityData().set(RING_NAME, name == null ? "" : name);
	}

	public int getRingColor() {
		return this.getEntityData().get(RING_COLOR);
	}

	public void setRingColor(int color) {
		this.getEntityData().set(RING_COLOR, color);
	}

	public String getAudioFile() {
		return this.getEntityData().get(AUDIO_FILE);
	}

	public long getAudioStartTime() {
		return this.getEntityData().get(AUDIO_START_TIME);
	}

	/** Starts (or stops, when the file name is empty) audio playback on every client. */
	public void setAudioFile(String fileName, long startTime) {
		this.getEntityData().set(AUDIO_FILE, fileName == null ? "" : fileName);
		this.getEntityData().set(AUDIO_START_TIME, startTime);
	}

	// ------------------------------------------------------------------
	// Persistence
	// ------------------------------------------------------------------

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		output.putString(NBT_NAME, this.getRingName());
		output.putInt(NBT_COLOR, this.getRingColor());
		output.putString(NBT_AUDIO, this.getAudioFile());
		output.putLong(NBT_AUDIO_START, this.getAudioStartTime());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		this.setRingName(input.getStringOr(NBT_NAME, ""));
		this.setRingColor(input.getIntOr(NBT_COLOR, NcsvColors.DEFAULT));
		this.setAudioFile(input.getStringOr(NBT_AUDIO, ""), input.getLongOr(NBT_AUDIO_START, 0L));
	}
}
