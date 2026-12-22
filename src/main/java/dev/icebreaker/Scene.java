package dev.icebreaker;

import com.mojang.blaze3d.platform.NativeImage;
import dev.icebreaker.mixin.MouseHandlerAccessor;
import java.time.LocalTime;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** The living background behind the home page and Minecraft's menus: a {@link Fluid} that runs beside the game while a menu shows it. */
final class Scene {
	private static final Identifier LIGHT = Identifier.fromNamespaceAndPath("packed-ice-miner", "scene_light");
	private static final long START = System.nanoTime();
	private static final Fluid FLUID = new Fluid(START);
	private static DynamicTexture texture;
	private static CompletableFuture<Void> step;
	private static long frame, stepped;
	private static float lookX, lookY, lastX, lastY;
	private static boolean pressed;
	/** The specks as of the last finished step: x, y, speed x, speed y, life. */
	private static float[][] dust;

	private Scene() {
	}

	/** Draws the background over the whole screen, sharp or blurred, and blurs it by {@code blur} for glass panels. */
	static void draw(GuiGraphics g, float mouseX, float mouseY, float blur, boolean soft) {
		Minecraft minecraft = Minecraft.getInstance();
		if (texture == null) {
			texture = new DynamicTexture(() -> "Ice Miner background", new NativeImage(Fluid.LIGHT_W, Fluid.LIGHT_H, true));
			minecraft.getTextureManager().register(LIGHT, texture);
		}
		float x = Mth.clamp(mouseX / g.guiWidth(), 0, 1), y = Mth.clamp(mouseY / g.guiHeight(), 0, 1);
		MouseButtonInfo button = ((MouseHandlerAccessor) minecraft.mouseHandler).packedIceMiner$button();
		advance(x, y, button != null && button.button() == 0, button != null && button.button() == 1);
		long now = System.nanoTime();
		float follow = 1 - (float) Math.exp(-Math.min(0.1F, (now - frame) * 1E-9F) * 6);
		frame = now;
		lookX += (x * 2 - 1 - lookX) * follow;
		lookY += (1 - y * 2 - lookY) * follow;
		// The clock only makes the stars twinkle; it starts over every hour to stay precise in the shader.
		MenuDraw.scene(g, LIGHT, (now - START) * 1E-9F % 3600, lookX, lookY, blur, soft);
		if (!soft && dust != null) dust(g, (now - stepped) * 1E-9F);
	}

	/** Shows the step that finished and starts the next one, at most 60 times a second. */
	private static void advance(float x, float y, boolean left, boolean right) {
		long now = System.nanoTime();
		if (step != null && (!step.isDone() || now - stepped < 16_000_000)) return;
		if (step != null) {
			texture.upload();
			dust = new float[][] {FLUID.dustX.clone(), FLUID.dustY.clone(), FLUID.dustU.clone(), FLUID.dustV.clone(), FLUID.dustLife.clone()};
		}
		boolean first = step == null, burst = left && !pressed;
		float dt = Math.min(0.033F, (now - stepped) * 1E-9F), fromX = first ? x : lastX, fromY = first ? y : lastY;
		LocalTime time = LocalTime.now();
		float hour = time.getHour() + time.getMinute() / 60F;
		NativeImage image = texture.getPixels();
		pressed = left;
		lastX = x;
		lastY = y;
		stepped = now;
		step = CompletableFuture.runAsync(() -> {
			// Some seconds ahead, so the first menu doesn't open on an empty sky.
			if (first) for (int i = 0; i < 300; i++) FLUID.step(0.033F, hour);
			FLUID.stir(fromX, fromY, x, y, dt, hour);
			if (burst) FLUID.burst(x, y, hour);
			if (right) FLUID.whirl(x, y, dt);
			FLUID.step(dt, hour);
			for (int j = 0; j < Fluid.LIGHT_H; j++) for (int i = 0; i < Fluid.LIGHT_W; i++) image.setPixel(i, j, FLUID.pixel(i, j));
		});
	}

	/** Specks of ice in the flow, brighter the faster they are carried. */
	private static void dust(GuiGraphics g, float since) {
		MenuDraw.Batch batch = new MenuDraw.Batch(g);
		for (int i = 0; i < Fluid.DUST; i++) {
			float speed = (float) Math.sqrt(dust[2][i] * dust[2][i] + dust[3][i] * dust[3][i]);
			float glow = Math.min(1, dust[4][i]) * Math.min(1, 0.12F + 0.05F * (i % 5) + speed * 2.2F), size = 0.7F + 0.28F * (i % 4);
			float x = (dust[0][i] + dust[2][i] * since) * g.guiWidth(), y = (dust[1][i] + dust[3][i] * since) * g.guiHeight();
			batch.rect(x - size / 2, y - size / 2, size, size, Math.round(230 * glow) << 24 | 0xe6f4ff, size / 2);
		}
		batch.draw(g);
	}
}
