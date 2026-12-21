package dev.g1ax.client;

import dev.g1ax.G1axbeams;
import dev.g1ax.StrikeType;
import dev.g1ax.net.CancelStrikesPayload;
import dev.g1ax.net.SyncStrikePayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;

public class G1axBeamsClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(SyncStrikePayload.ID, (payload, context) ->
			context.client().execute(() ->
				ClientStrikeState.addStrike(
					payload.strikeUid(),
					StrikeType.byId(payload.strikeId()),
					payload.targetPos(),
					payload.dimension(),
					payload.seed(),
					payload.lockedEntityId()
				)
			)
		);

		ClientPlayNetworking.registerGlobalReceiver(CancelStrikesPayload.ID, (payload, context) ->
			context.client().execute(ClientStrikeState::clear)
		);

		ClientTickEvents.END_CLIENT_TICK.register(ClientStrikeState::tick);
		HudElementRegistry.addLast(G1axbeams.id("telemetry_hud"), G1axHudOverlay::render);
	}
}
