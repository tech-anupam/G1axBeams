package dev.g1ax.strike;

import dev.g1ax.G1axbeams;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Property;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.DataInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.zip.GZIPInputStream;

public final class TempleStructureLoader {
	private static final Logger LOGGER = LoggerFactory.getLogger(G1axbeams.MOD_ID);
	private static boolean loaded = false;
	private static BlockState[] palette = new BlockState[0];
	private static byte[] dxArr = new byte[0];
	private static byte[] dyArr = new byte[0];
	private static byte[] dzArr = new byte[0];
	private static short[] palArr = new short[0];
	private static int surfaceStartIndex = 0;

	private static synchronized void ensureLoaded() {
		if (loaded) {
			return;
		}
		loaded = true;
		try (InputStream raw = TempleStructureLoader.class.getResourceAsStream("/data/g1axbeams/structures/temple.bin")) {
			if (raw == null) {
				LOGGER.error("Missing /data/g1axbeams/structures/temple.bin resource");
				return;
			}
			try (DataInputStream in = new DataInputStream(new GZIPInputStream(raw))) {
				int palCount = in.readInt();
				palette = new BlockState[palCount];
				for (int i = 0; i < palCount; i++) {
					String name = in.readUTF();
					int propCount = in.readUnsignedByte();
					Block block = resolveBlock(name);
					BlockState state = block.getDefaultState();
					for (int p = 0; p < propCount; p++) {
						String k = readShortString(in);
						String v = readShortString(in);
						state = applyProperty(state, k, v);
					}
					palette[i] = state;
				}
				int count = in.readInt();
				dxArr = new byte[count];
				dyArr = new byte[count];
				dzArr = new byte[count];
				palArr = new short[count];
				surfaceStartIndex = count;
				for (int i = 0; i < count; i++) {
					dxArr[i] = in.readByte();
					dyArr[i] = in.readByte();
					dzArr[i] = in.readByte();
					palArr[i] = in.readShort();
					if (dyArr[i] >= 0 && surfaceStartIndex == count) {
						surfaceStartIndex = i;
					}
				}
				LOGGER.info("Loaded temple.bin: {} palette entries, {} blocks, surfaceStart={}", palCount, count, surfaceStartIndex);
			}
		} catch (Throwable t) {
			LOGGER.error("Failed loading temple.bin", t);
			dxArr = new byte[0];
			dyArr = new byte[0];
			dzArr = new byte[0];
			palArr = new short[0];
			surfaceStartIndex = 0;
		}
	}

	private static String readShortString(DataInputStream in) throws Exception {
		int len = in.readUnsignedByte();
		byte[] bytes = in.readNBytes(len);
		return new String(bytes, StandardCharsets.UTF_8);
	}

	private static Block resolveBlock(String idStr) {
		Identifier id = Identifier.tryParse(idStr);
		if (id != null && Registries.BLOCK.containsId(id)) {
			return Registries.BLOCK.get(id);
		}
		if (idStr.contains("wall_skull")) {
			return Blocks.WITHER_SKELETON_WALL_SKULL;
		}
		if (idStr.contains("skull")) {
			return Blocks.WITHER_SKELETON_SKULL;
		}
		if (idStr.contains("chain")) {
			return Blocks.IRON_CHAIN;
		}
		return Blocks.RED_NETHER_BRICKS;
	}

	private static <T extends Comparable<T>> BlockState applyProperty(BlockState state, String key, String value) {
		Property<?> prop = state.getBlock().getStateManager().getProperty(key);
		if (prop == null) {
			return state;
		}
		return applyTyped(state, prop, value);
	}

	private static <T extends Comparable<T>> BlockState applyTyped(BlockState state, Property<T> prop, String value) {
		Optional<T> parsed = prop.parse(value);
		return parsed.map(t -> state.with(prop, t)).orElse(state);
	}

	public static int getBlockCount() {
		ensureLoaded();
		return dxArr.length;
	}

	public static int getSurfaceStartIndex() {
		ensureLoaded();
		return surfaceStartIndex;
	}

	public static int placeUpToLayer(ServerWorld world, BlockPos origin, int startIndex, int maxDy) {
		ensureLoaded();
		int total = dxArr.length;
		if (total == 0 || startIndex >= total) {
			return total;
		}
		int minY = world.getBottomY() + 1;
		int i = startIndex;
		while (i < total && dyArr[i] <= maxDy) {
			int px = origin.getX() + dxArr[i];
			int py = origin.getY() + dyArr[i];
			int pz = origin.getZ() + dzArr[i];
			if (py > minY) {
				BlockPos pos = new BlockPos(px, py, pz);
				if (!world.getBlockState(pos).isOf(Blocks.BEDROCK)) {
					int pi = palArr[i] & 0xFFFF;
					if (pi < palette.length) {
						world.setBlockState(pos, palette[pi], Block.NOTIFY_LISTENERS);
					}
				}
			}
			i++;
		}
		return i;
	}

	public static int placeRange(ServerWorld world, BlockPos origin, int startIndex, int count) {
		ensureLoaded();
		int total = dxArr.length;
		if (total == 0 || startIndex >= total) {
			return total;
		}
		int end = Math.min(total, startIndex + count);
		int minY = world.getBottomY() + 1;
		for (int i = startIndex; i < end; i++) {
			int px = origin.getX() + dxArr[i];
			int py = origin.getY() + dyArr[i];
			int pz = origin.getZ() + dzArr[i];
			if (py <= minY) {
				continue;
			}
			BlockPos pos = new BlockPos(px, py, pz);
			if (world.getBlockState(pos).isOf(Blocks.BEDROCK)) {
				continue;
			}
			int pi = palArr[i] & 0xFFFF;
			if (pi < palette.length) {
				world.setBlockState(pos, palette[pi], Block.NOTIFY_LISTENERS);
			}
		}
		return end;
	}

	private TempleStructureLoader() {
	}
}
