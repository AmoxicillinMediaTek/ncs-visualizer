package com.ncsv.ncsvisualizer.client.audio;

/**
 * Small radix-2 FFT used to turn a block of audio samples into a magnitude
 * spectrum.
 *
 * <p>The implementation is allocation free: all working buffers are created
 * once in the constructor and reused for every analysis.
 */
public final class NcsvFft {
	/** Number of samples that are analysed at once. */
	public static final int SIZE = 2048;

	private static final int BITS = Integer.numberOfTrailingZeros(SIZE);

	private final float[] real = new float[SIZE];
	private final float[] imag = new float[SIZE];
	private final float[] cosTable = new float[SIZE / 2];
	private final float[] sinTable = new float[SIZE / 2];
	private final int[] reversed = new int[SIZE];
	private final float[] window = new float[SIZE];

	public NcsvFft() {
		for (int i = 0; i < SIZE / 2; i++) {
			double angle = -2.0 * Math.PI * i / SIZE;
			cosTable[i] = (float) Math.cos(angle);
			sinTable[i] = (float) Math.sin(angle);
		}

		for (int i = 0; i < SIZE; i++) {
			// Hann window.
			window[i] = 0.5f * (1.0f - (float) Math.cos(2.0 * Math.PI * i / (SIZE - 1)));

			int reversedBits = 0;

			for (int bit = 0; bit < BITS; bit++) {
				reversedBits = (reversedBits << 1) | ((i >> bit) & 1);
			}

			reversed[i] = reversedBits;
		}
	}

	/**
	 * Analyses the {@link #SIZE} samples starting at {@code offset}.
	 *
	 * @param samples  mono samples in the range [-1, 1]
	 * @param offset   index of the first sample
	 * @param magnitudes output array, the first {@link #SIZE} / 2 entries are written
	 */
	public void analyze(float[] samples, int offset, float[] magnitudes) {
		for (int i = 0; i < SIZE; i++) {
			int index = offset + i;
			float sample = index >= 0 && index < samples.length ? samples[index] : 0.0f;
			real[reversed[i]] = sample * window[i];
			imag[reversed[i]] = 0.0f;
		}

		for (int size = 2; size <= SIZE; size <<= 1) {
			int half = size >> 1;
			int tableStep = SIZE / size;

			for (int start = 0; start < SIZE; start += size) {
				for (int i = start, k = 0; i < start + half; i++, k += tableStep) {
					int partner = i + half;
					float cos = cosTable[k];
					float sin = sinTable[k];
					float realPart = real[partner] * cos - imag[partner] * sin;
					float imagPart = real[partner] * sin + imag[partner] * cos;

					real[partner] = real[i] - realPart;
					imag[partner] = imag[i] - imagPart;
					real[i] += realPart;
					imag[i] += imagPart;
				}
			}
		}

		float scale = 2.0f / SIZE;

		for (int i = 0; i < SIZE / 2; i++) {
			magnitudes[i] = (float) Math.sqrt(real[i] * real[i] + imag[i] * imag[i]) * scale;
		}
	}
}
