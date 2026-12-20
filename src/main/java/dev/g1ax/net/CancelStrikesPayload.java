package dev.g1ax.net;

import dev.g1ax.G1axbeams;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

public record CancelStrikesPayload() implements CustomPayload {
	public static final CancelStrikesPayload INSTANCE = new CancelStrikesPayload();
	public static final Id<CancelStrikesPayload> ID = new Id<>(G1axbeams.id("cancel_strikes"));
	public static final PacketCodec<ByteBuf, CancelStrikesPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
