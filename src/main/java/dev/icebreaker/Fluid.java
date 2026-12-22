package dev.icebreaker;

import java.util.Random;

/**
 * Glowing light carried by a simulated fluid: every step follows from the one before, with wisps that wander at random and the mouse
 * stirring it, so it never repeats. Positions go from 0 to 1 across the screen, y down; speeds are in cells of the flow per second.
 */
final class Fluid {
	/** Cells of the flow, and of the light it carries. */
	static final int W = 160, H = 90, LIGHT_W = 384, LIGHT_H = 216;
	static final int DUST = 420;
	/** Colors of the light by the hour of the day: when, then three colors. */
	private static final float[][] SKIES = {
		{1, 0.05F, 0.85F, 0.75F, 0.18F, 0.30F, 1.00F, 0.55F, 0.20F, 1.00F},
		{7.5F, 1.00F, 0.50F, 0.28F, 1.00F, 0.30F, 0.50F, 0.30F, 0.55F, 1.00F},
		{13, 0.10F, 0.75F, 1.00F, 0.15F, 0.35F, 1.00F, 0.25F, 0.95F, 0.70F},
		{19, 1.00F, 0.38F, 0.18F, 0.95F, 0.18F, 0.55F, 0.45F, 0.22F, 1.00F}};

	private float[] u = new float[W * H], v = new float[W * H], nextU = new float[W * H], nextV = new float[W * H];
	private final float[] pressure = new float[W * H], divergence = new float[W * H], curl = new float[W * H];
	/** Red, green and blue of each light cell. */
	private float[] light = new float[LIGHT_W * LIGHT_H * 3], nextLight = new float[LIGHT_W * LIGHT_H * 3];
	/** Position, speed and how long each speck has left. */
	final float[] dustX = new float[DUST], dustY = new float[DUST], dustU = new float[DUST], dustV = new float[DUST], dustLife = new float[DUST];

	private final Random random;
	private final float[][] wisps = new float[5][5];
	private float comet = 3, cometX, cometY, cometU, cometV, cometLeft, hue;

	Fluid(long seed) {
		random = new Random(seed);
		for (int i = 0; i < wisps.length; i++) wisps[i] = new float[] {random.nextFloat(), random.nextFloat(), 0, 0, i / (float) wisps.length};
		for (int i = 0; i < DUST; i++) speck(i);
	}

	/** One step of {@code dt} seconds at an hour from 0 to 24. */
	void step(float dt, float hour) {
		hue += dt * 0.02F;
		wander(dt, hour);
		swirl(dt);
		carryFlow(dt);
		settle();
		carryLight(dt);
		carryDust(dt);
	}

	/** The mouse moved from one point to another within {@code dt} seconds. */
	void stir(float fromX, float fromY, float x, float y, float dt, float hour) {
		float moveX = (x - fromX) * W, moveY = (y - fromY) * H, length = (float) Math.sqrt(moveX * moveX + moveY * moveY);
		if (length < 0.02F) return;
		float limit = Math.min(1, 260 * dt / length), speed = limit / dt;
		int parts = Math.min(24, 1 + (int) (length / 2));
		float glow = Math.min(1, length / dt / 90) * 5 * dt / parts;
		float[] color = color(hour, hue + 0.4F);
		for (int i = 1; i <= parts; i++) {
			float at = i / (float) parts;
			splat(fromX + (x - fromX) * at, fromY + (y - fromY) * at, 0.022F, moveX * speed * 0.9F / parts, moveY * speed * 0.9F / parts, color, glow);
		}
	}

	/** A burst of light outwards from a point. */
	void burst(float x, float y, float hour) {
		float turn = random.nextFloat() * 6.28F;
		for (int i = 0; i < 18; i++) {
			float angle = turn + i * 6.2832F / 18, sin = (float) Math.sin(angle), cos = (float) Math.cos(angle), force = 60 + 55 * random.nextFloat();
			splat(x + cos * 0.035F, y + sin * 0.035F * W / H, 0.017F, cos * force, sin * force, color(hour, hue + i / 18F), 0.45F);
		}
	}

	/** Pulls everything near a point into a spin around it. */
	void whirl(float x, float y, float dt) {
		float reach = 22;
		for (int j = 1; j < H - 1; j++) {
			for (int i = 1; i < W - 1; i++) {
				float dx = i + 0.5F - x * W, dy = j + 0.5F - y * H, far = dx * dx + dy * dy;
				if (far > 9 * reach * reach / 4) continue;
				float pull = (float) Math.exp(-far / (reach * reach / 3)) * dt * 26;
				u[j * W + i] += (-dy - dx * 0.35F) * pull;
				v[j * W + i] += (dx - dy * 0.35F) * pull;
			}
		}
	}

	/** Adds a round push and glow. */
	private void splat(float x, float y, float radius, float pushX, float pushY, float[] color, float glow) {
		float r = radius * W, cx = x * W - 0.5F, cy = y * H - 0.5F;
		for (int j = Math.max(1, (int) (cy - 3 * r)); j <= Math.min(H - 2, (int) (cy + 3 * r) + 1); j++) {
			for (int i = Math.max(1, (int) (cx - 3 * r)); i <= Math.min(W - 2, (int) (cx + 3 * r) + 1); i++) {
				float fall = (float) Math.exp(-((i - cx) * (i - cx) + (j - cy) * (j - cy)) / (r * r));
				u[j * W + i] += pushX * fall;
				v[j * W + i] += pushY * fall;
			}
		}
		r = radius * LIGHT_W * 0.8F;
		cx = x * LIGHT_W - 0.5F;
		cy = y * LIGHT_H - 0.5F;
		for (int j = Math.max(0, (int) (cy - 3 * r)); j <= Math.min(LIGHT_H - 1, (int) (cy + 3 * r) + 1); j++) {
			for (int i = Math.max(0, (int) (cx - 3 * r)); i <= Math.min(LIGHT_W - 1, (int) (cx + 3 * r) + 1); i++) {
				float fall = glow * (float) Math.exp(-((i - cx) * (i - cx) + (j - cy) * (j - cy)) / (r * r));
				int at = (j * LIGHT_W + i) * 3;
				for (int c = 0; c < 3; c++) light[at + c] += color[c] * fall;
			}
		}
	}

	/** The wisps steer at random and stay off the edges; now and then a comet crosses. */
	private void wander(float dt, float hour) {
		float spread = (float) Math.sqrt(dt);
		for (float[] wisp : wisps) {
			wisp[2] += (float) random.nextGaussian() * spread * 0.16F + (0.5F - wisp[0]) * dt * 0.05F - wisp[2] * dt * 0.7F;
			wisp[3] += (float) random.nextGaussian() * spread * 0.16F + (0.5F - wisp[1]) * dt * 0.05F - wisp[3] * dt * 0.7F;
			wisp[0] += wisp[2] * dt;
			wisp[1] += wisp[3] * dt;
			for (int axis = 0; axis < 2; axis++) {
				if (wisp[axis] < 0.04F) wisp[axis + 2] = Math.abs(wisp[axis + 2]);
				if (wisp[axis] > 0.96F) wisp[axis + 2] = -Math.abs(wisp[axis + 2]);
			}
			splat(wisp[0], wisp[1], 0.042F, wisp[2] * W * dt * 8, wisp[3] * H * dt * 8, color(hour, hue + wisp[4]), 1.1F * dt);
		}
		comet -= dt;
		if (comet < 0) {
			comet = 7 + 11 * random.nextFloat();
			boolean right = random.nextBoolean();
			cometX = right ? 0.02F : 0.98F;
			cometY = 0.15F + 0.7F * random.nextFloat();
			cometU = (right ? 1 : -1) * (0.55F + 0.35F * random.nextFloat());
			cometV = (0.5F - cometY) * random.nextFloat();
			cometLeft = 1.1F + 0.5F * random.nextFloat();
		}
		if (cometLeft > 0) {
			cometLeft -= dt;
			cometX += cometU * dt;
			cometY += cometV * dt;
			splat(cometX, cometY, 0.013F, cometU * W * dt * 16, cometV * H * dt * 16, color(hour, hue + 0.7F), 5 * dt);
		}
	}

	/** Color of the light at an hour; {@code at} moves through the hour's three colors and starts over at whole numbers. */
	static float[] color(float hour, float at) {
		int next = 0;
		while (next < SKIES.length && SKIES[next][0] <= hour) next++;
		float[] from = SKIES[(next + 3) % 4], to = SKIES[next % 4];
		float mix = ((hour - from[0] + 24) % 24) / ((to[0] - from[0] + 24) % 24);
		mix = mix * mix * (3 - 2 * mix);
		at = (at - (float) Math.floor(at)) * 3;
		int first = (int) at % 3, second = (first + 1) % 3;
		float[] color = new float[3];
		for (int c = 0; c < 3; c++) {
			float a = from[1 + first * 3 + c] * (1 - mix) + to[1 + first * 3 + c] * mix, b = from[1 + second * 3 + c] * (1 - mix) + to[1 + second * 3 + c] * mix;
			color[c] = a + (b - a) * (at - (int) at);
		}
		return color;
	}

	/** Keeps small swirls alive, which the coarse cells would smooth away. */
	private void swirl(float dt) {
		for (int j = 1; j < H - 1; j++) for (int i = 1, k = j * W + 1; i < W - 1; i++, k++) curl[k] = (v[k + 1] - v[k - 1] - u[k + W] + u[k - W]) * 0.5F;
		for (int j = 2; j < H - 2; j++) {
			for (int i = 2, k = j * W + 2; i < W - 2; i++, k++) {
				float x = Math.abs(curl[k + 1]) - Math.abs(curl[k - 1]), y = Math.abs(curl[k + W]) - Math.abs(curl[k - W]);
				float push = curl[k] * dt * 4 / ((float) Math.sqrt(x * x + y * y) + 1E-3F);
				u[k] += y * push;
				v[k] -= x * push;
			}
		}
	}

	private void carryFlow(float dt) {
		float keep = (float) Math.exp(-0.35F * dt);
		for (int j = 1; j < H - 1; j++) {
			for (int i = 1, k = j * W + 1; i < W - 1; i++, k++) {
				float x = Math.clamp(i - u[k] * dt, 0, W - 1.001F), y = Math.clamp(j - v[k] * dt, 0, H - 1.001F);
				nextU[k] = sample(u, x, y) * keep;
				nextV[k] = sample(v, x, y) * keep;
			}
		}
		float[] swap = u;
		u = nextU;
		nextU = swap;
		swap = v;
		v = nextV;
		nextV = swap;
	}

	private static float sample(float[] field, float x, float y) {
		int i = (int) x, j = (int) y, k = j * W + i;
		float fx = x - i, fy = y - j, a = field[k] + (field[k + 1] - field[k]) * fx, b = field[k + W] + (field[k + W + 1] - field[k + W]) * fx;
		return a + (b - a) * fy;
	}

	/** Makes the flow go around instead of piling up; starts from the last step's pressure, so a few rounds are enough. */
	private void settle() {
		for (int j = 1; j < H - 1; j++) for (int i = 1, k = j * W + 1; i < W - 1; i++, k++) divergence[k] = (u[k + 1] - u[k - 1] + v[k + W] - v[k - W]) * 0.5F;
		for (int round = 0; round < 16; round++) {
			for (int half = 0; half < 2; half++) {
				for (int j = 1; j < H - 1; j++) {
					for (int i = 1 + (j + half & 1), k = j * W + i; i < W - 1; i += 2, k += 2) {
						float sum = pressure[i == 1 ? k : k - 1] + pressure[i == W - 2 ? k : k + 1] + pressure[j == 1 ? k : k - W] + pressure[j == H - 2 ? k : k + W];
						pressure[k] += ((sum - divergence[k]) * 0.25F - pressure[k]) * 1.6F;
					}
				}
			}
		}
		for (int j = 1; j < H - 1; j++) {
			for (int i = 1, k = j * W + 1; i < W - 1; i++, k++) {
				u[k] -= (pressure[i == W - 2 ? k : k + 1] - pressure[i == 1 ? k : k - 1]) * 0.5F;
				v[k] -= (pressure[j == H - 2 ? k : k + W] - pressure[j == 1 ? k : k - W]) * 0.5F;
			}
		}
	}

	/** Moves the light with the flow through a cubic curve between cells, which keeps thin threads sharp. */
	private void carryLight(float dt) {
		float keep = (float) Math.exp(-0.20F * dt), step = LIGHT_W / (float) W;
		java.util.stream.IntStream.range(0, LIGHT_H).parallel().forEach(j -> {
			float[] wx = new float[4], wy = new float[4];
			for (int i = 0; i < LIGHT_W; i++) {
				float cellX = Math.clamp((i + 0.5F) / step - 0.5F, 0, W - 1.001F), cellY = Math.clamp((j + 0.5F) / step - 0.5F, 0, H - 1.001F);
				float x = Math.clamp(i - sample(u, cellX, cellY) * dt * step, 0, LIGHT_W - 1.001F), y = Math.clamp(j - sample(v, cellX, cellY) * dt * step, 0, LIGHT_H - 1.001F);
				int x0 = (int) x, y0 = (int) y, out = (j * LIGHT_W + i) * 3;
				weights(x - x0, wx);
				weights(y - y0, wy);
				float red = 0, green = 0, blue = 0, most = 0, mostG = 0, mostB = 0;
				for (int b = 0; b < 4; b++) {
					int row = Math.clamp(y0 + b - 1, 0, LIGHT_H - 1) * LIGHT_W;
					for (int a = 0; a < 4; a++) {
						int from = (row + Math.clamp(x0 + a - 1, 0, LIGHT_W - 1)) * 3;
						float weight = wx[a] * wy[b], r = light[from], g = light[from + 1], l = light[from + 2];
						red += r * weight;
						green += g * weight;
						blue += l * weight;
						if (r > most) most = r;
						if (g > mostG) mostG = g;
						if (l > mostB) mostB = l;
					}
				}
				nextLight[out] = Math.clamp(red, 0, most) * keep;
				nextLight[out + 1] = Math.clamp(green, 0, mostG) * keep;
				nextLight[out + 2] = Math.clamp(blue, 0, mostB) * keep;
			}
		});
		float[] swap = light;
		light = nextLight;
		nextLight = swap;
	}

	private static void weights(float t, float[] w) {
		w[0] = t * (-0.5F + t * (1 - 0.5F * t));
		w[1] = 1 + t * t * (-2.5F + 1.5F * t);
		w[2] = t * (0.5F + t * (2 - 1.5F * t));
		w[3] = t * t * (-0.5F + 0.5F * t);
	}

	private void carryDust(float dt) {
		for (int i = 0; i < DUST; i++) {
			float x = Math.clamp(dustX[i] * W - 0.5F, 0, W - 1.001F), y = Math.clamp(dustY[i] * H - 0.5F, 0, H - 1.001F);
			dustU[i] = sample(u, x, y) / W;
			dustV[i] = sample(v, x, y) / H + 0.006F;
			dustX[i] += dustU[i] * dt;
			dustY[i] += dustV[i] * dt;
			dustLife[i] -= dt;
			if (dustLife[i] < 0 || dustX[i] < 0 || dustX[i] > 1 || dustY[i] < 0 || dustY[i] > 1) speck(i);
		}
	}

	private void speck(int i) {
		dustX[i] = random.nextFloat();
		dustY[i] = random.nextFloat();
		dustU[i] = dustV[i] = 0;
		dustLife[i] = 4 + 10 * random.nextFloat();
	}

	/** The light of a cell as a color; the square root keeps the dark end smooth in 8 bits, up to a brightness of 4. */
	int pixel(int x, int y) {
		int at = (y * LIGHT_W + x) * 3, color = 0xff;
		for (int c = 0; c < 3; c++) color = color << 8 | Math.min(255, (int) (Math.sqrt(light[at + c]) * 127.5 + 0.5));
		return color;
	}
}
