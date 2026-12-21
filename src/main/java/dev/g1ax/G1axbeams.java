package dev.g1ax;

import dev.g1ax.command.G1axCommands;
import dev.g1ax.entity.G1axEntities;
import dev.g1ax.item.BeamDesignatorItem;
import dev.g1ax.item.G1axItems;
import dev.g1ax.net.CancelStrikesPayload;
import dev.g1ax.net.FireStrikePayload;
import dev.g1ax.net.SyncStrikePayload;
import dev.g1ax.strike.StrikeManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.item.ItemStack;
import net.minecraft.recipe.Recipe;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

public class G1axbeams implements ModInitializer {
	public static final String MOD_ID = "g1axbeams";

	@Override
	public void onInitialize() {
		G1axItems.initialize();
		G1axEntities.initialize();

		PayloadTypeRegistry.playC2S().register(FireStrikePayload.ID, FireStrikePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(SyncStrikePayload.ID, SyncStrikePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(CancelStrikesPayload.ID, CancelStrikesPayload.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(FireStrikePayload.ID, (payload, context) -> {
			ServerPlayerEntity player = context.player();
			StrikeType type = StrikeType.byId(payload.strikeId());
			context.server().execute(() -> {
				BeamDesignatorItem item = G1axItems.BY_TYPE.get(type);
				ItemStack main = player.getMainHandStack();
				ItemStack off = player.getOffHandStack();
				Hand hand = main.isOf(item) ? Hand.MAIN_HAND : (off.isOf(item) ? Hand.OFF_HAND : null);
				if (hand == null) {
					return;
				}
				ItemStack match = player.getStackInHand(hand);
				if (player.getItemCooldownManager().isCoolingDown(match)) {
					return;
				}
				if (player.getBlockPos().getSquaredDistance(payload.targetPos()) > 420.0 * 420.0) {
					return;
				}
				item.applyCooldown(player, match);
				if (!player.getAbilities().creativeMode) {
					match.damage(1, player, hand);
				}
				ServerWorld world = (ServerWorld) player.getEntityWorld();
				StrikeManager.trigger(world, type, payload.targetPos(), player.getUuid(), payload.lockedEntityId());
			});
		});

		ServerTickEvents.END_SERVER_TICK.register(StrikeManager::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(StrikeManager::clearAll);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			List<RegistryKey<Recipe<?>>> keys = new ArrayList<>();
			for (StrikeType type : StrikeType.values()) {
				keys.add(RegistryKey.of(RegistryKeys.RECIPE, id(type.itemName)));
			}
			handler.getPlayer().unlockRecipes(keys);
		});
		G1axCommands.register();
	}

	public static Identifier id(String path) {
		return Identifier.of(MOD_ID, path);
	}
}
