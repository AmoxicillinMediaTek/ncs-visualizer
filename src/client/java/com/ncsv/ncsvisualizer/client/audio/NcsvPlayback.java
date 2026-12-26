package com.ncsv.ncsvisualizer.client.audio;

import java.nio.ShortBuffer;

import org.lwjgl.BufferUtils;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;

/**
 * A single ring that is currently playing a decoded audio file through OpenAL.
 *
 * <p>The decoded PCM is kept in memory so that the FFT can be run on the
 * samples that are audible at the current playback position.
 */
public final class NcsvPlayback {
	private final String fileName;
	private final float[] samples;
	private final int sampleRate;
	private final int bufferId;
	private final int sourceId;

	private final NcsvFft fft = new NcsvFft();
	private final NcsvSpectrum spectrum;
	private final float[] magnitudes = new float[NcsvFft.SIZE / 2];

	private boolean paused;
	private boolean stopped;

	NcsvPlayback(String fileName, NcsvAudioDecoder.Decoded decoded, double offsetSeconds) {
		this.fileName = fileName;
		this.samples = decoded.samples();
		this.sampleRate = decoded.sampleRate();
		this.spectrum = new NcsvSpectrum(this.sampleRate);

		ShortBuffer pcm = BufferUtils.createShortBuffer(this.samples.length);

		for (int i = 0; i < this.samples.length; i++) {
			float value = Math.max(-1.0f, Math.min(1.0f, this.samples[i]));
			pcm.put(i, (short) (value * 32767.0f));
		}

		this.bufferId = AL10.alGenBuffers();
		AL10.alBufferData(this.bufferId, AL10.AL_FORMAT_MONO16, pcm, this.sampleRate);

		this.sourceId = AL10.alGenSources();

		if (this.bufferId == 0 || this.sourceId == 0) {
			// There is no usable OpenAL device (for example when the sound system is
			// disabled or the device was lost).
			throw new IllegalStateException("Could not create OpenAL objects");
		}

		AL10.alSourcei(this.sourceId, AL10.AL_SOURCE_RELATIVE, 0);
		AL10.alSourcef(this.sourceId, AL10.AL_GAIN, 1.0f);
		AL10.alSourcei(this.sourceId, AL10.AL_LOOPING, 1);

		int byteOffset = (int) (Math.max(0.0, offsetSeconds) * this.sampleRate * 2);
		byteOffset = Math.min(byteOffset, Math.max(0, this.samples.length * 2 - 2));

		if (byteOffset > 0) {
			AL10.alSourcei(this.sourceId, AL11.AL_BYTE_OFFSET, byteOffset);
		}

		AL10.alSourcePlay(this.sourceId);
	}

	public String fileName() {
		return this.fileName;
	}

	/** Duration of the decoded audio in seconds. */
	public double durationSeconds() {
		return this.samples.length / (double) this.sampleRate;
	}

	/** Moves the sound source to the given world position. */
	public void setPosition(double x, double y, double z) {
		if (!this.stopped) {
			AL10.alSource3f(this.sourceId, AL10.AL_POSITION, (float) x, (float) y, (float) z);
		}
	}

	/** Sets the gain of the sound source. */
	public void setVolume(float volume) {
		if (!this.stopped) {
			AL10.alSourcef(this.sourceId, AL10.AL_GAIN, Math.max(0.0f, volume));
		}
	}

	/** Pauses or resumes the sound source. */
	public void setPaused(boolean paused) {
		if (this.stopped || this.paused == paused) {
			return;
		}

		this.paused = paused;

		if (paused) {
			AL10.alSourcePause(this.sourceId);
		} else {
			AL10.alSourcePlay(this.sourceId);
		}
	}

	/** Whether the source is currently paused. */
	public boolean isPaused() {
		return this.paused;
	}

	/** Runs the FFT on the samples that are audible right now and updates the bands. */
	public void updateSpectrum() {
		if (this.stopped || this.samples.length < NcsvFft.SIZE) {
			return;
		}

		int byteOffset;

		try {
			byteOffset = AL10.alGetSourcei(this.sourceId, AL11.AL_BYTE_OFFSET);
		} catch (RuntimeException e) {
			return;
		}

		int sampleIndex = byteOffset / 2;

		if (sampleIndex < 0 || sampleIndex >= this.samples.length) {
			sampleIndex = 0;
		}

		this.fft.analyze(this.samples, sampleIndex, this.magnitudes);
		this.spectrum.update(this.magnitudes);
	}

	/** The current spectrum of this playback. */
	public NcsvSpectrum spectrum() {
		return this.spectrum;
	}

	/** Releases the OpenAL resources. */
	public void close() {
		if (this.stopped) {
			return;
		}

		this.stopped = true;

		try {
			AL10.alSourceStop(this.sourceId);
			AL10.alDeleteSources(this.sourceId);
			AL10.alDeleteBuffers(this.bufferId);
		} catch (RuntimeException ignored) {
			// The OpenAL context may already be gone (device loss, world close).
		}
	}
}
