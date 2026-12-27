package dev.icebreaker;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.icebreaker.mixin.GameRendererAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

final class IceUi {
	static final int ACCENT = 0xFFC8A9FF;
	static final int PEACH = 0xFFFFB993;
	static final String[] THEMES = {"Default", "Blue", "Red", "Violet", "Toxis", "White", "Turquoise", "Purple", "Gingerbread", "Evergreen", "Candy Cane", "Frost"};
	static final int[] ACCENTS = {0xBE64E1, 0x5CA0F5, 16747403, 10521599, 9961355, 14671839, 0x60FFC6, 0xD844EA, -1005227, -12594580, -33393, -7350017};
	static final int[] BACKS = {-16119286, 0x141720, -1726280692, -1726672860, -1726996979, -1728053248, -1726797010, -1725690581, -11916779, -15912416, -11400168, -15784126};
	static final int MUTED = -7698791;

	/** Theme drawn right now while one theme wipes over another, or -1 for the chosen one. */
	static int shown = -1;

	private IceUi() {
	}

	/** Whether the iOS look is on instead of the classic one. */
	static boolean ios() {
		return Config.instance.iosLook;
	}

	static int windowRadius() {
		return ios() ? 30 : 12;
	}

	static int cardRadius() {
		return ios() ? 18 : 12;
	}

	static int theme() {
		return shown >= 0 ? shown : Math.clamp(Config.instance.menuTheme, 0, THEMES.length - 1);
	}

	static int accent() {
		return ACCENTS[theme()] | 0xff000000;
	}

	static int background() {
		return BACKS[theme()] | 0xff000000;
	}

	static float transition(float phase) {
		return 1 - (float) Math.pow(1 - Math.clamp(phase, 0, 1), 4);
	}

	static float reveal(float elapsed, int index) {
		return 1 - (float) Math.pow(1 - Math.clamp((elapsed - index * 0.018F) / 0.38F, 0, 1), 5);
	}

	static int fade(int color, float opacity) {
		return color & 0xffffff | Math.round((color >>> 24) * opacity) << 24;
	}

	private static final Matrix4f WORLD = new Matrix4f();
	private static GuiGraphicsExtractor projected;

	/** Where a point of the world is on the screen, or null behind the camera. */
	static float[] onScreen(GuiGraphicsExtractor g, Vec3 point) {
		var renderer = Minecraft.getInstance().gameRenderer;
		if (projected != g) {
			projected = g;
			// The HUD comes before the world is drawn, so this puts the view together like the game does, view bobbing included.
			var state = renderer.getGameRenderState();
			var camera = state.levelRenderState.cameraRenderState;
			var hooks = (GameRendererAccessor) renderer;
			PoseStack bob = new PoseStack();
			hooks.packedIceMiner$bobHurt(camera, bob);
			if (state.optionsRenderState.bobView) hooks.packedIceMiner$bobView(camera, bob);
			camera.projectionMatrix.mul(bob.last().pose(), WORLD).mul(camera.viewRotationMatrix);
		}
		Vec3 way = point.subtract(renderer.getMainCamera().position());
		Vector4f at = WORLD.transform(new Vector4f(way.toVector3f(), 1));
		if (at.w <= 0.1) return null;
		return new float[] {(1 + at.x / at.w) / 2 * g.guiWidth(), (1 - at.y / at.w) / 2 * g.guiHeight()};
	}

	static void panel(GuiGraphicsExtractor g, float x, float y, float w, float h, int color, int edge, float opacity) {
		float r = Math.min(cardRadius(), h / 2);
		MenuDraw.shadow(g, x, y, w, h, r, 10, fade(0x26000000, opacity));
		MenuDraw.shape(g, x, y, w, h, r, false, fade(color, opacity));
		MenuDraw.shape(g, x, y, w, h, r, true, fade(edge, opacity));
	}

	/** Rounded app-style icon with a glyph of the icon font. */
	static void appIcon(GuiGraphicsExtractor g, String icon, int color, float x, float y, float size, float opacity) {
		int top = fade(ARGB.srgbLerp(0.22F, color | 0xff000000, -1), opacity), bottom = fade(color | 0xff000000, opacity);
		new MenuDraw.Batch(g).gradient(x, y, size, size, size * 0.28F, top, top, bottom, bottom).draw(g);
		if (icon == null) return;
		float glyph = size * 0.58F;
		MenuDraw.ICON.draw(g, icon, x + (size - MenuDraw.ICON.width(icon, glyph)) / 2, y + (size - glyph) / 2, glyph, fade(-1, opacity));
	}

	static void logo(GuiGraphicsExtractor g, float x, float y, float size, float opacity) {
		MenuDraw.image(g, "icebreaker", x, y, size, fade(-1, opacity));
	}
}
