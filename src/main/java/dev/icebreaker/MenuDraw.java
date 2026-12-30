package dev.icebreaker;

import com.google.gson.Gson;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

public final class MenuDraw {
	private static final GuiPipeline FONT = pipeline("menu_font");
	static final GuiPipeline AVATAR = pipeline("menu_avatar");
	private static final GuiPipeline SHAPE = pipeline("menu_shape");
	private static final GuiPipeline TEXTURED = gui(builder("menu_texture", "menu_shape").withShaderDefine("TEXTURED"));
	private static final GuiPipeline GLASS = pipeline("menu_glass");
	private static final GuiPipeline TRIANGLES = pipeline("menu_triangles");
	private static final GuiPipeline BACKDROP = pipeline("menu_backdrop");
	private static final RenderPipeline SCENE = blurPipeline("menu_scene", "menu_scene").build();
	private static final RenderPipeline BLUR_DOWN = blurPipeline("menu_blur_down", "menu_blur").build();
	private static final RenderPipeline BLUR_UP = blurPipeline("menu_blur_up", "menu_blur").withShaderDefine("UP").build();
	private static final TextureTarget[] DOWN = new TextureTarget[6], UP = new TextureTarget[6];
	private static TextureTarget blurred, scene;
	private static float blurStrength;
	static final Face MEDIUM = new Face("inter_medium");
	static final Face BOLD = new Face("inter_semibold");
	static final Face ICON = new Face("menu_icons");
	private static final Identifier MASK = asset("icebreaker");

	private static GuiPipeline pipeline(String name) {
		return gui(builder(name, name));
	}

	private static GuiPipeline gui(RenderPipeline.Builder builder) {
		RenderPipeline pipeline = builder.build();
		return GuiPipeline.of(() -> pipeline);
	}

	private static RenderPipeline.Builder builder(String name, String shader) {
		return RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
			.withLocation(Identifier.fromNamespaceAndPath("packed-ice-miner", "pipeline/" + name))
			.withVertexShader("core/position_tex_color").withFragmentShader(Identifier.fromNamespaceAndPath("packed-ice-miner", "core/" + shader))
			.withBindGroupLayout(BindGroupLayouts.PROJECTION).withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
			.withBindGroupLayout(BindGroupLayouts.SAMPLER0).withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
			.withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR).withPrimitiveTopology(PrimitiveTopology.QUADS);
	}

	private static RenderPipeline.Builder blurPipeline(String name, String shader) {
		return RenderPipeline.builder().withLocation(Identifier.fromNamespaceAndPath("packed-ice-miner", "pipeline/" + name))
			.withVertexShader("core/screentriangle").withFragmentShader(Identifier.fromNamespaceAndPath("packed-ice-miner", "core/" + shader))
			.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS).withBindGroupLayout(BindGroupLayouts.SAMPLER0)
			.withColorTargetState(ColorTargetState.DEFAULT).withPrimitiveTopology(PrimitiveTopology.TRIANGLES);
	}

	private static Identifier asset(String name) {
		return Identifier.fromNamespaceAndPath("packed-ice-miner", "textures/menu/" + name + ".png");
	}

	private record Bounds(float left, float top, float right, float bottom) {}
	private record Glyph(int unicode, float advance, Bounds planeBounds, Bounds atlasBounds) {}
	private record Atlas(int width, int height) {}
	private record Data(Atlas atlas, Glyph[] glyphs) {}

	static final class Face {
		private final Map<Integer, Glyph> glyphs = new HashMap<>();
		private final Identifier texture;
		private final Atlas atlas;

		Face(String name) {
			texture = asset(name);
			try (var input = new InputStreamReader(MenuDraw.class.getResourceAsStream(
				"/assets/packed-ice-miner/textures/menu/" + name + ".json"), StandardCharsets.UTF_8)) {
				Data data = new Gson().fromJson(input, Data.class);
				atlas = data.atlas;
				for (Glyph glyph : data.glyphs) {
					glyphs.put(glyph.unicode, glyph);
				}
			} catch (IOException e) {
				throw new IllegalStateException(name, e);
			}
		}

		/** Whether every character of the text is in this font. */
		boolean covers(String text) {
			return text.chars().allMatch(c -> c == ' ' || glyphs.containsKey(c));
		}

		float width(String text, float size) {
			text = Privacy.hide(text);
			float width = 0;
			for (int i = 0; i < text.length(); i++) {
				Glyph glyph = glyphs.get((int) text.charAt(i));
				width += glyph == null ? 0.5F : glyph.advance;
			}
			return width * size;
		}

		void draw(GuiGraphicsExtractor g, String text, float x, float y, float size, int color) {
			text = Privacy.hide(text);
			for (int i = 0; i < text.length(); i++) {
				Glyph glyph = glyphs.get((int) text.charAt(i));
				if (glyph == null) {
					x += size * 0.5F;
					continue;
				}
				Bounds p = glyph.planeBounds;
				Bounds uv = glyph.atlasBounds;
				if (p != null && uv != null) {
					float top = this == ICON ? (1 - p.top + p.bottom) * 0.5F : 0.89F - p.top;
					g.pose().pushMatrix();
					g.pose().translate(x + size * p.left, y + size * top);
					g.pose().scale(size * (p.right - p.left), size * (p.top - p.bottom));
					g.blit(FONT, texture, 0, 0, uv.left, atlas.height - uv.top, 1, 1,
						Math.round(uv.right - uv.left), Math.round(uv.top - uv.bottom), atlas.width, atlas.height, color);
					g.pose().popMatrix();
				}
				x += glyph.advance * size;
			}
		}
	}

	/** Asks for a blur of the world behind the menu, which {@link #glass} panels show this frame. */
	static void captureBlur(float strength) {
		var window = Minecraft.getInstance().getWindow();
		blurred = resize(blurred, window.getWidth(), window.getHeight());
		blurStrength = strength;
	}

	/** Runs right before the menus are drawn, because they are laid out before the world is. */
	public static void renderBlur() {
		float strength = blurStrength;
		if (strength <= 0) return;
		blurStrength = 0;
		captureBlur(Minecraft.getInstance().gameRenderer.mainRenderTarget(), strength);
	}

	private static void captureBlur(RenderTarget screen, float strength) {
		int passes = Math.clamp(Math.round(strength / 3.5F), 1, DOWN.length);
		float offset = strength * 0.5F;
		RenderTarget source = screen;
		for (int i = 0; i < passes; i++) {
			DOWN[i] = resize(DOWN[i], screen.width >> i + 1, screen.height >> i + 1);
			source = blur(BLUR_DOWN, source, DOWN[i], offset);
		}
		for (int i = passes - 1; i >= 0; i--) {
			UP[i] = resize(UP[i], DOWN[i].width, DOWN[i].height);
			source = blur(BLUR_UP, source, UP[i], offset);
		}
		blur(BLUR_UP, source, blurred, offset);
	}

	private static TextureTarget resize(TextureTarget target, int width, int height) {
		width = Math.max(1, width);
		height = Math.max(1, height);
		if (target == null) return new TextureTarget("Ice Miner menu blur", width, height, GpuFormat.RGBA8_UNORM, null);
		if (target.width != width || target.height != height) target.resize(width, height);
		return target;
	}

	private static RenderTarget blur(RenderPipeline pipeline, RenderTarget from, RenderTarget to, float offset) {
		var transforms = RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f(),
			new Vector4f(from.width, from.height, offset, 0), new Vector3f(), new Matrix4f());
		try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Ice Miner menu blur", RenderPassLayouts.COLOR_ONLY, to.getColorTextureView())) {
			pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline, pass.activeSubpass()));
			pass.setUniform("Sampler0", from.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
			pass.setUniform("DynamicTransforms", transforms);
			pass.draw(3, 1, 0, 0);
		}
		return to;
	}

	private static TextureSetup texture(Identifier id) {
		var texture = Minecraft.getInstance().getTextureManager().getTexture(id);
		return TextureSetup.singleTexture(texture.textureView(), texture.sampler());
	}

	/** Many rounded shapes drawn as one element, in the order they were added. */
	static final class Batch implements GuiElementRenderState {
		private final GuiPipeline pipeline;
		private final TextureSetup texture;
		private final Matrix3x2f pose;
		private final ScreenRectangle scissor;
		private final float pixels;
		private final FloatArrayList corners = new FloatArrayList();
		private final IntArrayList colors = new IntArrayList();
		private float left = Float.MAX_VALUE, top = Float.MAX_VALUE, right = -Float.MAX_VALUE, bottom = -Float.MAX_VALUE;

		Batch(GuiGraphicsExtractor g) {
			this(g, SHAPE, texture(MASK));
		}

		private Batch(GuiGraphicsExtractor g, GuiPipeline pipeline, TextureSetup texture) {
			this.pipeline = pipeline;
			this.texture = texture;
			pose = new Matrix3x2f(g.pose());
			scissor = g.scissorStack.peek();
			pixels = pose.m00() * Minecraft.getInstance().getWindow().getGuiScale();
		}

		Batch rect(float x, float y, float w, float h, int color, float r) {
			return part(x, y, w, h, x, y, w, h, r, 0, color, color, color, color);
		}

		Batch outline(float x, float y, float w, float h, int color, float r) {
			return part(x, y, w, h, x, y, w, h, r, 1, color, color, color, color);
		}

		Batch glow(float x, float y, float w, float h, int color, float r, float blur) {
			int soft = Math.clamp(Math.round(blur * pixels), 1, 200);
			float grow = soft / pixels;
			x -= grow;
			y -= grow;
			w += 2 * grow;
			h += 2 * grow;
			return part(x, y, w, h, x, y, w, h, r + grow, 2 + soft, color, color, color, color);
		}

		Batch gradient(float x, float y, float w, float h, float r, int topLeft, int topRight, int bottomRight, int bottomLeft) {
			return part(x, y, w, h, x, y, w, h, r, 0, topLeft, topRight, bottomRight, bottomLeft);
		}

		/** Fills part of a rounded shape, so only the corners it shares with that shape are round. */
		Batch part(float x, float y, float w, float h, float sx, float sy, float sw, float sh, float r, int mode,
			int topLeft, int topRight, int bottomRight, int bottomLeft) {
			if (w <= 0 || h <= 0 || (topLeft | topRight | bottomRight | bottomLeft) >>> 24 == 0) return this;
			float pad = 1.5F / pixels;
			float x0 = x <= sx ? sx - pad : x, y0 = y <= sy ? sy - pad : y;
			float x1 = x + w >= sx + sw ? sx + sw + pad : x + w, y1 = y + h >= sy + sh ? sy + sh + pad : y + h;
			float radius = Math.round(256 * Math.min(0.5F, r / Math.min(sw, sh)));
			if (pipeline == GLASS && Config.instance.menuBend) radius += IceUi.ios() ? 256 : -256;
			// The shaders draw the classic look for negative values.
			if (!IceUi.ios()) radius -= 129;
			for (float value : new float[] {x0, y0, x1, y1, radius + (x0 - sx + pad) / (sw + 2 * pad), mode + (y0 - sy + pad) / (sh + 2 * pad),
				radius + (x1 - sx + pad) / (sw + 2 * pad), mode + (y1 - sy + pad) / (sh + 2 * pad)}) corners.add(value);
			colors.add(topLeft);
			colors.add(topRight);
			colors.add(bottomRight);
			colors.add(bottomLeft);
			left = Math.min(left, x0);
			top = Math.min(top, y0);
			right = Math.max(right, x1);
			bottom = Math.max(bottom, y1);
			return this;
		}

		void draw(GuiGraphicsExtractor g) {
			if (!colors.isEmpty()) g.guiRenderState.addGuiElement(this);
		}

		@Override
		public void buildVertices(VertexConsumer vertices) {
			for (int i = 0, k = 0; k < colors.size(); i += 8, k += 4) {
				float x0 = corners.getFloat(i), y0 = corners.getFloat(i + 1), x1 = corners.getFloat(i + 2), y1 = corners.getFloat(i + 3);
				float u0 = corners.getFloat(i + 4), v0 = corners.getFloat(i + 5), u1 = corners.getFloat(i + 6), v1 = corners.getFloat(i + 7);
				vertices.addVertexWith2DPose(pose, x0, y0).setUv(u0, v0).setColor(colors.getInt(k));
				vertices.addVertexWith2DPose(pose, x0, y1).setUv(u0, v1).setColor(colors.getInt(k + 3));
				vertices.addVertexWith2DPose(pose, x1, y1).setUv(u1, v1).setColor(colors.getInt(k + 2));
				vertices.addVertexWith2DPose(pose, x1, y0).setUv(u1, v0).setColor(colors.getInt(k + 1));
			}
		}

		@Override
		public GuiPipeline pipeline() {
			return pipeline;
		}

		@Override
		public TextureSetup textureSetup() {
			return texture;
		}

		@Override
		public ScreenRectangle scissorArea() {
			return scissor;
		}

		@Override
		public ScreenRectangle bounds() {
			int x = Mth.floor(left), y = Mth.floor(top);
			ScreenRectangle area = new ScreenRectangle(x, y, Mth.ceil(right) - x, Mth.ceil(bottom) - y).transformMaxBounds(pose);
			return scissor == null ? area : scissor.intersection(area);
		}
	}

	static void shape(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, boolean outline, int color) {
		if (w > 0 && h > 0 && color >>> 24 != 0) snapped(new Batch(g), x, y, w, h, r, outline ? 1 : 0, color).draw(g);
	}

	/** A see-through panel over the blurred screen; the alpha of {@code tint} is how much of its color covers the blur. */
	static void glass(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int tint, float opacity) {
		int alpha = Math.round(255 * opacity);
		// A clear tint must not count as invisible, so its alpha stays above zero.
		if (alpha > 0) snapped(new Batch(g, GLASS, TextureSetup.singleTexture(blurred.getColorTextureView(),
			RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR))), x, y, w, h, r, alpha, tint >>> 24 == 0 ? tint | 1 << 24 : tint).draw(g);
	}

	/** Large panels start and end on whole pixels, which keeps their edges sharp. */
	private static Batch snapped(Batch batch, float x, float y, float w, float h, float r, int mode, int color) {
		if (w >= 48 && h >= 26 && r >= 10) {
			float scale = batch.pixels / batch.pose.m00();
			float left = x * batch.pixels + batch.pose.m20() * scale;
			float top = y * batch.pixels + batch.pose.m21() * scale;
			w = (Math.round(left + w * batch.pixels) - Math.round(left)) / batch.pixels;
			h = (Math.round(top + h * batch.pixels) - Math.round(top)) / batch.pixels;
			x += (Math.round(left) - left) / batch.pixels;
			y += (Math.round(top) - top) / batch.pixels;
		}
		return batch.part(x, y, w, h, x, y, w, h, r, mode, color, color, color, color);
	}

	/** Soft drop shadow around a rounded rectangle; blur is in GUI units. */
	static void shadow(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float blur, int color) {
		new Batch(g).glow(x, y, w, h, color, r, blur).draw(g);
	}

	static void cookie(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int color) {
		new Batch(g, TEXTURED, texture(asset("cookie"))).rect(x, y, w, h, color, r).draw(g);
	}

	/**
	 * Renders the home screen's scene right away into its own target, draws that over the whole screen and blurs it for
	 * {@link #glass} panels, which need the blur even at strength 0; soft draws the blurred scene. Time is in seconds, look from -1 to 1.
	 * Neither depends on the world, so unlike the menu's blur they need not wait for it.
	 */
	static void scene(GuiGraphicsExtractor g, Identifier map, float time, float lookX, float lookY, float blur, boolean soft) {
		RenderTarget screen = Minecraft.getInstance().gameRenderer.mainRenderTarget();
		// At most about as many pixels as 1280 by 1024, stretched to the screen; blurred, half the size is plenty.
		float scale = soft ? 0.5F : Math.min(1, (float) Math.sqrt(1.3E6 / ((double) screen.width * screen.height)));
		scene = resize(scene, Math.round(screen.width * scale), Math.round(screen.height * scale));
		blurred = resize(blurred, screen.width, screen.height);
		var transforms = RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f(),
			new Vector4f(scene.width, scene.height, time, 0), new Vector3f(lookX, lookY, 0), new Matrix4f());
		var terrain = Minecraft.getInstance().getTextureManager().getTexture(map);
		try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Ice Miner scene", RenderPassLayouts.COLOR_ONLY, scene.getColorTextureView())) {
			pass.setPipeline(RenderSystem.getCompiledPipeline(SCENE, pass.activeSubpass()));
			pass.setUniform("Sampler0", terrain.textureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
			pass.setUniform("DynamicTransforms", transforms);
			pass.draw(3, 1, 0, 0);
		}
		captureBlur(scene, blur);
		new Batch(g, BACKDROP, TextureSetup.singleTexture((soft ? blurred : scene).getColorTextureView(),
			RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)))
			.rect(0, 0, g.guiWidth(), g.guiHeight(), -1, 0).draw(g);
	}

	static void triangles(GuiGraphicsExtractor g, int color) {
		new Batch(g, TRIANGLES, texture(MASK)).rect(0, 0, g.guiWidth(), g.guiHeight(), color, 0).draw(g);
	}

	/** An item around a point. It only looks sharp with whole screen pixels per pixel of its picture, so the size is rounded to that. */
	static void item(GuiGraphicsExtractor g, ItemStack stack, float x, float y, float size) {
		int scale = Minecraft.getInstance().getWindow().getGuiScale();
		var pose = g.pose().pushMatrix();
		pose.translate(x, y);
		int pixels = Math.max(1, Math.round(size * pose.m00 * scale / 16));
		if (pixels > scale) pixels -= pixels % scale;
		float unit = (float) pixels / scale;
		pose.set(unit, 0, 0, unit, (float) (Math.round(pose.m20 * scale) - 8 * pixels) / scale, (float) (Math.round(pose.m21 * scale) - 8 * pixels) / scale);
		g.item(stack, 0, 0);
		g.pose().popMatrix();
	}

	static void image(GuiGraphicsExtractor g, String name, float x, float y, float size, int color) {
		image(g, name, x, y, size, size, color);
	}

	static void image(GuiGraphicsExtractor g, String name, float x, float y, float w, float h, int color) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(w, h);
		g.blit(GuiPipeline.TEXTURED, asset(name), 0, 0, 0, 0, 1, 1, 1, 1, color);
		g.pose().popMatrix();
	}
}
