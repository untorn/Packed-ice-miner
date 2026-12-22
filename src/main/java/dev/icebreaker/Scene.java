package dev.icebreaker;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.icebreaker.mixin.MouseHandlerAccessor;
import java.time.LocalTime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

/** The living background behind the home page and Minecraft's menus: a field of ice columns that moves with the {@link Waves}. */
final class Scene {
	private static final Identifier WAVES = Identifier.fromNamespaceAndPath("packed-ice-miner", "scene_waves");
	private static final Waves waves = new Waves(System.nanoTime());
	private static final NativeImage IMAGE = new NativeImage(Waves.W, Waves.H + 1, true);
	private static TextureResources texture;
	private static long frame;
	/** Seconds the background was on screen, from another point each start of the game. */
	private static float clock = (float) (Math.random() * 1500), due;
	private static float lookX, lookY, lastX, lastY;
	private static boolean pressed;

	private Scene() {
	}

	/** Draws the background over the whole screen, sharp or blurred, and blurs it by {@code blur} for glass panels. */
	static void draw(GuiGraphicsExtractor g, float mouseX, float mouseY, float blur, boolean soft) {
		Minecraft minecraft = Minecraft.getInstance();
		float x = Math.clamp(mouseX / g.guiWidth(), 0, 1), y = Math.clamp(mouseY / g.guiHeight(), 0, 1);
		if (texture == null) {
			// The row under the waves holds the colors.
			texture = TextureResources.from2dImage(() -> "Ice Miner background", IMAGE);
			minecraft.getTextureManager().registerProvider(WAVES, new ExternalTextureProvider(texture));
			lastX = x;
			lastY = y;
		}
		long now = System.nanoTime();
		float dt = Math.min(0.05F, (now - frame) * 1E-9F), follow = 1 - (float) Math.exp(-dt * 6);
		frame = now;
		clock += dt;
		due += dt * 60;
		if (due >= 1) {
			MouseButtonInfo button = ((MouseHandlerAccessor) minecraft.mouseHandler).packedIceMiner$button();
			move(x, y, button != null && button.isLeftMouse(), button != null && button.isRightMouse());
			upload();
		}
		lookX += (x * 2 - 1 - lookX) * follow;
		lookY += (1 - y * 2 - lookY) * follow;
		MenuDraw.scene(g, WAVES, clock, lookX, lookY, blur, soft);
	}

	/** Lets the mouse press waves into the ice: moving it leaves a wake, a click sends out a ring, the right button holds a pit open. */
	private static void move(float x, float y, boolean left, boolean right) {
		float moved = (float) Math.hypot((x - lastX) * Waves.W, (y - lastY) * Waves.H);
		int parts = Math.clamp((int) (moved / 3) + 1, 1, 24);
		if (moved > 0.1F) for (int i = 1; i <= parts; i++) {
			float at = i / (float) parts, push = Math.min(1, moved / parts);
			waves.push(lastX + (x - lastX) * at, lastY + (y - lastY) * at, 5, -0.05F * push, 0.07F * push);
		}
		if (left && !pressed) waves.push(x, y, 5, 0.75F, 1.1F);
		pressed = left;
		lastX = x;
		lastY = y;
		for (; due >= 1; due--) {
			if (right) waves.push(x, y, 9, -0.05F, 0.03F);
			waves.step();
		}
	}

	private static void upload() {
		LocalTime time = LocalTime.now();
		float hour = time.getHour() + time.getMinute() / 60F;
		for (int i = 0; i < 3; i++) IMAGE.setPixel(i, Waves.H, Waves.color(hour, i));
		for (int j = 0; j < Waves.H; j++) for (int i = 0; i < Waves.W; i++) IMAGE.setPixel(i, j, waves.pixel(i, j));
		IMAGE.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), texture.texture());
	}
}
