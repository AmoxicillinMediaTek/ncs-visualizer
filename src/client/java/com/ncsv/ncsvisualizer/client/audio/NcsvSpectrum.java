package com.ncsv.ncsvisualizer.client.audio;

/**
 * Groups the raw FFT bins into logarithmically spaced bands and smooths them
 * with a fast attack and a slow decay so that the ring reacts instantly to
 * transients but fades out gently.
 */
public final class NcsvSpectrum {
	/** Number of bands that are exposed to the renderer. */
	public static final int BANDS = 64;

	/** Lowest frequency that is taken into account. */
	public static final float MIN_FREQUENCY = 32.0f;
	/** Highest frequency that is taken into account. */
	public static final float MAX_FREQUENCY = 16000.0f;

	private static final float ATTACK = 0.65f;
	private static final float DECAY = 0.09f;

	private final int[] bandStart = new int[BANDS];
	private final int[] bandEnd = new int[BANDS];

	/** Smoothed band values in the range [0, 1]. */
	private final float[] values = new float[BANDS];
	/** Smoothed peak values in the range [0, 1]. */
	private final float[] peaks = new float[BANDS];

	private float bass;
	private float mid;
	private float high;
	private float level;

	public NcsvSpectrum() {
		this(44100);
	}

	public NcsvSpectrum(int sampleRate) {
		recalculateBands(sampleRate);
	}

	/** Recomputes the bin ranges, for example after the sample rate changed. */
	public void recalculateBands(int sampleRate) {
		int bins = NcsvFft.SIZE / 2;
		double nyquist = sampleRate / 2.0;
		double maxFrequency = Math.min(MAX_FREQUENCY, nyquist);
		double ratio = maxFrequency / MIN_FREQUENCY;

		for (int band = 0; band < BANDS; band++) {
			double low = MIN_FREQUENCY * Math.pow(ratio, band / (double) BANDS);
			double high = MIN_FREQUENCY * Math.pow(ratio, (band + 1) / (double) BANDS);

			int start = (int) Math.round(low / nyquist * bins);
			int end = (int) Math.round(high / nyquist * bins);

			start = Math.max(1, Math.min(bins - 1, start));
			end = Math.max(start + 1, Math.min(bins, end));

			this.bandStart[band] = start;
			this.bandEnd[band] = end;
		}
	}

	/**
	 * Updates the bands from a raw magnitude spectrum.
	 */
	public void update(float[] magnitudes) {
		float bassSum = 0.0f;
		float midSum = 0.0f;
		float highSum = 0.0f;
		float levelSum = 0.0f;

		for (int band = 0; band < BANDS; band++) {
			float sum = 0.0f;
			int start = this.bandStart[band];
			int end = this.bandEnd[band];

			for (int bin = start; bin < end; bin++) {
				sum += magnitudes[bin];
			}

			float raw = sum / (end - start);
			// A gentle compression keeps loud passages from saturating the display.
			float normalized = (float) (1.0 - Math.exp(-raw * 7.0));
			float previous = this.values[band];

			if (normalized > previous) {
				previous += (normalized - previous) * ATTACK;
			} else {
				previous += (normalized - previous) * DECAY;
			}

			this.values[band] = previous;

			float peak = this.peaks[band] * 0.94f;

			this.peaks[band] = Math.max(previous, peak);

			if (band < 8) {
				bassSum += previous;
			} else if (band < 30) {
				midSum += previous;
			} else {
				highSum += previous;
			}

			levelSum += previous;
		}

		this.bass = bassSum / 8.0f;
		this.mid = midSum / 22.0f;
		this.high = highSum / (BANDS - 30);
		this.level = levelSum / BANDS;
	}

	/** Smoothed band value in the range [0, 1]. */
	public float getBand(int band) {
		return this.values[band];
	}

	/** All smoothed band values. */
	public float[] getValues() {
		return this.values;
	}

	/** Smoothed peak of a band in the range [0, 1]. */
	public float getPeak(int band) {
		return this.peaks[band];
	}

	/** Energy of the lowest bands, drives the pulse of the ring. */
	public float getBass() {
		return this.bass;
	}

	/** Energy of the middle bands, drives the ripples. */
	public float getMid() {
		return this.mid;
	}

	/** Energy of the highest bands, drives the sparkles. */
	public float getHigh() {
		return this.high;
	}

	/** Overall energy. */
	public float getLevel() {
		return this.level;
	}
}
