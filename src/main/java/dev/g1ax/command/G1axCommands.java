package dev.g1ax.command;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.g1ax.StrikeType;
import dev.g1ax.item.G1axItems;
import dev.g1ax.strike.StrikeManager;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.command.argument.BlockPosArgumentType;
import net.minecraft.item.ItemStack;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.Arrays;
import java.util.stream.Collectors;

public final class G1axCommands {
	private static final String VALID_NAMES = Arrays.stream(StrikeType.values())
		.map(type -> type.commandName)
		.collect(Collectors.joining(", "));

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
			dispatcher.register(CommandManager.literal("g1axbeams")
				.requires(CommandManager.requirePermissionLevel(CommandManager.GAMEMASTERS_CHECK))
				.then(CommandManager.literal("destructive")
					.then(CommandManager.argument("enabled", BoolArgumentType.bool())
						.executes(ctx -> {
							boolean enabled = BoolArgumentType.getBool(ctx, "enabled");
							StrikeManager.setDestructive(enabled);
							ctx.getSource().sendFeedback(() -> Text.literal("G1axBeams destructive terrain set to " + enabled), true);
							return 1;
						})))
				.then(CommandManager.literal("give")
					.executes(ctx -> {
						ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
						for (StrikeType type : StrikeType.values()) {
							player.getInventory().insertStack(new ItemStack(G1axItems.BY_TYPE.get(type)));
						}
						ctx.getSource().sendFeedback(() -> Text.literal("Gave all 7 G1axBeams weapons"), false);
						return 1;
					})
					.then(CommandManager.argument("type", StringArgumentType.word())
						.suggests((ctx, builder) -> {
							for (StrikeType type : StrikeType.values()) {
								builder.suggest(type.commandName);
							}
							return builder.buildFuture();
						})
						.executes(ctx -> {
							ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
							String name = StringArgumentType.getString(ctx, "type");
							StrikeType type = StrikeType.byName(name);
							if (type == null) {
								ctx.getSource().sendFeedback(() -> Text.literal("Unknown weapon: " + name + ". Use: " + VALID_NAMES), false);
								return 0;
							}
							player.getInventory().insertStack(new ItemStack(G1axItems.BY_TYPE.get(type)));
							ctx.getSource().sendFeedback(() -> Text.literal("Gave " + type.displayName), false);
							return 1;
						})))
				.then(CommandManager.literal("clear")
					.executes(ctx -> {
						StrikeManager.clearAll(ctx.getSource().getServer());
						ctx.getSource().sendFeedback(() -> Text.literal("Cleared active G1axBeams strikes"), true);
						return 1;
					}))
				.then(CommandManager.literal("fire")
					.then(CommandManager.argument("type", StringArgumentType.word())
						.suggests((ctx, builder) -> {
							for (StrikeType type : StrikeType.values()) {
								builder.suggest(type.commandName);
							}
							return builder.buildFuture();
						})
						.executes(ctx -> executeFire(ctx.getSource(), StringArgumentType.getString(ctx, "type"), BlockPos.ofFloored(ctx.getSource().getPosition())))
						.then(CommandManager.argument("pos", BlockPosArgumentType.blockPos())
							.executes(ctx -> executeFire(ctx.getSource(), StringArgumentType.getString(ctx, "type"), BlockPosArgumentType.getBlockPos(ctx, "pos"))))))
			)
		);
	}

	private static int executeFire(ServerCommandSource source, String name, BlockPos pos) {
		StrikeType type = StrikeType.byName(name);
		if (type == null) {
			source.sendFeedback(() -> Text.literal("Unknown strike: " + name + ". Use: " + VALID_NAMES), false);
			return 0;
		}
		ServerPlayerEntity player = source.getPlayer();
		StrikeManager.trigger(source.getWorld(), type, pos, player != null ? player.getUuid() : null);
		source.sendFeedback(() -> Text.literal("Triggered " + type.displayName + " at " + pos.getX() + " " + pos.getY() + " " + pos.getZ()), true);
		return 1;
	}

	private G1axCommands() {
	}
}
