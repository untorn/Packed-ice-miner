package dev.icebreaker;

import static dev.icebreaker.IceUi.fade;

import dev.icebreaker.MenuDraw.Batch;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;

/** Snow, lights and decorations for the four holiday themes, in menu units with the window at 0, 0. */
final class Holiday {
	private static final float W = 800, H = 504;
	private static final int SNOW = -722690, SNOW_SHADE = -5653288, GOLD = -14006, RED = -2084022, ICE = -853761;
	/** Per theme: wash top, wash bottom, accent, rail, and two aurora colors. */
	private static final int[][] PALETTES = {
		{-7711183, -11916779, -1005227, -11390950, -19605, -8016},
		{-14721481, -15912416, -12594580, -15121109, -13311078, -13912375},
		{-6675917, -11400168, -33393, -10611166, -25424, -6934},
		{-13935478, -15784126, -7350017, -14730147, -8396545, -4740865}
	};
	private static final int[] BULBS = {-46502, -11804550, -13486, -10504961};
	private static final int[] DROPS = {RED, -12601247, GOLD};
	/** x, fall speed, size, phase and sway speed. */
	private static final float[][] FLAKES = new float[70][], BIG_FLAKES = new float[9][];

	static {
		Random random = new Random(1225);
		for (int i = 0; i < FLAKES.length; i++) {
			FLAKES[i] = new float[] {random.nextFloat(), 0.035F + 0.06F * random.nextFloat(),
				0.7F + 1.8F * random.nextFloat() * random.nextFloat(), random.nextFloat(), 0.4F + random.nextFloat()};
		}
		for (int i = 0; i < BIG_FLAKES.length; i++) {
			BIG_FLAKES[i] = new float[] {random.nextFloat(), 0.018F + 0.02F * random.nextFloat(),
				5 + 5 * random.nextFloat(), random.nextFloat(), 0.2F + 0.3F * random.nextFloat()};
		}
	}

	private Holiday() {
	}

	static boolean active() {
		return IceUi.theme() >= 8 && Config.instance.menuSnow;
	}

	private static int[] palette() {
		return PALETTES[IceUi.theme() - 8];
	}

	private static boolean gingerbread() {
		return IceUi.theme() == 8;
	}

	static int rail() {
		return palette()[3];
	}

	private static int mix(int a, int b, float t) {
		return ARGB.srgbLerp(t, a, b);
	}

	private static float time() {
		return System.nanoTime() % 3600000000000L / 1E9F;
	}

	private static float sin(double angle) {
		return (float) Math.sin(angle);
	}

	private static float cos(double angle) {
		return (float) Math.cos(angle);
	}

	private static void dot(Batch b, float x, float y, float r, int color) {
		b.rect(x - r, y - r, r * 2, r * 2, color, r);
	}

	/** Snow over the whole screen, behind the menu. */
	static void background(GuiGraphicsExtractor g, float w, float h, float a) {
		MenuDraw.glass(g, -4, -4, w + 8, h + 8, 0, 0, 0.5F * a);
		Batch b = new Batch(g);
		int top = fade(-16116696, 0.5F * a), bottom = fade(-16378868, 0.55F * a);
		b.gradient(0, 0, w, h, 0, top, top, bottom, bottom);
		float t = time(), unit = h / 540;
		for (float[] f : BIG_FLAKES) {
			snowflake(b, f[0] * w + sin(t * f[4] + f[3] * 20) * 14 * unit, ((t * f[1] + f[3]) % 1.15F - 0.07F) * h, f[2] * unit, t * 0.3F + f[3] * 6, 0.32F * a);
		}
		for (float[] f : FLAKES) {
			dot(b, f[0] * w + sin(t * f[4] + f[3] * 20) * 9 * unit, ((t * f[1] + f[3]) % 1.08F - 0.04F) * h, f[2] * 0.8F * unit,
				fade(ICE, (0.45F + 0.25F * (f[2] - 0.7F)) * a));
		}
		b.draw(g);
	}

	private static void snowflake(Batch b, float cx, float cy, float r, float turn, float a) {
		int color = fade(-1379073, a);
		float d = Math.max(0.4F, r * 0.08F);
		for (int arm = 0; arm < 6; arm++) {
			double angle = turn + arm * Math.PI / 3;
			for (int k = 1; k <= 3; k++) dot(b, cx + cos(angle) * r * k / 3, cy + sin(angle) * r * k / 3, d, color);
			for (int side = -1; side <= 1; side += 2) {
				dot(b, cx + cos(angle) * r * 0.55F + cos(angle + side * 0.7) * r * 0.16F, cy + sin(angle) * r * 0.55F + sin(angle + side * 0.7) * r * 0.16F, d * 0.9F, color);
			}
		}
		dot(b, cx, cy, d * 2, color);
	}

	/** Color, light and aurora over the empty window. */
	static void wash(GuiGraphicsExtractor g, float a) {
		int[] p = palette();
		new Batch(g).gradient(0, 0, W, H, IceUi.windowRadius(), fade(mix(p[0], -1, 0.06F), 0.52F * a), fade(mix(p[0], p[1], 0.35F), 0.52F * a),
			fade(mix(p[1], 0xff000000, 0.12F), 0.58F * a), fade(mix(p[0], p[1], 0.65F), 0.56F * a)).draw(g);
		if (gingerbread()) MenuDraw.cookie(g, 0, 0, W, H, IceUi.windowRadius(), fade(-1, 0.4F * a));
		Batch b = new Batch(g);
		int glow = fade(mix(p[2], -1, 0.4F), 0.1F * a), clear = glow & 0xffffff;
		inWindow(b, 0, 0, W / 2, 90, clear, glow, clear, clear);
		inWindow(b, W / 2, 0, W / 2, 90, glow, clear, clear, clear);
		int sheen = fade(-1, 0.035F * a);
		inWindow(b, W * 0.3F, 0, W * 0.25F, H, 0xffffff, sheen, 0xffffff, 0xffffff);
		int warm = fade(-15254, 0.16F * a);
		inWindow(b, 0, 0, W, 46, warm, warm, warm & 0xffffff, warm & 0xffffff);
		int dark = fade(-15464446, 0.32F * a), light = dark & 0xffffff;
		inWindow(b, 0, H - 26, W, 26, light, light, dark, dark);
		inWindow(b, 0, 0, 26, H, dark, light, light, dark);
		inWindow(b, W - 26, 0, 26, H, light, dark, dark, light);
		float shift = 0.5F + 0.5F * sin(time() * 0.35F);
		int one = fade(p[4], 0.13F * a), two = fade(p[5], 0.11F * a);
		int left = mix(one, two, shift), right = mix(two, one, shift);
		inWindow(b, 0, 0, W, H * 0.42F, left, right, right & 0xffffff, left & 0xffffff);
		int berry = fade(RED, 0.24F * a), none = berry & 0xffffff;
		inWindow(b, 0, H * 0.55F, W * 0.35F, H * 0.45F, none, none, none, berry);
		inWindow(b, W * 0.65F, H * 0.55F, W * 0.35F, H * 0.45F, none, none, berry, none);
		b.draw(g);
	}

	private static void inWindow(Batch b, float x, float y, float w, float h, int topLeft, int topRight, int bottomRight, int bottomLeft) {
		b.part(x, y, w, h, 0, 0, W, H, IceUi.windowRadius(), 0, topLeft, topRight, bottomRight, bottomLeft);
	}

	static void card(GuiGraphicsExtractor g, float x, float y, float w, float h, float R, float a) {
		int[] p = palette();
		int top = fade(mix(mix(p[0], p[1], Math.clamp(y / H, 0, 1)), -1, 0.07F), 0.72F * a);
		int bottom = fade(mix(mix(p[0], p[1], Math.clamp((y + h) / H, 0, 1)), 0xff000000, 0.1F), 0.75F * a);
		new Batch(g).gradient(x, y, w, h, R, top, top, bottom, bottom).draw(g);
		if (gingerbread()) MenuDraw.cookie(g, x, y, w, h, R, fade(-1, 0.34F * a));
		Batch b = new Batch(g);
		b.rect(x + R, y, w - 2 * R, 1, fade(-1, 0.12F * a), 0);
		if (h > 120) {
			frostSmall(b, x, y, 1, x, y, w, h, R, a);
			frostSmall(b, x + w, y, -1, x, y, w, h, R, a);
		}
		b.rect(x, y, w, h, fade(-1, 0.04F * a), R);
		b.draw(g);
	}

	private static void frostSmall(Batch b, float cx, float cy, int dx, float x, float y, float w, float h, float R, float a) {
		int strong = fade(-1510145, 0.24F * a), none = strong & 0xffffff;
		b.part(dx > 0 ? cx : cx - 30, cy, 30, 30, x, y, w, h, R, 0, dx > 0 ? strong : none, dx > 0 ? none : strong, none, none);
		for (int i = 0; i < 4; i++) dot(b, cx + dx * (3 + i * 4.5F), cy + 2 + i % 2 * 2.5F, (0.9F + i % 3 * 0.4F) / 2, fade(-1, 0.55F * a));
		snowflake(b, cx + dx * 9, cy + 9, 3.2F, 0, 0.35F * a);
	}

	/** Everything hung on the window; the snow on top runs to {@code ledge} so it joins the settings panel. */
	static void decorations(GuiGraphicsExtractor g, float ledge, float a) {
		float t = time();
		Batch b = new Batch(g);
		frost(b, 0, 6, 1, 1, a);
		frost(b, W, 6, -1, 1, a);
		frost(b, 0, H, 1, -1, a);
		frost(b, W, H, -1, -1, a);
		b.rect(W * 0.52F - 0.6F, 2, 1.2F, 9, fade(-3657665, a), 0);
		b.draw(g);
		MenuDraw.image(g, "wreath", W * 0.52F - 15 + sin(t * 1.1F) * 1.2F, 8, 30, 33, fade(-1, a));
		b = new Batch(g);
		for (int i = 0; i < 34; i++) {
			float[] f = FLAKES[i];
			dot(b, f[0] * W + sin(t * f[4] + f[3] * 20) * 6, (t * f[1] * 0.7F + f[3]) % 1 * H, (0.9F + f[2] * 0.5F) / 2, fade(-1, 0.32F * a));
		}
		lights(b, t, a);
		border(b, 0, W, H, a);
		ledge(b, ledge, t, a);
		b.draw(g);
		MenuDraw.image(g, "canes", W - 50.7F, -36.8F, 46, 46, fade(-1, a));
		b = new Batch(g);
		b.rect(W - 39.8F, -6.5F, 19.6F, 11.2F, fade(SNOW_SHADE, a), 5.6F);
		b.rect(W - 39.8F, -7.7F, 19.6F, 11.2F, fade(SNOW, a), 5.6F);
		bauble(b, W - 62, -9, 4.6F, a);
		for (int i = 0; i < 14; i++) {
			float x = 10 + (W - 20) * (i * 0.618034F % 1);
			float shine = a * Math.max(0, sin(t * 1.7F + i * 2.3F));
			if (shine <= 0.02F) continue;
			float y = -drift(x, W) * 1.1F, s = 2.6F * shine;
			b.rect(x - s, y - 0.25F, s * 2, 0.5F, fade(-1, shine), 0);
			b.rect(x - 0.25F, y - s, 0.5F, s * 2, fade(-1, shine), 0);
			b.glow(x - 0.5F, y - 0.5F, 1, 1, fade(-2232577, 0.6F * shine), 0.5F, 3);
		}
		int pale = fade(-1641729, 0.1F * a);
		inWindow(b, 0, H - 18, W, 18, pale & 0xffffff, pale & 0xffffff, pale, pale);
		for (int i = 0; i < 9; i++) snowflake(b, W * (0.08F + 0.105F * i), H - 4 - i % 3 * 3, 1.8F + i % 2, i * 0.5F, 0.3F * a);
		holly(b, W - 78, -4, a);
		b.draw(g);
		MenuDraw.image(g, "presents", -29.4F, H - 49.2F, 70, 60, fade(-1, a));
		MenuDraw.image(g, "canes", ledge - 22, H - 44, 56, 56, fade(-1, a));
	}

	static void border(GuiGraphicsExtractor g, float x, float w, float h, float a) {
		Batch b = new Batch(g);
		border(b, x, w, h, a);
		b.draw(g);
	}

	static void ledge(GuiGraphicsExtractor g, float w, float a) {
		Batch b = new Batch(g);
		ledge(b, w, time(), a);
		b.draw(g);
	}

	private static int borderColor() {
		int[] colors = {palette()[2], GOLD, RED, palette()[2]};
		float at = time() * 0.08F % 1 * 3;
		return mix(colors[(int) at], colors[(int) at + 1], at % 1);
	}

	/** Gingerbread gets piped icing with candy, the others a line that changes color. */
	private static void border(Batch b, float x, float w, float h, float a) {
		if (!gingerbread()) {
			b.outline(x, 0, w, h, fade(borderColor(), 0.55F * a), IceUi.windowRadius());
			return;
		}
		int R = IceUi.windowRadius();
		float left = x + 4, right = x + w - 4, bottom = h - 4, gap = 1.9F;
		int bottomDots = (int) ((right - left - 2 * R) / gap), sideDots = (int) ((bottom - 4 - 2 * R) / gap), cornerDots = IceUi.ios() ? 21 : 11;
		int total = bottomDots + 2 * sideDots + 2 * cornerDots;
		for (int pass = 0; pass < 2; pass++) {
			for (int i = 0; i < total; i += pass == 0 ? 1 : 23) {
				float wave = sin(i * 1.3F) * 1.3F, px, py;
				if (i < bottomDots) {
					px = left + R + i * gap;
					py = bottom - wave;
				} else if (i < bottomDots + 2 * sideDots) {
					int k = i - bottomDots;
					px = k < sideDots ? right - wave : left + wave;
					py = 4 + R + k % sideDots * gap;
				} else {
					int k = i - bottomDots - 2 * sideDots;
					double angle = Math.PI / 2 * (1 + (k < cornerDots ? 1 : -1) * (k % cornerDots / (cornerDots - 1.0)));
					px = (k < cornerDots ? left + R : right - R) + cos(angle) * R;
					py = bottom - R + sin(angle) * R;
				}
				if (pass == 0) {
					dot(b, px + 0.4F, py + 0.6F, 1.25F, fade(-7706032, 0.5F * a));
					dot(b, px, py, 1.25F, fade(-264724, 0.95F * a));
				} else {
					dot(b, px, py + 0.8F, 2.3F, fade(-12968434, 0.4F * a));
					dot(b, px, py, 2.3F, fade(DROPS[i / 23 % 3], a));
					b.rect(px - 1.27F, py - 1.38F, 1.38F, 1.04F, fade(-1, 0.6F * a), 0.5F);
				}
			}
		}
	}

	/** Height of the snow pile on top of the window. */
	private static float drift(float x, float w) {
		float corner = Math.max(0, 1 - Math.min(x, w - x) / 70);
		return 5.2F + 1.8F * sin(x * 0.045F) + 1.1F * sin(x * 0.11F + 1.3F) + 0.6F * sin(x * 0.23F + 2.1F) + 6 * corner * corner;
	}

	private static void ledge(Batch b, float w, float t, float a) {
		snow(b, w, 1, 0, fade(mix(borderColor(), 0xff000000, 0.15F), 0.75F * a));
		snow(b, w, 0, 1.4F, fade(SNOW_SHADE, a));
		snow(b, w, 0, 0, fade(SNOW, a));
		for (float x = 4; x <= w - 4; x += 4.4F) {
			float r = drift(x, w) * 0.55F;
			b.rect(x - r, -drift(x, w) * 1.2F, r * 2, r * 0.6F, fade(-1, 0.55F * a), r * 0.3F);
		}
	}

	private static void snow(Batch b, float w, float grow, float dy, int color) {
		for (float x = -1; x <= w + 1; x += 3.6F) dot(b, x, dy - drift(x, w) * 0.35F, drift(x, w) + grow, color);
		b.rect(-1 - grow, -2 - grow + dy, w + 2 + grow * 2, 5.6F + grow * 2, color, 2.8F + grow);
		float[] drips = {0.17F, 0.31F, 0.55F, 0.69F, 0.86F};
		for (int i = 0; i < drips.length; i++) {
			float width = 3.8F + grow * 2;
			b.rect(w * drips[i] - width / 2, dy, width, 6.5F + 2 * (i % 2) + grow, color, width / 2);
		}
	}

	private static void bauble(Batch b, float x, float y, float r, float a) {
		b.glow(x - r, y - r, r * 2, r * 2, fade(RED, 0.3F * a), r, 4);
		b.rect(x - 1.3F, y - r - 1.3F, 2.6F, 1.8F, fade(GOLD, a), 0.5F);
		dot(b, x, y, r, fade(-2742210, a));
		b.rect(x - r, y + r * 0.1F, r * 2, r * 0.9F, fade(-6417368, 0.5F * a), r * 0.45F);
		b.rect(x - r * 0.55F, y - r * 0.6F, r * 0.55F, r * 0.45F, fade(-1, 0.75F * a), r * 0.22F);
		b.rect(x - r * 1.4F, y + r * 0.5F, r * 2.8F, r, fade(SNOW, a), r * 0.5F);
	}

	/** A string of bulbs that light up one after another. */
	private static void lights(Batch b, float t, float a) {
		int swags = 13;
		float seg = (W - 32) / swags;
		for (int i = 0; i < swags * 16; i++) {
			float y = 3.5F + sin(Math.PI * (i % 16) / 16) * 6, next = 3.5F + sin(Math.PI * (i % 16 + 1) / 16) * 6;
			b.rect(16 + seg * i / 16, Math.min(y, next), seg / 16 + 0.4F, Math.abs(next - y) + 0.9F, fade(-14931426, 0.95F * a), 0.4F);
		}
		float[] spots = {0.22F, 0.5F, 0.78F};
		for (int n = 0; n < swags * 3; n++) {
			float x = 16 + seg * (n / 3 + spots[n % 3]), y = 3.5F + sin(Math.PI * spots[n % 3]) * 6;
			int color = BULBS[n % BULBS.length];
			float lit = 0.62F + 0.38F * (0.5F + 0.5F * sin(t * 2.6F - n * 0.55F)) * (0.85F + 0.15F * sin(t * 7 + n * 2.1F));
			b.glow(x - 2.1F, y + 2, 4.2F, 6, fade(color, 0.6F * a * lit), 2.1F, 11);
			b.rect(x - 1.5F, y + 0.2F, 3, 2.4F, fade(-12694976, a), 0.6F);
			b.rect(x - 2.1F, y + 2, 4.2F, 6, fade(mix(color, 0xff000000, 0.35F * (1 - lit)), a), 2.1F);
			b.rect(x - 1.05F, y + 3.8F, 2.1F, 3, fade(mix(color, -1, 0.55F), a * lit), 1.05F);
			b.rect(x - 1.26F, y + 3.1F, 0.9F, 1.6F, fade(-1, 0.75F * a), 0.45F);
		}
	}

	private static void holly(Batch b, float x, float y, float a) {
		b.rect(x - 10, y - 2.5F, 12, 5.5F, fade(-13657524, a), 2.75F);
		b.rect(x + 1, y - 6, 5.5F, 12, fade(-12537764, a), 2.75F);
		b.rect(x - 9, y - 0.5F, 10, 0.8F, fade(-14849229, a), 0.4F);
		b.rect(x - 2.6F, y + 1, 5, 5, fade(-1559734, a), 2.5F);
		b.rect(x + 1.8F, y + 2.8F, 5, 5, fade(-1559734, a), 2.5F);
		b.rect(x - 0.2F, y + 5.6F, 4.4F, 4.4F, fade(-3923400, a), 2.2F);
		b.rect(x - 1.6F, y + 1.8F, 1.5F, 1.5F, fade(-1, 0.6F * a), 0.75F);
	}

	/** Ice growing out of a window corner; dx and dy point into the window. */
	private static void frost(Batch b, float cx, float cy, int dx, int dy, float a) {
		int strong = fade(-1510145, 0.38F * a), none = strong & 0xffffff;
		inWindow(b, dx > 0 ? cx : cx - 62, dy > 0 ? cy : cy - 62, 62, 62, dx > 0 && dy > 0 ? strong : none,
			dx < 0 && dy > 0 ? strong : none, dx < 0 && dy < 0 ? strong : none, dx > 0 && dy < 0 ? strong : none);
		float[][] spikes = {{0.12F, 30}, {0.42F, 38}, {0.78F, 26}, {1.15F, 34}, {1.45F, 22}};
		for (float[] spike : spikes) {
			float ux = cos(spike[0]) * dx, uy = sin(spike[0]) * dy;
			for (int k = 0; k < 9; k++) {
				float q = k / 8F, d = 1 - 0.55F * q, shown = a * (1 - 0.7F * q);
				float px = cx + ux * spike[1] * q + dx * 2, py = cy + uy * spike[1] * q + dy * 2;
				dot(b, px, py, d, fade(ICE, 0.9F * shown));
				if (k != 3 && k != 6) continue;
				for (int side = -4; side <= 4; side += 8) {
					float bx = -uy * side * dx * dy * (1 - q), by = ux * side * dx * dy * (1 - q);
					dot(b, px + bx, py + by, d * 0.7F, fade(ICE, 0.75F * shown));
					dot(b, px + bx / 2, py + by / 2, d * 0.7F, fade(ICE, 0.8F * shown));
				}
			}
		}
		snowflake(b, cx + dx * 12, cy + dy * 12, 5, 0.3F, 0.85F * a);
		snowflake(b, cx + dx * 28, cy + dy * 8, 3, 1.1F, 0.7F * a);
	}

	/** A Santa hat on a switch that is on. */
	static void hat(GuiGraphicsExtractor g, float x, float y, float on, float opacity) {
		float a = opacity * on * on * (3 - 2 * on);
		float lean = 1 - 2 * on, cx = x + 7, top = y - 3.9F, tip = cx - lean * 8.2F;
		new Batch(g).rect(cx - 6, top, 12, 6.5F, fade(-2608577, a), 5.6F)
			.rect(cx - 6, top + 2.7F, 12, 3.1F, fade(-5234129, 0.6F * a), 0)
			.rect(Math.min(cx, tip) - 0.7F, top + 0.4F, Math.abs(cx - tip) + 1.3F, 3.2F, fade(-2608577, a), 1.6F)
			.rect(cx - 7.3F, top + 4.8F, 14.6F, 2.8F, fade(-592134, a), 1.4F)
			.rect(tip - 1.7F, top - 0.2F, 3.4F, 3.4F, fade(-1, a), 1.7F).draw(g);
	}

	static void candyBar(GuiGraphicsExtractor g, float x, float y, float w, float h, float a) {
		Batch b = new Batch(g).rect(x, y, w, h, fade(-592134, a), w / 2);
		for (float s = y + w * 0.4F; s < y + h - w * 0.6F; s += w * 3.2F) {
			b.rect(x, s, w, Math.min(w * 1.6F, y + h - w * 0.5F - s), fade(-2086852, a), w * 0.3F);
		}
		b.draw(g);
	}

	/** The glowing line that wipes from one theme to the next. */
	static void wipeLine(GuiGraphicsExtractor g, float x, float progress, float a) {
		float t = time();
		a *= Math.clamp(progress / 0.1F, 0, 1) * (1 - Math.clamp((progress - 0.74F) / 0.14F, 0, 1));
		Batch b = new Batch(g);
		for (float y = 0; y < H; y += 2) {
			float sx = x + sin(y * 0.06F + t * 3) * 1.8F + sin(y * 0.022F - t * 2) * 1.2F;
			float shown = a * (0.35F + 0.65F * Math.min(1, Math.min(y, H - y) / 24));
			b.rect(sx - 5, y, 10, 2.4F, fade(GOLD, 0.07F * shown), 0);
			b.rect(sx - 2.2F, y, 4.4F, 2.4F, fade(GOLD, 0.2F * shown), 0);
			b.rect(sx - 0.6F, y, 1.2F, 2.4F, fade(-7258, 0.95F * shown), 0);
		}
		b.draw(g);
	}
}
