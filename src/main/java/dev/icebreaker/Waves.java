package dev.icebreaker;

import java.util.Random;

/** Waves that run over the ice behind the menus: how far each cell is pushed up or down, and how much it glows. */
final class Waves {
	static final int W = 160, H = 90;
	/** By the hour of the day: when, then the ice's color and the two colors of the light under it. */
	private static final float[][] SKIES = {
		{1, 0.012F, 0.022F, 0.060F, 0.10F, 0.42F, 1.00F, 0.32F, 0.20F, 0.95F},
		{7.5F, 0.030F, 0.025F, 0.075F, 0.22F, 0.45F, 1.00F, 1.00F, 0.42F, 0.42F},
		{13, 0.015F, 0.045F, 0.085F, 0.12F, 0.68F, 1.00F, 0.35F, 0.95F, 0.85F},
		{19, 0.035F, 0.018F, 0.070F, 0.40F, 0.25F, 1.00F, 1.00F, 0.36F, 0.30F}};

	private final float[] height = new float[W * H], speed = new float[W * H], glow = new float[W * H];
	private final Random random;
	private int quiet = 60;

	Waves(long seed) {
		random = new Random(seed);
	}

	/** A sixtieth of a second. */
	void step() {
		if (--quiet < 0) {
			quiet = 150 + random.nextInt(400);
			push(random.nextFloat(), random.nextFloat(), 4, random.nextBoolean() ? 0.3F : -0.3F, 0.35F);
		}
		for (int j = 0; j < H; j++) {
			for (int i = 0, k = j * W; i < W; i++, k++) {
				float around = height[i > 0 ? k - 1 : k] + height[i < W - 1 ? k + 1 : k] + height[j > 0 ? k - W : k] + height[j < H - 1 ? k + W : k];
				speed[k] = (speed[k] + 0.22F * (around - 4 * height[k]) - 0.004F * height[k]) * 0.982F;
			}
		}
		for (int k = 0; k < height.length; k++) {
			height[k] = Math.clamp(height[k] + speed[k], -3, 3);
			glow[k] *= 0.972F;
		}
	}

	/** Pushes the ice around a point of the screen up or down, {@code reach} cells wide, and lights it. */
	void push(float x, float y, float reach, float by, float light) {
		int far = (int) (reach * 2.5F), middleX = (int) (x * W), middleY = (int) (y * H);
		for (int j = Math.max(0, middleY - far); j <= Math.min(H - 1, middleY + far); j++) {
			for (int i = Math.max(0, middleX - far); i <= Math.min(W - 1, middleX + far); i++) {
				float dx = i + 0.5F - x * W, dy = j + 0.5F - y * H, near = (float) Math.exp(-(dx * dx + dy * dy) / (reach * reach));
				speed[j * W + i] += by * near;
				glow[j * W + i] = Math.min(1.4F, glow[j * W + i] + light * near);
			}
		}
	}

	/** What the shader reads: height in red and green, glow in blue. */
	int pixel(int x, int y) {
		int k = y * W + x, h = Math.round((height[k] / 8 + 0.5F) * 65535);
		return 0xff000000 | h << 8 | Math.round(glow[k] * 170);
	}

	/** One of the three colors at an hour from 0 to 24. */
	static int color(float hour, int which) {
		int next = 0;
		while (next < SKIES.length && SKIES[next][0] <= hour) next++;
		float[] from = SKIES[(next + 3) % 4], to = SKIES[next % 4];
		float mix = ((hour - from[0] + 24) % 24) / ((to[0] - from[0] + 24) % 24);
		mix = mix * mix * (3 - 2 * mix);
		int color = 0xff;
		for (int c = 1; c < 4; c++) color = color << 8 | Math.round((from[which * 3 + c] * (1 - mix) + to[which * 3 + c] * mix) * 255);
		return color;
	}
}
