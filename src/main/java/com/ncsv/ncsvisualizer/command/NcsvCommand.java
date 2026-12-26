package com.ncsv.ncsvisualizer.command;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import com.ncsv.ncsvisualizer.NcsvEntities;
import com.ncsv.ncsvisualizer.entity.NcsvRingEntity;
import com.ncsv.ncsvisualizer.entity.NcsvRingIndex;
import com.ncsv.ncsvisualizer.util.NcsvAudioFiles;
import com.ncsv.ncsvisualizer.util.NcsvColors;

import net.minecraft.command.CommandSource;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;

/**
 * Implementation of the {@code /ncsv} command tree.
 */
public final class NcsvCommand {
	/** Height above the player's feet at which a new ring is placed. */
	private static final double SPAWN_HEIGHT = 2.2D;

	private NcsvCommand() {
	}

	public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
		dispatcher.register(CommandManager.literal("ncsv")
				.requires(CommandManager.requirePermissionLevel(CommandManager.GAMEMASTERS_CHECK))
				.then(CommandManager.literal("create")
						.then(CommandManager.argument("name", StringArgumentType.string())
								.executes(context -> create(context, StringArgumentType.getString(context, "name"), NcsvColors.DEFAULT))
								.then(CommandManager.argument("color", StringArgumentType.string())
										.suggests((context, builder) -> CommandSource.suggestMatching(NcsvColors.names(), builder))
										.executes(context -> create(context,
												StringArgumentType.getString(context, "name"),
												NcsvColors.parse(StringArgumentType.getString(context, "color")))))))
				.then(CommandManager.literal("delete")
						.then(CommandManager.argument("name", StringArgumentType.string())
								.suggests(NcsvCommand::suggestRingNames)
								.executes(context -> delete(context, StringArgumentType.getString(context, "name")))))
				.then(CommandManager.literal("audio")
						.then(CommandManager.argument("name", StringArgumentType.string())
								.suggests(NcsvCommand::suggestRingNames)
								.then(CommandManager.argument("file", StringArgumentType.word())
										.suggests((context, builder) -> CommandSource.suggestMatching(NcsvAudioFiles.listAvailable(), builder))
										.executes(context -> audio(context,
												StringArgumentType.getString(context, "name"),
												StringArgumentType.getString(context, "file"))))))
				.then(CommandManager.literal("stop")
						.then(CommandManager.argument("name", StringArgumentType.string())
								.suggests(NcsvCommand::suggestRingNames)
								.executes(context -> stop(context, StringArgumentType.getString(context, "name")))))
				.then(CommandManager.literal("list")
						.executes(NcsvCommand::list)));
	}

	// ------------------------------------------------------------------
	// Sub commands
	// ------------------------------------------------------------------

	private static int create(CommandContext<ServerCommandSource> context, String name, int color) throws CommandSyntaxException {
		ServerCommandSource source = context.getSource();
		PlayerEntity player = source.getPlayerOrThrow();

		String trimmed = name.trim();

		if (trimmed.isEmpty()) {
			source.sendError(gray("The ring name must not be empty."));
			return 0;
		}

		if (trimmed.length() > 32) {
			source.sendError(gray("The ring name must not be longer than 32 characters."));
			return 0;
		}

		if (color < 0) {
			source.sendError(gray("Unknown colour. Use a name such as ")
					.append(yellow("yellow")).append(gray(", ")).append(yellow("cyan"))
					.append(gray(", ")).append(yellow("magenta"))
					.append(gray(" or a hex value such as ")).append(yellow("#FF8800")).append(gray(".")));
			return 0;
		}

		if (NcsvRingIndex.exists(source.getServer(), trimmed)) {
			source.sendError(gray("A ring named ").append(yellow(trimmed)).append(gray(" already exists.")));
			return 0;
		}

		if (!player.isOnGround()) {
			source.sendError(gray("You have to stand on a block to create a ring."));
			return 0;
		}

		BlockPos feet = player.getBlockPos();

		if (!source.getWorld().getBlockState(feet.down()).isSolidBlock(source.getWorld(), feet.down())) {
			source.sendError(gray("You have to stand on a solid block to create a ring."));
			return 0;
		}

		ServerWorld world = source.getWorld();
		NcsvRingEntity ring = new NcsvRingEntity(NcsvEntities.RING, world);

		ring.setPosition(player.getX(), player.getY() + SPAWN_HEIGHT, player.getZ());
		ring.setRingName(trimmed);
		ring.setRingColor(color);
		ring.setCustomName(Text.literal(trimmed).formatted(Formatting.WHITE));

		world.spawnEntity(ring);
		NcsvRingIndex.register(world, ring);

		source.sendFeedback(() -> gray("Created ring ").append(yellow(trimmed)).append(gray(".")), true);
		return 1;
	}

	private static int delete(CommandContext<ServerCommandSource> context, String name) {
		ServerCommandSource source = context.getSource();
		NcsvRingEntity ring = NcsvRingIndex.find(source.getServer(), name);

		if (ring == null) {
			source.sendError(gray("There is no ring named ").append(yellow(name)).append(gray(".")));
			return 0;
		}

		String ringName = ring.getRingName();
		ring.setAudioFile("", 0L);
		ring.remove(Entity.RemovalReason.DISCARDED);
		NcsvRingIndex.unregister(ring);

		source.sendFeedback(() -> gray("Deleted ring ").append(yellow(ringName)).append(gray(".")), true);
		return 1;
	}

	private static int audio(CommandContext<ServerCommandSource> context, String name, String file) {
		ServerCommandSource source = context.getSource();
		NcsvRingEntity ring = NcsvRingIndex.find(source.getServer(), name);

		if (ring == null) {
			source.sendError(gray("There is no ring named ").append(yellow(name)).append(gray(".")));
			return 0;
		}

		String trimmedFile = file.trim();

		if (!NcsvAudioFiles.isSafeFileName(trimmedFile)) {
			source.sendError(gray("Invalid file name. Only plain file names inside ")
					.append(yellow("ncsv/audios")).append(gray(" are allowed.")));
			return 0;
		}

		if (!NcsvAudioFiles.hasSupportedExtension(trimmedFile)) {
			source.sendError(gray("Unsupported file type. Only ").append(yellow(".ogg"))
					.append(gray(" and ")).append(yellow(".mp3")).append(gray(" files can be played.")));
			return 0;
		}

		try {
			NcsvAudioFiles.resolve(trimmedFile);
		} catch (IOException e) {
			source.sendError(gray("Audio file ").append(yellow(trimmedFile))
					.append(gray(" was not found in ")).append(yellow("ncsv/audios")).append(gray(".")));
			return 0;
		}

		long startTime = source.getWorld().getLevelProperties().getTime();
		ring.setAudioFile(trimmedFile, startTime);

		source.sendFeedback(() -> gray("Playing ").append(yellow(trimmedFile))
				.append(gray(" on ring ")).append(yellow(ring.getRingName())).append(gray(".")), true);
		return 1;
	}

	private static int stop(CommandContext<ServerCommandSource> context, String name) {
		ServerCommandSource source = context.getSource();
		NcsvRingEntity ring = NcsvRingIndex.find(source.getServer(), name);

		if (ring == null) {
			source.sendError(gray("There is no ring named ").append(yellow(name)).append(gray(".")));
			return 0;
		}

		if (ring.getAudioFile().isEmpty()) {
			source.sendError(gray("Ring ").append(yellow(ring.getRingName())).append(gray(" is not playing anything.")));
			return 0;
		}

		ring.setAudioFile("", 0L);

		source.sendFeedback(() -> gray("Stopped ring ").append(yellow(ring.getRingName())).append(gray(".")), true);
		return 1;
	}

	private static int list(CommandContext<ServerCommandSource> context) {
		ServerCommandSource source = context.getSource();
		List<String> names = NcsvRingIndex.names(source.getServer());

		if (names.isEmpty()) {
			source.sendFeedback(() -> gray("No rings yet. Use ").append(yellow("/ncsv create <name>")).append(gray(".")), false);
			return 0;
		}

		source.sendFeedback(() -> gray("Rings: ").append(yellow(String.join(", ", names))), false);
		return names.size();
	}

	// ------------------------------------------------------------------
	// Helpers
	// ------------------------------------------------------------------

	private static CompletableFuture<Suggestions> suggestRingNames(CommandContext<ServerCommandSource> context,
			SuggestionsBuilder builder) {
		return CommandSource.suggestMatching(NcsvRingIndex.names(context.getSource().getServer()), builder);
	}

	private static MutableText gray(String text) {
		return Text.literal(text).formatted(Formatting.GRAY);
	}

	private static MutableText yellow(String text) {
		return Text.literal(text).formatted(Formatting.YELLOW);
	}
}
