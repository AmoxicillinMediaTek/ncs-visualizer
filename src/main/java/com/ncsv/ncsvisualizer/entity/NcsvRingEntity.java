package com.ncsv.ncsvisualizer.entity;

import com.ncsv.ncsvisualizer.util.NcsvColors;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandler;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.world.World;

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
	public static final TrackedData<String> RING_NAME = DataTracker.registerData(NcsvRingEntity.class, TrackedDataHandler.create(PacketCodecs.STRING));
	/** Packed RGB colour of the ring. */
	public static final TrackedData<Integer> RING_COLOR = DataTracker.registerData(NcsvRingEntity.class, TrackedDataHandler.create(PacketCodecs.VAR_INT));
	/** Name of the audio file that should be played, empty when nothing is playing. */
	public static final TrackedData<String> AUDIO_FILE = DataTracker.registerData(NcsvRingEntity.class, TrackedDataHandler.create(PacketCodecs.STRING));
	/** World time (in ticks) at which the current audio file was started. */
	public static final TrackedData<Long> AUDIO_START_TIME = DataTracker.registerData(NcsvRingEntity.class, TrackedDataHandler.create(PacketCodecs.VAR_LONG));

	public NcsvRingEntity(EntityType<? extends NcsvRingEntity> type, World world) {
		super(type, world);

		this.setNoGravity(true);
		this.setInvulnerable(true);
		this.noClip = true;
		this.setCustomNameVisible(false);
	}

	/** Registers the tracked data of this entity. Called once per entity instance. */
	public static void bootstrap() {
		// The tracked data is registered in the static initialisers above, this
		// method only exists so the registration happens at a well defined point.
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		builder.add(RING_NAME, "");
		builder.add(RING_COLOR, NcsvColors.DEFAULT);
		builder.add(AUDIO_FILE, "");
		builder.add(AUDIO_START_TIME, 0L);
	}

	// ------------------------------------------------------------------
	// Inert behaviour
	// ------------------------------------------------------------------

	@Override
	public boolean isInteractable() {
		return false;
	}

	@Override
	public boolean canHit() {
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
	public boolean isCollidable(Entity other) {
		return false;
	}

	@Override
	public boolean isInvulnerable() {
		return true;
	}

	@Override
	public boolean damage(ServerWorld world, DamageSource source, float amount) {
		// Rings can never be damaged.
		return false;
	}

	@Override
	protected boolean shouldTickBlockCollision() {
		return false;
	}

	@Override
	public void tick() {
		super.tick();

		if (this.getEntityWorld() instanceof ServerWorld serverWorld) {
			NcsvRingIndex.register(serverWorld, this);
		}
	}

	@Override
	public void onRemove(Entity.RemovalReason reason) {
		super.onRemove(reason);

		if (this.getEntityWorld() instanceof ServerWorld serverWorld) {
			NcsvRingIndex.unregister(this);
		}
	}

	// ------------------------------------------------------------------
	// State
	// ------------------------------------------------------------------

	public String getRingName() {
		return this.getDataTracker().get(RING_NAME);
	}

	public void setRingName(String name) {
		this.getDataTracker().set(RING_NAME, name == null ? "" : name);
	}

	public int getRingColor() {
		return this.getDataTracker().get(RING_COLOR);
	}

	public void setRingColor(int color) {
		this.getDataTracker().set(RING_COLOR, color);
	}

	public String getAudioFile() {
		return this.getDataTracker().get(AUDIO_FILE);
	}

	public long getAudioStartTime() {
		return this.getDataTracker().get(AUDIO_START_TIME);
	}

	/** Starts (or stops, when the file name is empty) audio playback on every client. */
	public void setAudioFile(String fileName, long startTime) {
		this.getDataTracker().set(AUDIO_FILE, fileName == null ? "" : fileName);
		this.getDataTracker().set(AUDIO_START_TIME, startTime);
	}

	// ------------------------------------------------------------------
	// Persistence
	// ------------------------------------------------------------------

	@Override
	protected void writeCustomData(WriteView view) {
		view.putString(NBT_NAME, this.getRingName());
		view.putInt(NBT_COLOR, this.getRingColor());
		view.putString(NBT_AUDIO, this.getAudioFile());
		view.putLong(NBT_AUDIO_START, this.getAudioStartTime());
	}

	@Override
	protected void readCustomData(ReadView view) {
		this.setRingName(view.getString(NBT_NAME, ""));
		this.setRingColor(view.getInt(NBT_COLOR, NcsvColors.DEFAULT));
		this.setAudioFile(view.getString(NBT_AUDIO, ""), view.getLong(NBT_AUDIO_START, 0L));
	}
}
