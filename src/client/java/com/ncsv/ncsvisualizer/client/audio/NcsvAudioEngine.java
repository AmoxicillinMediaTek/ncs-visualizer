package com.ncsv.ncsvisualizer.client.audio;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.ncsv.ncsvisualizer.NcsvMod;
import com.ncsv.ncsvisualizer.entity.NcsvRingEntity;
import com.ncsv.ncsvisualizer.util.NcsvAudioFiles;
import com.ncsv.ncsvisualizer.util.NcsvPaths;

import net.minecraft.client.MinecraftClient;
import net.minecraft.sound.SoundCategory;

/**
 * Keeps track of the audio that is played by the visualizer rings.
 *
 * <p>Files are decoded on a background thread, playback itself is handled by
 * OpenAL. The engine is a client side singleton because the audio is never
 * transferred over the network.
 */
public final class NcsvAudioEngine {
	private static final NcsvAudioEngine INSTANCE = new NcsvAudioEngine();

	/** Number of client ticks a playback may stay unseen before it is dropped. */
	private static final int UNSEEN_TICKS = 40;
	/** Time in milliseconds before a failed track is tried again. */
	private static final long RETRY_DELAY_MILLIS = 2000L;

	private final Map<Integer, NcsvPlayback> playbacks = new HashMap<>();
	private final Map<Integer, String> pendingFiles = new HashMap<>();
	private final Map<Integer, DecodedResult> decodedResults = new ConcurrentHashMap<>();
	private final Map<Integer, Integer> lastSeen = new HashMap<>();
	private final Map<Integer, Long> failedAt = new HashMap<>();

	private final ExecutorService decoder = Executors.newSingleThreadExecutor(runnable -> {
		Thread thread = new Thread(runnable, "NCS Visualizer Audio Decoder");
		thread.setDaemon(true);
		return thread;
	});

	private int tick;

	private NcsvAudioEngine() {
	}

	public static NcsvAudioEngine getInstance() {
		return INSTANCE;
	}

	/**
	 * Makes sure that the given ring plays the audio it is supposed to play and
	 * returns the current spectrum (or {@code null} when nothing is playing).
	 */
	public NcsvSpectrum sync(NcsvRingEntity ring, long worldTime, MinecraftClient client) {
		int id = ring.getId();
		String file = ring.getAudioFile();
		NcsvPlayback playback = this.playbacks.get(id);

		if (file.isEmpty()) {
			if (playback != null) {
				this.stop(id);
			}

			this.pendingFiles.remove(id);
			this.decodedResults.remove(id);
			this.failedAt.remove(id);
			return null;
		}

		if (playback == null) {
			String pending = this.pendingFiles.get(id);
			Long failure = this.failedAt.get(id);
			boolean retryAllowed = failure == null || System.currentTimeMillis() - failure > RETRY_DELAY_MILLIS;

			if ((pending == null || !pending.equals(file)) && retryAllowed) {
				this.pendingFiles.put(id, file);
				this.decodedResults.remove(id);
				this.failedAt.remove(id);
				this.beginDecode(id, file, ring.getAudioStartTime());
			}

			DecodedResult result = this.decodedResults.remove(id);

			if (result != null) {
				if (result.decoded() == null) {
					// The file could not be decoded.
					this.pendingFiles.remove(id);
					this.failedAt.put(id, System.currentTimeMillis());
					return null;
				}

				double offset = Math.max(0.0, (worldTime - result.startTime()) / 20.0);

				try {
					playback = new NcsvPlayback(file, result.decoded(), offset);
					this.playbacks.put(id, playback);
					this.pendingFiles.remove(id);
				} catch (RuntimeException e) {
					this.pendingFiles.remove(id);
					this.failedAt.put(id, System.currentTimeMillis());
					NcsvMod.LOGGER.error("Could not start audio {}", file, e);
				}
			}
		}

		if (playback == null) {
			return null;
		}

		this.lastSeen.put(id, this.tick);
		playback.setPosition(ring.getX(), ring.getY(), ring.getZ());
		playback.setVolume(this.volume(client));
		playback.setPaused(client.isPaused());
		playback.updateSpectrum();

		return playback.spectrum();
	}

	/** Called once per client tick. */
	public void tick(MinecraftClient client) {
		this.tick++;

		float volume = this.volume(client);
		boolean paused = client.isPaused();

		for (NcsvPlayback playback : this.playbacks.values()) {
			playback.setVolume(volume);
			playback.setPaused(paused);
		}

		Iterator<Map.Entry<Integer, NcsvPlayback>> iterator = this.playbacks.entrySet().iterator();

		while (iterator.hasNext()) {
			Map.Entry<Integer, NcsvPlayback> entry = iterator.next();
			Integer seen = this.lastSeen.get(entry.getKey());

			if (seen == null || this.tick - seen > UNSEEN_TICKS) {				entry.getValue().close();
				iterator.remove();
				this.lastSeen.remove(entry.getKey());
				this.pendingFiles.remove(entry.getKey());
				this.decodedResults.remove(entry.getKey());
			}
		}
	}

	/** Stops the audio of a single ring. */
	public void stop(int entityId) {
		NcsvPlayback playback = this.playbacks.remove(entityId);

		if (playback != null) {
			playback.close();
		}

		this.lastSeen.remove(entityId);
		this.pendingFiles.remove(entityId);
		this.decodedResults.remove(entityId);
		this.failedAt.remove(entityId);
	}

	/** Stops every running audio. */
	public void stopAll() {
		for (NcsvPlayback playback : this.playbacks.values()) {
			playback.close();
		}

		this.playbacks.clear();
		this.lastSeen.clear();
		this.pendingFiles.clear();
		this.decodedResults.clear();
		this.failedAt.clear();
	}

	/** Shuts the decoder thread down. */
	public void shutdown() {
		this.stopAll();
		this.decoder.shutdownNow();

		try {
			this.decoder.awaitTermination(2, TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private float volume(MinecraftClient client) {
		return client.options.getSoundVolume(SoundCategory.RECORDS);
	}

	private void beginDecode(int entityId, String fileName, long startTime) {
		Path path;

		try {
			path = NcsvAudioFiles.resolve(fileName);
		} catch (IOException e) {
			NcsvMod.LOGGER.warn("Audio file {} is not available locally", fileName);
			this.decodedResults.put(entityId, DecodedResult.FAILED);
			return;
		}

		this.decoder.execute(() -> {
			try {
				NcsvAudioDecoder.Decoded decoded = NcsvAudioDecoder.decode(path);
				this.decodedResults.put(entityId, new DecodedResult(decoded, startTime));
			} catch (Exception e) {
				NcsvMod.LOGGER.error("Could not decode audio file {}", path, e);
				this.decodedResults.put(entityId, DecodedResult.FAILED);
			}
		});
	}

	/** Result of a background decode. */
	private record DecodedResult(NcsvAudioDecoder.Decoded decoded, long startTime) {
		static final DecodedResult FAILED = new DecodedResult(null, 0L);
	}
}
