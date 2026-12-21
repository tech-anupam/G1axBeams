package dev.g1ax.client.mixin;

import dev.g1ax.client.ClientStrikeState;
import dev.g1ax.item.BeamDesignatorItem;
import dev.g1ax.net.FireStrikePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.client.option.GameOptions;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public class MinecraftClientMixin {
	@Shadow @Final public GameOptions options;
	@Shadow @Nullable public ClientPlayerEntity player;
	@Shadow @Nullable public ClientPlayerInteractionManager interactionManager;

	@Inject(method = "handleInputEvents", at = @At("HEAD"))
	private void g1axbeams$fireOnAttack(CallbackInfo ci) {
		if (player == null || interactionManager == null) {
			return;
		}
		if (!player.isUsingItem() || !ClientStrikeState.canFire()) {
			return;
		}
		ItemStack active = player.getActiveItem();
		if (!(active.getItem() instanceof BeamDesignatorItem item)) {
			return;
		}
		if (!options.attackKey.isPressed()) {
			return;
		}
		ClientStrikeState.updateAimRaycast((MinecraftClient) (Object) this, 1.0f);
		if (!ClientStrikeState.isAimHit()) {
			return;
		}
		BlockPos target = ClientStrikeState.getAimBlock();
		int lockedEntityId = ClientStrikeState.getAimEntityId();
		interactionManager.stopUsingItem(player);
		item.applyCooldown(player, active);
		ClientStrikeState.onLocalFire(item.getStrikeType(), target);
		ClientPlayNetworking.send(new FireStrikePayload((byte) item.getStrikeType().id, target, lockedEntityId));
	}
}
