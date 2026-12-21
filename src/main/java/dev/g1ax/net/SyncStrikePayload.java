package dev.g1ax.net;

import dev.g1ax.G1axbeams;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public record SyncStrikePayload(int strikeUid, byte strikeId, BlockPos targetPos, long seed, RegistryKey<World> dimension, int lockedEntityId) implements CustomPayload {
	public static final Id<SyncStrikePayload> ID = new Id<>(G1axbeams.id("sync_strike"));
	public static final PacketCodec<ByteBuf, SyncStrikePayload> CODEC = PacketCodec.tuple(
		PacketCodecs.INTEGER, SyncStrikePayload::strikeUid,
		PacketCodecs.BYTE, SyncStrikePayload::strikeId,
		BlockPos.PACKET_CODEC, SyncStrikePayload::targetPos,
		PacketCodecs.VAR_LONG, SyncStrikePayload::seed,
		RegistryKey.createPacketCodec(RegistryKeys.WORLD), SyncStrikePayload::dimension,
		PacketCodecs.INTEGER, SyncStrikePayload::lockedEntityId,
		SyncStrikePayload::new
	);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
