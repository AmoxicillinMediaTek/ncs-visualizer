# NCS Visualizer

A Minecraft **Fabric** mod that turns a music file into a glowing, pulsing
3D audio visualizer ring — in the spirit of the NoCopyrightSounds (NCS)
visualizer videos.

> **This is an unofficial fan project.** It is not affiliated with, endorsed by,
> or connected to NoCopyrightSounds or any of its creators. It contains no
> NoCopyrightSounds branding, artwork or music. You supply your own legally
> obtained audio files.

![ring](https://img.shields.io/badge/minecraft-1.21.11-4caf50) ![fabric](https://img.shields.io/badge/fabric--API-0.141.7%2B1.21.11-blue)

---

## Features

* A **neon ring** that hovers in the world and always turns towards the player
  who looks at it (client side billboard).
* A **bright, thick outer rim**, a **soft outer halo** and a **fine particle
  mesh** (crossing lines and dots) with a **wavy inner edge** that fades
  towards the centre.
* **Sparse sparkles** drifting inside of the ring.
* **See-through centre** — you can always see the world through the ring.
* **Full bright and translucent**: the ring uses additive blending and is
  completely unaffected by the world lighting, so it glows in full daylight
  and in complete darkness.
* **Real time reaction to the music**: the bass makes the ring pulse, the mids
  create ripples along the inner edge and the highs make the sparkles sparkle.
  When nothing is playing the ring keeps a gentle idle animation.
* **Per ring colour**: yellow by default, 15 named colours and any `#RRGGBB`
  value are supported.
* **Local audio playback** of `.ogg` and `.mp3` files that live in your own
  installation — the files are never uploaded anywhere.
* Ring names are unique, rings survive world reloads and the ring is completely
  inert: it has no gravity, no collision, cannot be pushed, cannot be attacked
  and cannot be interacted with.

## How it works

### The entity

`NcsvRingEntity` is a custom vanilla entity type (`ncsv_visualizer:ring`).
It is registered with `MobCategory.MISC`, has no gravity, no collision and is
invulnerable. `isPickable()`, `isAttackable()` and `canBeHitByProjectile()` are
overridden so that the ring has **no interaction hitbox** and can neither be
targeted nor attacked.

The ring stores four pieces of state in the vanilla **data tracker**, which
means they are synchronised to every client automatically:

| Field | Type | Purpose |
| --- | --- | --- |
| `RingName` | `String` | the unique name of the ring |
| `RingColor` | `int` | packed RGB colour |
| `AudioFile` | `String` | name of the audio file that should play |
| `AudioStartTime` | `long` | world time (in ticks) at which playback started |

The same values are written to the entity's NBT (`ValueOutput` / `ValueInput`), so
rings are **saved with the world** and come back after a restart or after
`/reload`.

### Rendering

Rendering happens entirely on the client, in `src/client`:

* `NcsvRingRenderState` extends the vanilla `EntityRenderState` and is filled
  in `extractRenderState(...)`, which the vanilla renderer calls for every
  tracked entity, every frame.
* `NcsvRingRenderer` extends the vanilla `EntityRenderer` and uses the 1.21.11
  **render state / submit system**: it rotates the matrix stack by
  `CameraRenderState.orientation` (that is the billboard) and then calls
  `SubmitNodeCollector#submitCustomGeometry(...)`.
* The draw call itself is a custom `RenderPipeline`
  (`ncsv_visualizer:pipeline/ring`) with **additive blending**, no depth
  writes, no culling and its own shaders
  (`assets/ncsv_visualizer/shaders/core/ncsv_ring.vsh` / `.fsh`).
* The geometry is **real geometry, not vanilla particles**: a polar mesh that
  is built once and shared by every ring (`NcsvRingGeometry`). The vertices do
  not contain final positions, they contain a polar coordinate and a layer id,
  so the *shader* turns them into the final, animated shape. That keeps the
  per frame CPU cost very low and avoids per frame allocations.
* The spectrum of every ring is passed to the shader through a tiny 66 × 16
  data texture (`NcsvSpectrumTexture`). One row of that texture belongs to one
  ring, so any number of rings can be drawn with a single pipeline and a
  single texture binding.

### The FFT pipeline

`NcsvAudioEngine` plays the audio of every ring through **OpenAL** (LWJGL,
which already ships with Minecraft) and analyses it in real time:

1. The file is decoded **off the main thread** into mono PCM.
   * `.ogg` is decoded with the **STB Vorbis decoder** (`org.lwjgl.stb.STBVorbis`).
   * `.mp3` is decoded with **JLayer**, a pure Java decoder that is shipped as
     a separate, replaceable jar.
2. The PCM is uploaded into an OpenAL buffer and played from a positional
   source at the position of the ring, so the sound is correctly spatialised
   and attenuated by the game.
3. Every frame the current playback offset is read back from OpenAL
   (`AL_BYTE_OFFSET`) and **2048 samples** starting at that position are
   analysed by a radix-2 **FFT** with a **Hann window** (`NcsvFft`).
4. The 1024 FFT bins are grouped into **64 logarithmic bands** between 32 Hz
   and 16 kHz (`NcsvSpectrum`). Each band is smoothed with a **fast attack
   and a slow decay**, so the ring reacts instantly to a kick drum but fades
   out gently.
5. The bands are grouped further into a **bass**, **mid** and **high** value.
   The bass drives the pulse of the ring, the mids drive the ripples of the
   inner edge and the highs drive the sparkles.

The gain of the source follows the **master and category volume** of the game,
and playback is paused while the game is paused.

### Syncing and multiplayer

The server never sends audio data. It only synchronises the **file name** and
the **start time** of the current track through the data tracker of the ring.
Every client that has the mod installed decodes the file **locally** and
starts playback at the matching offset, calculated from the world time.

This means:

* every player needs their **own copy** of the audio file in
  `<installation>/ncsv/audios/`;
* the server also keeps a copy of the file so that it can validate the file
  name when `/ncsv audio` is used;
* **no audio is ever uploaded**, not even to the server;
* if a client does not have the file, the ring still renders (it just stays
  idle) and a warning is written to the game log.

## Requirements

* Minecraft **1.21.11**
* Java **21** or newer
* [Fabric Loader](https://fabricmc.net/use/installer/) **0.20.1** or newer
* [Fabric API](https://modrinth.com/mod/fabric-api) **0.141.7+1.21.11**

The mod has to be installed on the **client** and on the **server** (a
dedicated server needs the mod as well, because the ring entity and the
commands are server side).

## Installation

1. Install Fabric Loader and Fabric API for Minecraft 1.21.11.
2. Drop the `ncs-visualizer-1.0.0.jar` into the `mods` folder of your client
   installation.
3. Put the mod into the `mods` folder of your server as well.
4. Start the game. The folder `<installation>/ncsv/audios` is created
   automatically on startup.

## Commands

All commands require permission level 2 (game masters) and support tab
completion.

| Command | Description |
| --- | --- |
| `/ncsv create <name> [color]` | Creates a ring above the player. You have to stand on a solid block. The name has to be unique. The colour is optional and can be a name (`yellow`, `gold`, `orange`, `red`, `pink`, `magenta`, `purple`, `violet`, `blue`, `cyan`, `aqua`, `green`, `lime`, `white`, `black`) or a hex value such as `#FF8800`. |
| `/ncsv delete <name>` | Deletes a ring and stops its audio. |
| `/ncsv audio <name> <file>` | Plays a file from `ncsv/audios` on a ring. |
| `/ncsv stop <name>` | Stops the audio of a ring. |
| `/ncsv list` | Lists all known rings. |

File names may not contain path separators or `..` — only plain file names
inside `ncsv/audios` are accepted.

## Adding audio

1. Put your `.ogg` or `.mp3` file into `<installation>/ncsv/audios`.
   The folder is created automatically when the game starts.
2. In game, run `/ncsv audio <ring name> <filename>`, for example
   `/ncsv audio intro my-song.ogg`.
3. Tab completion lists the files that are available locally.

The audio loops until you run `/ncsv stop <ring name>` or delete the ring.
The ring keeps playing when you walk away, it stops when the ring is deleted
or when you leave the world.

> Only use audio that you are allowed to play. The mod does not ship with any
> music.

## Building

The repository builds with **GitHub Actions** on every push and pull request:

1. Push your changes or open a pull request.
2. The `build` workflow checks out the repository, sets up **JDK 21** and runs
   `./gradlew build`.
3. The resulting mod jar is uploaded as the workflow artifact
   **“ncs-visualizer”**.

You can also build locally if you have a machine with enough memory:

```bash
./gradlew build
```

The mod jar ends up in `build/libs/`. Building requires at least 2 GB of heap
(`org.gradle.jvmargs=-Xmx2G`).

## Limitations

* A green build proves that the mod **compiles**, not that it looks or sounds
  the way you expect. Please test it in game.
* Only **mono** audio is analysed. Stereo files are down mixed to mono.
* Only the **first** minutes of very long files are decoded into memory; a
  three minute song needs roughly 30 MB of PCM per ring.
* The ring is **not** visible through blocks. It is drawn with the normal
  depth test, so it disappears behind walls.
* The ring does not react to music that is played by Minecraft itself (for
  example a music disc) — it only reacts to the files that are assigned to it.
* If a ring is deleted while its chunk is unloaded, the ring itself stays in
  the world until the chunk is loaded again.
* The audio of a ring is stopped when the client leaves the world. It does not
  continue in the background.

## License

This mod is licensed under the **MIT** license, see [LICENSE](LICENSE).

It bundles [JLayer](https://github.com/umjammer/jlayer) (`javazoom:jlayer`) for
MP3 decoding. JLayer is licensed under the **LGPL** and is shipped as a
separate, replaceable jar inside the mod (`META-INF/jars`), so you can exchange
it for a modified version if you wish.
