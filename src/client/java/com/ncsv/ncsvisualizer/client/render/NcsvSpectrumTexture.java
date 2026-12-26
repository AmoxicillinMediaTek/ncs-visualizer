package com.ncsv.ncsvisualizer.client.render;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import com.ncsv.ncsvisualizer.NcsvMod;
import com.ncsv.ncsvisualizer.client.audio.NcsvSpectrum;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/**
 * A tiny data texture that carries the spectrum of every visible ring to the
 * shader.
 *
 * <p>One row of the texture belongs to one ring:
 * <ul>
 *   <li>columns 0 - 63 hold the band levels, peaks and high band energies,</li>
 *   <li>column 64 holds the colour of the ring,</li>
 *   <li>column 65 holds the global bass / mid / high values and the idle flag.</li>
 * </ul>
 */
public final class NcsvSpectrumTexture {
	/** Number of band columns. */
	public static final int BANDS = NcsvSpectrum.BANDS;
	/** Column that holds the ring colour. */
	public static final int COLOR_COLUMN = BANDS;
	/** Column that holds the global audio values. */
	public static final int GLOBAL_COLUMN = BANDS + 1;
	/** Total width of the texture. */
	public static final int WIDTH = BANDS + 2;
	/** Number of rings that can be displayed at the same time. */
	public static final int HEIGHT = 16;

	/** Identifier the texture is registered under. */
	public static final Identifier IDENTIFIER = Identifier.of(NcsvMod.MOD_ID, "textures/spectrum");

	private static NcsvSpectrumTexture instance;

	private final NativeImageBackedTexture texture;
	private final Map<Integer, Integer> slots = new HashMap<>();
	private final Map<Integer, Long> lastSeen = new HashMap<>();

	private long frame;
	private boolean dirty;

	private NcsvSpectrumTexture() {
		this.texture = new NativeImageBackedTexture(() -> "NCS Visualizer Spectrum", WIDTH, HEIGHT, false);
		MinecraftClient.getInstance().getTextureManager().registerTexture(IDENTIFIER, this.texture);
	}

	public static synchronized NcsvSpectrumTexture getInstance() {
		if (instance == null) {
			instance = new NcsvSpectrumTexture();
		}

		return instance;
	}

	/**
	 * Writes the state of one ring into the texture and returns the row it uses.
	 *
	 * @param entityId id of the ring entity
	 * @param color    packed RGB colour of the ring
	 * @param spectrum current spectrum or {@code null} when nothing is playing
	 * @return the row of the texture that belongs to this ring
	 */
	public int update(int entityId, int color, NcsvSpectrum spectrum) {
		this.frame++;
		int row = this.slotFor(entityId);
		this.lastSeen.put(entityId, this.frame);

		int red = (color >> 16) & 0xFF;
		int green = (color >> 8) & 0xFF;
		int blue = color & 0xFF;

		if (spectrum == null) {
			for (int band = 0; band < BANDS; band++) {
				this.set(row, band, 0, 0, 0, 255);
			}

			this.set(row, COLOR_COLUMN, red, green, blue, 255);
			this.set(row, GLOBAL_COLUMN, 0, 0, 0, 255);
		} else {
			float[] values = spectrum.getValues();

			for (int band = 0; band < BANDS; band++) {
				int level = clamp(values[band]);
				int peak = clamp(spectrum.getPeak(band));
				int high = clamp(spectrum.getHigh() * values[band]);
				this.set(row, band, level, peak, high, 255);
			}

			this.set(row, COLOR_COLUMN, red, green, blue, 255);
			this.set(row, GLOBAL_COLUMN,
					clamp(spectrum.getBass()),
					clamp(spectrum.getMid()),
					clamp(spectrum.getHigh()),
					0);
		}

		this.dirty = true;
		this.releaseUnusedSlots();

		return row;
	}

	/** Uploads the texture when something changed since the last frame. */
	public void flush() {
		if (!this.dirty) {
			return;
		}

		this.dirty = false;
		this.texture.upload();
	}

	private void set(int row, int column, int red, int green, int blue, int alpha) {
		int argb = (alpha << 24) | (red << 16) | (green << 8) | blue;
		this.texture.getImage().setColorArgb(column, row, argb);
	}

	private static int clamp(float value) {
		int scaled = (int) (value * 255.0f);
		return scaled < 0 ? 0 : Math.min(255, scaled);
	}

	private int slotFor(int entityId) {
		Integer slot = this.slots.get(entityId);

		if (slot != null) {
			return slot;
		}

		boolean[] used = new boolean[HEIGHT];

		for (int value : this.slots.values()) {
			if (value >= 0 && value < HEIGHT) {
				used[value] = true;
			}
		}

		for (int i = 0; i < HEIGHT; i++) {
			if (!used[i]) {
				this.slots.put(entityId, i);
				return i;
			}
		}

		// All rows are taken, reuse the row of the oldest ring.
		int oldest = -1;
		long oldestFrame = Long.MAX_VALUE;

		for (Map.Entry<Integer, Long> entry : this.lastSeen.entrySet()) {
			if (entry.getValue() < oldestFrame) {
				oldestFrame = entry.getValue();
				oldest = entry.getKey();
			}
		}

		if (oldest >= 0) {
			int reused = this.slots.get(oldest);
			this.slots.remove(oldest);
			this.lastSeen.remove(oldest);
			this.slots.put(entityId, reused);
			return reused;
		}

		this.slots.put(entityId, 0);
		return 0;
	}

	private void releaseUnusedSlots() {
		Iterator<Map.Entry<Integer, Long>> iterator = this.lastSeen.entrySet().iterator();

		while (iterator.hasNext()) {
			Map.Entry<Integer, Long> entry = iterator.next();

			if (this.frame - entry.getValue() > 600L) {
				this.slots.remove(entry.getKey());
				iterator.remove();
			}
		}
	}
}
