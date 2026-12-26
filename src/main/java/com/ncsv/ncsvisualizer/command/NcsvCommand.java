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

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Implementation of the {@code /ncsv} command tree.
 */
public final class NcsvCommand {
	/** Height above the player's feet at which a new ring is placed. */
	private static final double SPAWN_HEIGHT = 2.2D;

	private NcsvCommand() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("ncsv")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("create")
						.then(Commands.argument("name", StringArgumentType.string())
								.executes(context -> create(context, StringArgumentType.getString(context, "name"), NcsvColors.DEFAULT))
								.then(Commands.argument("color", StringArgumentType.string())
										.suggests((context, builder) -> SharedSuggestionProvider.suggest(NcsvColors.names(), builder))
										.executes(context -> create(context,
												StringArgumentType.getString(context, "name"),
												NcsvColors.parse(StringArgumentType.getString(context, "color")))))))
				.then(Commands.literal("delete")
						.then(Commands.argument("name", StringArgumentType.string())
								.suggests(NcsvCommand::suggestRingNames)
								.executes(context -> delete(context, StringArgumentType.getString(context, "name")))))
				.then(Commands.literal("audio")
						.then(Commands.argument("name", StringArgumentType.string())
								.suggests(NcsvCommand::suggestRingNames)
								.then(Commands.argument("file", StringArgumentType.word())
										.suggests((context, builder) -> SharedSuggestionProvider.suggest(NcsvAudioFiles.listAvailable(), builder))
										.executes(context -> audio(context,
												StringArgumentType.getString(context, "name"),
												StringArgumentType.getString(context, "file"))))))
				.then(Commands.literal("stop")
						.then(Commands.argument("name", StringArgumentType.string())
								.suggests(NcsvCommand::suggestRingNames)
								.executes(context -> stop(context, StringArgumentType.getString(context, "name")))))
				.then(Commands.literal("list")
						.executes(NcsvCommand::list)));
	}

	// ------------------------------------------------------------------
	// Sub commands
	// ------------------------------------------------------------------

	private static int create(CommandContext<CommandSourceStack> context, String name, int color) throws CommandSyntaxException {
		CommandSourceStack source = context.getSource();
		ServerPlayer player = source.getPlayerOrException();

		String trimmed = name.trim();

		if (trimmed.isEmpty()) {
			source.sendFailure(gray("The ring name must not be empty."));
			return 0;
		}

		if (trimmed.length() > 32) {
			source.sendFailure(gray("The ring name must not be longer than 32 characters."));
			return 0;
		}

		if (color < 0) {
			source.sendFailure(gray("Unknown colour. Use a name such as ")
					.append(yellow("yellow")).append(gray(", ")).append(yellow("cyan"))
					.append(gray(", ")).append(yellow("magenta"))
					.append(gray(" or a hex value such as ")).append(yellow("#FF8800")).append(gray(".")));
			return 0;
		}

		if (NcsvRingIndex.exists(source.getServer(), trimmed)) {
			source.sendFailure(gray("A ring named ").append(yellow(trimmed)).append(gray(" already exists.")));
			return 0;
		}

		if (!player.onGround()) {
			source.sendFailure(gray("You have to stand on a block to create a ring."));
			return 0;
		}

		BlockPos feet = player.blockPosition();
		ServerLevel level = source.getLevel();
		BlockPos below = feet.below();

		if (!level.getBlockState(below).isSolidRender()) {
			source.sendFailure(gray("You have to stand on a solid block to create a ring."));
			return 0;
		}

		NcsvRingEntity ring = new NcsvRingEntity(NcsvEntities.RING, level);

		ring.setPos(player.getX(), player.getY() + SPAWN_HEIGHT, player.getZ());
		ring.setRingName(trimmed);
		ring.setRingColor(color);
		ring.setCustomName(Component.literal(trimmed).withStyle(ChatFormatting.WHITE));

		level.addFreshEntity(ring);
		NcsvRingIndex.register(level, ring);

		source.sendSuccess(() -> gray("Created ring ").append(yellow(trimmed)).append(gray(".")), true);
		return 1;
	}

	private static int delete(CommandContext<CommandSourceStack> context, String name) {
		CommandSourceStack source = context.getSource();
		NcsvRingEntity ring = NcsvRingIndex.find(source.getServer(), name);

		if (ring == null) {
			source.sendFailure(gray("There is no ring named ").append(yellow(name)).append(gray(".")));
			return 0;
		}

		String ringName = ring.getRingName();
		ring.setAudioFile("", 0L);
		ring.discard();
		NcsvRingIndex.unregister(ring);

		source.sendSuccess(() -> gray("Deleted ring ").append(yellow(ringName)).append(gray(".")), true);
		return 1;
	}

	private static int audio(CommandContext<CommandSourceStack> context, String name, String file) {
		CommandSourceStack source = context.getSource();
		NcsvRingEntity ring = NcsvRingIndex.find(source.getServer(), name);

		if (ring == null) {
			source.sendFailure(gray("There is no ring named ").append(yellow(name)).append(gray(".")));
			return 0;
		}

		String trimmedFile = file.trim();

		if (!NcsvAudioFiles.isSafeFileName(trimmedFile)) {
			source.sendFailure(gray("Invalid file name. Only plain file names inside ")
					.append(yellow("ncsv/audios")).append(gray(" are allowed.")));
			return 0;
		}

		if (!NcsvAudioFiles.hasSupportedExtension(trimmedFile)) {
			source.sendFailure(gray("Unsupported file type. Only ").append(yellow(".ogg"))
					.append(gray(" and ")).append(yellow(".mp3")).append(gray(" files can be played.")));
			return 0;
		}

		try {
			NcsvAudioFiles.resolve(trimmedFile);
		} catch (IOException e) {
			source.sendFailure(gray("Audio file ").append(yellow(trimmedFile))
					.append(gray(" was not found in ")).append(yellow("ncsv/audios")).append(gray(".")));
			return 0;
		}

		long startTime = source.getLevel().getLevelData().getGameTime();
		ring.setAudioFile(trimmedFile, startTime);

		source.sendSuccess(() -> gray("Playing ").append(yellow(trimmedFile))
				.append(gray(" on ring ")).append(yellow(ring.getRingName())).append(gray(".")), true);
		return 1;
	}

	private static int stop(CommandContext<CommandSourceStack> context, String name) {
		CommandSourceStack source = context.getSource();
		NcsvRingEntity ring = NcsvRingIndex.find(source.getServer(), name);

		if (ring == null) {
			source.sendFailure(gray("There is no ring named ").append(yellow(name)).append(gray(".")));
			return 0;
		}

		if (ring.getAudioFile().isEmpty()) {
			source.sendFailure(gray("Ring ").append(yellow(ring.getRingName())).append(gray(" is not playing anything.")));
			return 0;
		}

		ring.setAudioFile("", 0L);

		source.sendSuccess(() -> gray("Stopped ring ").append(yellow(ring.getRingName())).append(gray(".")), true);
		return 1;
	}

	private static int list(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		List<String> names = NcsvRingIndex.names(source.getServer());

		if (names.isEmpty()) {
			source.sendSuccess(() -> gray("No rings yet. Use ").append(yellow("/ncsv create <name>")).append(gray(".")), false);
			return 0;
		}

		source.sendSuccess(() -> gray("Rings: ").append(yellow(String.join(", ", names))), false);
		return names.size();
	}

	// ------------------------------------------------------------------
	// Helpers
	// ------------------------------------------------------------------

	private static CompletableFuture<Suggestions> suggestRingNames(CommandContext<CommandSourceStack> context,
			SuggestionsBuilder builder) {
		return SharedSuggestionProvider.suggest(NcsvRingIndex.names(context.getSource().getServer()), builder);
	}

	private static MutableComponent gray(String text) {
		return Component.literal(text).withStyle(ChatFormatting.GRAY);
	}

	private static MutableComponent yellow(String text) {
		return Component.literal(text).withStyle(ChatFormatting.YELLOW);
	}
}
