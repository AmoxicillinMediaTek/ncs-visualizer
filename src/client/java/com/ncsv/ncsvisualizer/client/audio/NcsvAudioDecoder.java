package com.ncsv.ncsvisualizer.client.audio;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.BitstreamException;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.DecoderException;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;

import org.lwjgl.BufferUtils;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.stb.STBVorbisInfo;

/**
 * Decodes local audio files into mono PCM.
 *
 * <p>OGG Vorbis is decoded with the STB decoder that ships with LWJGL (and
 * therefore with Minecraft), MP3 is decoded with the pure Java JLayer decoder.
 * Decoding always happens on a background thread, never on the render thread.
 */
public final class NcsvAudioDecoder {
	/** Decoded mono samples together with their sample rate. */
	public record Decoded(float[] samples, int sampleRate) {
	}

	private NcsvAudioDecoder() {
	}

	/** Decodes the given file, choosing the decoder based on the file extension. */
	public static Decoded decode(Path file) throws IOException {
		String name = file.getFileName().toString().toLowerCase(Locale.ROOT);

		if (name.endsWith(".ogg")) {
			return decodeOgg(file);
		}

		if (name.endsWith(".mp3")) {
			return decodeMp3(file);
		}

		throw new IOException("Unsupported audio format: " + name);
	}

	// ------------------------------------------------------------------
	// OGG Vorbis (STB)
	// ------------------------------------------------------------------

	private static Decoded decodeOgg(Path file) throws IOException {
		byte[] bytes = Files.readAllBytes(file);
		ByteBuffer data = BufferUtils.createByteBuffer(bytes.length);
		data.put(bytes);
		data.rewind();
		IntBuffer error = BufferUtils.createIntBuffer(1);
		long handle = STBVorbis.stb_vorbis_open_memory(data, error, null);

		if (handle == 0) {
			throw new IOException("Could not decode OGG file (STB error " + error.get(0) + ")");
		}

		try {
			STBVorbisInfo info = STBVorbisInfo.malloc();
			int channels;
			int sampleRate;

			try {
				STBVorbis.stb_vorbis_get_info(handle, info);
				channels = Math.max(1, info.channels());
				sampleRate = info.sample_rate();
			} finally {
				info.free();
			}

			int frames = STBVorbis.stb_vorbis_stream_length_in_samples(handle);

			if (frames <= 0) {
				throw new IOException("The OGG file does not contain any samples");
			}

			// STB writes channels * frames shorts, LWJGL additionally requires at
			// least frames * 2 shorts of free space, so allocate the larger of both.
			ShortBuffer shorts = BufferUtils.createShortBuffer(frames * Math.max(channels, 2));
			int read = STBVorbis.stb_vorbis_get_samples_short_interleaved(handle, frames, shorts);

			if (read <= 0) {
				throw new IOException("The OGG file does not contain any samples");
			}

			float[] mono = new float[read];

			for (int i = 0; i < read; i++) {
				float sum = 0.0f;

				for (int channel = 0; channel < channels; channel++) {
					sum += shorts.get(i * channels + channel);
				}

				mono[i] = sum / (channels * 32768.0f);
			}

			return new Decoded(mono, sampleRate);
		} finally {
			STBVorbis.stb_vorbis_close(handle);
		}
	}

	// ------------------------------------------------------------------
	// MP3 (JLayer)
	// ------------------------------------------------------------------

	private static Decoded decodeMp3(Path file) throws IOException {
		try (InputStream in = new BufferedInputStream(Files.newInputStream(file))) {
			Bitstream bitstream = new Bitstream(in);
			Decoder decoder = new Decoder();

			Header header;

			try {
				header = bitstream.readFrame();
			} catch (BitstreamException e) {
				throw new IOException("Could not read the MP3 header", e);
			}

			if (header == null) {
				throw new IOException("The MP3 file does not contain any frames");
			}

			int channels = header.mode() == Header.SINGLE_CHANNEL ? 1 : 2;
			int sampleRate = header.sample_frequency();
			SampleBuffer buffer = new SampleBuffer(sampleRate, channels);
			decoder.setOutputBuffer(buffer);

			GrowableFloats samples = new GrowableFloats(1 << 16);

			while (header != null) {
				try {
					decoder.decodeFrame(header, bitstream);
				} catch (DecoderException e) {
					break;
				}

				int length = buffer.getBufferLength();
				short[] data = buffer.getBuffer();
				int frames = length / channels;

				for (int i = 0; i < frames; i++) {
					float sum = 0.0f;

					for (int channel = 0; channel < channels; channel++) {
						sum += data[i * channels + channel];
					}

					samples.add(sum / (channels * 32768.0f));
				}

				buffer.clear_buffer();

				try {
					header = bitstream.readFrame();
				} catch (BitstreamException e) {
					break;
				}
			}

			if (samples.size() == 0) {
				throw new IOException("The MP3 file does not contain any samples");
			}

			return new Decoded(samples.toArray(), sampleRate);
		}
	}

	/** Tiny growable float buffer that avoids boxing and repeated allocation. */
	private static final class GrowableFloats {
		private float[] data;
		private int size;

		GrowableFloats(int initialCapacity) {
			this.data = new float[Math.max(16, initialCapacity)];
		}

		void add(float value) {
			if (this.size == this.data.length) {
				float[] grown = new float[this.data.length * 2];
				System.arraycopy(this.data, 0, grown, 0, this.size);
				this.data = grown;
			}

			this.data[this.size++] = value;
		}

		int size() {
			return this.size;
		}

		float[] toArray() {
			float[] result = new float[this.size];
			System.arraycopy(this.data, 0, result, 0, this.size);
			return result;
		}
	}
}
