package dev.g1ax.net;

import dev.g1ax.G1axbeams;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.math.BlockPos;

public record FireStrikePayload(byte strikeId, BlockPos targetPos, int lockedEntityId) implements CustomPayload {
	public static final Id<FireStrikePayload> ID = new Id<>(G1axbeams.id("fire_strike"));
	public static final PacketCodec<ByteBuf, FireStrikePayload> CODEC = PacketCodec.tuple(
		PacketCodecs.BYTE, FireStrikePayload::strikeId,
		BlockPos.PACKET_CODEC, FireStrikePayload::targetPos,
		PacketCodecs.INTEGER, FireStrikePayload::lockedEntityId,
		FireStrikePayload::new
	);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
