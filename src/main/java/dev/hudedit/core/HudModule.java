package dev.hudedit.core;

import com.google.gson.JsonObject;

import dev.hudedit.modules.Combat;
import dev.hudedit.modules.HudAnim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** A movable, scalable, themeable widget drawn on the HUD. Position = anchor + offset (resolution independent). */
public abstract class HudModule extends Module {
	public record Rect(int x, int y, int w, int h) {
		public boolean contains(double px, double py) {
			return px >= x && px < x + w && py >= y && py < y + h;
		}
	}

	public enum Anchor { TL, T, TR, L, C, R, BL, B, BR }

	public Anchor anchor;
	public int ox, oy;
	private final Anchor defAnchor;
	private final int defOx, defOy;

	public final Setting.Num scaleSetting = add(new Setting.Num("scale", "Scale", 1f, 0.5f, 3f, 0.1f));
	public final Setting.Bool background = add(new Setting.Bool("background", "Background", true));
	public final Setting.Color bgColor = add(new Setting.Color("bgColor", "Background color", 0x000000));
	public final Setting.Num bgOpacity = add(new Setting.Num("bgOpacity", "Background opacity %", 50, 0, 100, 5));
	public final Setting.Num radius = add(new Setting.Num("radius", "Corner radius", 0, 0, 4, 1));
	public final Setting.Color textColor = add(new Setting.Color("textColor", "Text color", 0xFFFFFF));
	public final Setting.Bool shadow = add(new Setting.Bool("shadow", "Text shadow", true));
	public final Setting.Choice textStyle = add(new Setting.Choice("textStyle", "Text style", 0,
		"Normal", "Outline", "Rainbow", "Gradient"));
	public final Setting.Color textColor2 = add(new Setting.Color("textColor2", "Gradient end color", 0xFF55FF));
	public final Setting.Choice anim = add(new Setting.Choice("anim", "Show/hide animation", 0,
		"None", "Fade", "Slide", "Fade + Slide", "Pop", "Zoom in", "Drop"));
	public final Setting.Num animSpeed = add(new Setting.Num("animspeed", "Animation speed", 1f, 0.25f, 3f, 0.25f));
	public final Setting.Choice ease = add(new Setting.Choice("ease", "Animation easing", 0, "Smooth", "Linear", "Bounce"));
	public final Setting.Num animDelay = add(new Setting.Num("animdelay", "Entrance delay (ticks)", 0, 0, 40, 1));
	public final Setting.Num opacity = add(new Setting.Num("opacity", "Widget opacity %", 100, 10, 100, 5));
	public final Setting.Choice effect = add(new Setting.Choice("effect", "Effect", 0, "None", "Pulse", "Float", "Breathe", "Glow"));
	public final Setting.Color effectColor = add(new Setting.Color("effectColor", "Effect color", 0xFF4040));
	public final Setting.Choice bgStyle = add(new Setting.Choice("bgStyle", "Background style", 1, "Solid", "Frosted glass", "Gradient"));
	private static final String[] RULES = {"Always", "In combat", "Sneaking", "Sprinting", "Moving", "Low health", "Holding item",
		"Target in sight", "In water", "Flying / gliding", "On ground", "In air", "Low hunger", "Holding sword",
		"Using item", "Raining", "Out of combat"};
	public final Setting.Choice rule = add(new Setting.Choice("rule", "Show when", 0, RULES));
	public final Setting.Choice rule2 = add(new Setting.Choice("rule2", "...and also", 0, RULES));
	public final Setting.Choice ruleMode = add(new Setting.Choice("rulemode", "Combine", 0, "Both (AND)", "Either (OR)"));
	public final Setting.Bool ruleInvert = add(new Setting.Bool("ruleinv", "Invert condition", false));
	public final Setting.Bool inNormal = add(new Setting.Bool("modeN", "Show in Normal mode", true));
	public final Setting.Bool inPvp = add(new Setting.Bool("modeP", "Show in PvP mode", true));
	public final Setting.Bool inGrind = add(new Setting.Bool("modeG", "Show in Grind mode", true));

	/** Whether this widget is shown while the given HUD mode (0 normal, 1 pvp, 2 grind) is active. */
	public boolean inMode(int m) {
		return m == 1 ? inPvp.value : m == 2 ? inGrind.value : inNormal.value;
	}

	public void setMode(int m, boolean v) {
		if (m == 1) inPvp.value = v;
		else if (m == 2) inGrind.value = v;
		else inNormal.value = v;
	}

	protected static final int PAD = 3;
	private static final int[][] OUTLINE = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

	private float vis;
	private boolean visInit, prevShow;
	private long showAt;
	private long lastNs;
	protected float alpha = 1f;
	private JsonObject appearanceDefaults;

	protected HudModule(String id, String name, String desc, Anchor a, int ox, int oy, boolean enabled) {
		super(id, name, desc, Category.HUD, enabled);
		this.anchor = a;
		this.ox = ox;
		this.oy = oy;
		this.defAnchor = a;
		this.defOx = ox;
		this.defOy = oy;
	}

	protected abstract int contentW(Minecraft mc);

	protected abstract int contentH(Minecraft mc);

	protected abstract void renderContent(GuiGraphics g, Minecraft mc, int x, int y);

	private Setting[] appearance() {
		return new Setting[] {background, bgColor, bgOpacity, radius, textColor, shadow, textStyle, textColor2};
	}

	/** Remember the current look so presets can restore it. Call once after construction. */
	public void captureAppearance() {
		appearanceDefaults = new JsonObject();
		for (Setting s : appearance()) s.save(appearanceDefaults);
	}

	public JsonObject copyStyle() {
		JsonObject o = new JsonObject();
		for (Setting st : appearance()) st.save(o);
		for (Setting st : animSettings()) st.save(o);
		return o;
	}

	public void pasteStyle(JsonObject o) {
		for (Setting st : appearance()) st.load(o);
		for (Setting st : animSettings()) st.load(o);
	}

	private Setting[] animSettings() {
		return new Setting[] {anim, animSpeed, ease, animDelay, opacity, effect, effectColor, bgStyle};
	}

	public void resetAppearance() {
		if (appearanceDefaults == null) return;
		for (Setting s : appearance()) s.load(appearanceDefaults);
	}

	private static int lerpRgb(int a, int b, float t) {
		int r = Math.round(((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
		int g = Math.round(((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
		int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
		return (r << 16) | (g << 8) | bl;
	}

	/** Draws text using this module's color, shadow, style and fade. */
	/** RGB that overrides the text colour while a widget draws (colour rules); 0 = normal colour. */
	protected int tint;

	/** Widgets with the same non-zero group number move and scale together in the HUD editor. */
	public final Setting.Num group = add(new Setting.Num("group", "Group (0 = none; same number moves/scales together)", 0f, 0f, 4f, 1f));

	protected void text(GuiGraphics g, Minecraft mc, String s, int x, int y) {
		int a = Math.max(5, Math.round(255 * alpha));
		switch (textStyle.index) {
			case 1 -> {
				for (int[] d : OUTLINE) g.drawString(mc.font, s, x + d[0], y + d[1], a << 24, false);
				g.drawString(mc.font, s, x, y, tint != 0 ? (a << 24) | (tint & 0xFFFFFF) : textColor.argb(a), false);
			}
			case 2, 3 -> {
				int cx = x, n = s.length();
				long t = System.currentTimeMillis();
				for (int i = 0; i < n; i++) {
					String ch = s.substring(i, i + 1);
					int rgb = textStyle.index == 2
						? Mth.hsvToRgb(((t / 20 + i * 12) % 360) / 360f, 0.8f, 1f)
						: lerpRgb(textColor.rgb, textColor2.rgb, n <= 1 ? 0f : i / (float) (n - 1));
					g.drawString(mc.font, ch, cx, y, (a << 24) | (rgb & 0xFFFFFF), shadow.value);
					cx += mc.font.width(ch);
				}
			}
			default -> g.drawString(mc.font, s, x, y, tint != 0 ? (a << 24) | (tint & 0xFFFFFF) : textColor.argb(a), shadow.value);
		}
	}

	private int sizeFrame = -1, sizeW, sizeH;

	/** Content size is measured once per rendered frame (it used to be measured four times). */
	private void measure(Minecraft mc) {
		if (sizeFrame == dev.hudedit.modules.LazyHud.frame) return;
		sizeW = contentW(mc);
		sizeH = contentH(mc);
		sizeFrame = dev.hudedit.modules.LazyHud.frame;
	}

	public Rect bounds(int sw, int sh) {
		Minecraft mc = Minecraft.getInstance();
		measure(mc);
		int w = Math.round((sizeW + 2 * PAD) * scaleSetting.value);
		int h = Math.round((sizeH + 2 * PAD) * scaleSetting.value);
		int col = anchor.ordinal() % 3, row = anchor.ordinal() / 3;
		int ax = col == 0 ? 0 : col == 1 ? (sw - w) / 2 : sw - w;
		int ay = row == 0 ? 0 : row == 1 ? (sh - h) / 2 : sh - h;
		return new Rect(ax + ox, ay + oy, w, h);
	}

	/** Re-derive anchor + offset so the rect stays at (x,y) but is anchored to the nearest screen zone. */
	public void place(int x, int y, int sw, int sh) {
		Rect r = bounds(sw, sh);
		int cx = x + r.w() / 2, cy = y + r.h() / 2;
		int col = cx < sw / 3 ? 0 : cx < 2 * sw / 3 ? 1 : 2;
		int row = cy < sh / 3 ? 0 : cy < 2 * sh / 3 ? 1 : 2;
		anchor = Anchor.values()[row * 3 + col];
		int ax = col == 0 ? 0 : col == 1 ? (sw - r.w()) / 2 : sw - r.w();
		int ay = row == 0 ? 0 : row == 1 ? (sh - r.h()) / 2 : sh - r.h();
		ox = x - ax;
		oy = y - ay;
	}

	private boolean test(int idx, Minecraft mc) {
		LocalPlayer p = mc.player;
		Vec3 v = p.getDeltaMovement();
		return switch (idx) {
			case 1 -> Combat.inCombat();
			case 2 -> p.isShiftKeyDown();
			case 3 -> p.isSprinting();
			case 4 -> Math.hypot(v.x, v.z) > 0.02;
			case 5 -> p.getHealth() <= 10f;
			case 6 -> !p.getMainHandItem().isEmpty();
			case 7 -> mc.crosshairPickEntity != null;
			case 8 -> p.isInWater();
			case 9 -> p.isFallFlying() || p.getAbilities().flying;
			case 10 -> p.onGround();
			case 11 -> !p.onGround();
			case 12 -> p.getFoodData().getFoodLevel() <= 6;
			case 13 -> p.getMainHandItem().is(ItemTags.SWORDS);
			case 14 -> p.isUsingItem();
			case 15 -> mc.level != null && mc.level.isRaining();
			case 16 -> !Combat.inCombat();
			default -> true;
		};
	}

	private boolean ruleOk(Minecraft mc) {
		boolean r = test(rule.index, mc);
		if (rule2.index != 0) {
			boolean b = test(rule2.index, mc);
			r = ruleMode.index == 0 ? r && b : r || b;
		}
		if (ruleInvert.value && (rule.index != 0 || rule2.index != 0)) r = !r;
		return r;
	}

	/** True when the widget is off and its hide animation has finished. */
	public boolean idle() {
		return !enabled && vis <= 0.01f;
	}

	public void render(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.options.hideGui || Modules.panic) return;
		boolean show = enabled && inMode(Modes.current) && ruleOk(mc);
		float target = show ? 1f : 0f;
		long now = System.nanoTime();
		if (!visInit || anim.index == 0 || !HudAnim.on()) {
			vis = target;
			visInit = true;
		} else {
			if (show && !prevShow) showAt = now + (long) ((animDelay.value * 50f + HudAnim.staggerMs(id)) * 1_000_000f);
			if (!(target > vis && now < showAt)) {
				float step = Math.min(0.5f, Math.max(0f, (now - lastNs) / 1e9f) * 6f * animSpeed.value * HudAnim.speed());
				vis += Math.max(-step, Math.min(step, target - vis));
			}
		}
		prevShow = show;
		lastNs = now;
		if (vis <= 0.01f) return;
		draw(g, mc, vis);
	}

	private static float easeOutBack(float t) {
		float c1 = 1.70158f, c3 = c1 + 1f, u = t - 1f;
		return 1f + c3 * u * u * u + c1 * u * u;
	}

	private static int withAlpha(int rgb, float a) {
		return (Math.max(0, Math.min(255, Math.round(a))) << 24) | (rgb & 0xFFFFFF);
	}

	private void draw(GuiGraphics g, Minecraft mc, float v) {
		Rect r = bounds(g.guiWidth(), g.guiHeight());
		measure(mc);
		int cw = sizeW + 2 * PAD, ch = sizeH + 2 * PAD;
		boolean reduce = HudAnim.reduce();
		float p = ease.index == 1 ? v : ease.index == 2 ? easeOutBack(v) : v * v * (3f - 2f * v);
		float pc = Math.max(0f, Math.min(1f, p));
		int style = anim.index;
		if (reduce && style != 0) style = 1; // reduce motion: plain fade
		boolean fade = style == 1 || style == 3 || style == 4 || style == 5 || style == 6;
		boolean slide = style == 2 || style == 3;
		float sc = style == 4 ? 0.6f + 0.4f * p : style == 5 ? 1.35f - 0.35f * p : 1f;
		float t = (System.nanoTime() / 1_000_000L % 3_600_000L) / 1000f;
		alpha = (fade ? pc : 1f) * (opacity.value / 100f);
		float s = slide ? (1f - p) * 14f : 0f;
		int col = anchor.ordinal() % 3, row = anchor.ordinal() / 3;
		float dx = col == 0 ? -s : col == 2 ? s : 0f;
		float dy = row == 0 ? -s : row == 2 ? s : col == 1 ? s : 0f;
		if (style == 6) dy -= (1f - p) * 28f;
		switch (effect.index) {
			case 1 -> alpha *= 0.82f + 0.18f * (float) Math.sin(t * 2.4f);
			case 2 -> {
				if (!reduce) dy += (float) Math.sin(t * 1.8f) * 1.5f;
			}
			case 3 -> {
				if (!reduce) sc *= 1f + 0.025f * (float) Math.sin(t * 1.6f);
			}
			default -> {
			}
		}
		var pose = g.pose();
		pose.pushMatrix();
		pose.translate(r.x() + dx, r.y() + dy);
		pose.scale(scaleSetting.value, scaleSetting.value);
		if (sc != 1f) {
			pose.translate(cw / 2f, ch / 2f);
			pose.scale(sc, sc);
			pose.translate(-cw / 2f, -ch / 2f);
		}
		if (effect.index == 4) {
			float gp = 0.55f + 0.45f * (float) Math.sin(t * 2.0f);
			float ga = 80f * gp * alpha;
			Draw.rounded(g, -2, -2, cw + 4, ch + 4, radius.i() + 2, withAlpha(effectColor.rgb, ga));
			Draw.rounded(g, -4, -4, cw + 8, ch + 8, radius.i() + 4, withAlpha(effectColor.rgb, ga / 3f));
		}
		int a = Math.round(bgOpacity.value * 2.55f * alpha);
		if (background.value && a > 0) {
			Draw.rounded(g, 0, 0, cw, ch, radius.i(), bgColor.argb(a));
			if (bgStyle.index == 1) { // frosted glass look: light veil fading down, bright rim, soft shadow edge
				Draw.glassFinish(g, 0, 0, cw, ch, radius.i(), alpha);
			} else if (bgStyle.index == 2) { // vertical gradient: darker towards the bottom
				g.fill(0, ch / 2, cw, ch, withAlpha(0x000000, a * 0.45f));
			}
		}
		renderContent(g, mc, PAD, PAD);
		pose.popMatrix();
		alpha = 1f;
	}

	@Override
	public void resetToDefaults() {
		anchor = defAnchor;
		ox = defOx;
		oy = defOy;
		scaleSetting.value = 1f;
	}

	@Override
	public void load(JsonObject o) {
		super.load(o);
		try {
			if (o.has("anchor")) anchor = Anchor.values()[Math.floorMod(o.get("anchor").getAsInt(), 9)];
			if (o.has("ox")) ox = o.get("ox").getAsInt();
			if (o.has("oy")) oy = o.get("oy").getAsInt();
		} catch (Exception quiet) {
			dev.hudedit.core.Log.debug("HudModule.load", quiet);
		}
	}

	@Override
	public void save(JsonObject o) {
		super.save(o);
		o.addProperty("anchor", anchor.ordinal());
		o.addProperty("ox", ox);
		o.addProperty("oy", oy);
	}
}
