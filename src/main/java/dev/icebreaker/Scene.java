package dev.icebreaker;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** The frozen lake at night behind the home screen and Minecraft's menus. */
final class Scene {
	private static final Identifier MAP = Identifier.fromNamespaceAndPath("packed-ice-miner", "scene_map");
	private static final float HOUSE_X = 16, HOUSE_Z = 32;
	private static final long START = System.nanoTime();
	private static boolean baked;
	private static long frame;
	private static float lookX, lookY;

	private Scene() {
	}

	/**
	 * Draws the scene over the whole screen, sharp or blurred, and blurs it by {@code blur} for glass panels. The camera leans slowly
	 * towards the mouse.
	 */
	static void draw(GuiGraphicsExtractor g, int mouseX, int mouseY, float blur, boolean soft) {
		if (!baked) {
			Minecraft.getInstance().getTextureManager().registerProvider(MAP, new ExternalTextureProvider(TextureResources.from2dImage(() -> "Ice Miner scene", bake())));
			baked = true;
		}
		long now = System.nanoTime();
		float follow = 1 - (float) Math.exp(-Math.min(0.1F, (now - frame) * 1E-9F) * 1.5F);
		frame = now;
		lookX += (Math.clamp(mouseX * 2F / g.guiWidth() - 1, -1, 1) - lookX) * follow;
		lookY += (Math.clamp(1 - mouseY * 2F / g.guiHeight(), -1, 1) - lookY) * follow;
		// shortcut: the clock wraps every hour so it stays precise in the shader, which makes the snow jump once an hour.
		MenuDraw.scene(g, MAP, (now - START) * 1E-9F % 3600, lookX, lookY, blur, soft);
	}

	/** Per column of blocks: the ground height, then where the leaves above it end and start, in quarter blocks. */
	private static NativeImage bake() {
		NativeImage image = new NativeImage(256, 256, false);
		for (int x = 0; x < 256; x++) {
			for (int z = 0; z < 256; z++) {
				float[] column = column(x - 128, z - 8);
				image.setPixel(x, z, ARGB.color(255, Math.round(column[0] * 4), Math.round(column[1] * 4), Math.round(column[2] * 4)));
			}
		}
		return image;
	}

	private static float[] column(float x, float z) {
		float h = ground(x, z), top = 0, low = 0;
		float houseX = Math.abs(x - HOUSE_X), houseZ = Math.abs(z - HOUSE_Z);
		if (houseX <= 3 && houseZ <= 3) return new float[] {h + 3 + (3 - houseX), 0, 0};
		for (int i = 0; i < 9; i++) {
			float cellX = (float) Math.floor(x / 6) + i % 3 - 1, cellZ = (float) Math.floor(z / 6) + i / 3 - 1;
			float middleX = cellX * 6 + (float) Math.floor(6 * hash(cellX + 5, cellZ + 5)), middleZ = cellZ * 6 + (float) Math.floor(6 * hash(cellX + 9, cellZ + 9));
			float root = ground(middleX, middleZ);
			boolean byHouse = Math.abs(middleX - HOUSE_X) < 9 && middleZ < HOUSE_Z + 8;
			if (hash(cellX + 17, cellZ + 17) < 0.66F || root < 2 || root > 17 || byHouse || middleZ < 30) continue;
			float ring = Math.abs(x - middleX) + Math.abs(z - middleZ), tall = 8 + (float) Math.floor(5 * hash(cellX + 2, cellZ + 2));
			if (ring > 3) continue;
			float leaves = root + tall - (ring == 0 ? 0 : ring * 2 + 0.5F + (ring >= 3 ? 1 : 0));
			if (leaves > h && leaves > top) {
				top = leaves;
				low = root + (ring < 2 ? 1 : 1.6F);
			}
		}
		return new float[] {h, top, low};
	}

	/** Height of a column of blocks; 0 is the frozen lake. */
	private static float ground(float x, float z) {
		float shore = Math.abs(x - 7 * Mth.sin(z * 0.045F)) - 13 + 7 * noise(x * 0.09F, z * 0.09F);
		float awayX = Math.max(Math.abs(x - HOUSE_X) - 4, 0), awayZ = Math.max(Math.abs(z - HOUSE_Z) - 4, 0);
		// The flat shore and the jetty the cabin stands on.
		if (Math.max(awayX, awayZ) < 0.5F || awayX + awayZ < 2.5F && x > HOUSE_X) return 3;
		float rise = Math.max(shore, (z - 74) * 0.9F);
		if (rise <= 0) return 0;
		float peaks = noise(x * 0.055F + 3.7F, z * 0.055F + 3.7F);
		float h = Math.min(rise * 0.35F, 3) + smoothstep(4, 46, rise) * (6 + 30 * peaks * peaks)
			+ 3 * noise(x * 0.21F, z * 0.21F) * smoothstep(1, 12, rise);
		return (float) Math.floor(Mth.lerp(smoothstep(0, 7, Math.max(awayX, awayZ)), 2, h)) + 1;
	}

	// The same hash and value noise as the shader.
	private static float hash(float x, float z) {
		float a = Mth.frac(x * 0.1031F), b = Mth.frac(z * 0.1031F), c = a;
		float d = a * (b + 33.33F) + b * (c + 33.33F) + c * (a + 33.33F);
		return Mth.frac((a + d + b + d) * (c + d));
	}

	private static float noise(float x, float z) {
		float ix = (float) Math.floor(x), iz = (float) Math.floor(z), fx = x - ix, fz = z - iz;
		fx = fx * fx * (3 - 2 * fx);
		fz = fz * fz * (3 - 2 * fz);
		return Mth.lerp(fz, Mth.lerp(fx, hash(ix, iz), hash(ix + 1, iz)), Mth.lerp(fx, hash(ix, iz + 1), hash(ix + 1, iz + 1)));
	}

	private static float smoothstep(float from, float to, float x) {
		x = Math.clamp((x - from) / (to - from), 0, 1);
		return x * x * (3 - 2 * x);
	}
}
