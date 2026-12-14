package dev.hudedit.core;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.UnaryOperator;

import net.minecraft.client.Minecraft;
import dev.hudedit.modules.LazyHud;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** HUD widget that shows one or more lines of text. */
public class TextHud extends HudModule {
	private final Function<Minecraft, List<String>> lines;
	private final String sample;
	private final Setting.Num textScale = add(new Setting.Num("textScale", "Text scale", 1f, 0.5f, 2f, 0.1f));
	private final Setting.Choice icons = add(new Setting.Choice("iconMode", "Icon", 2, "Off", "Icon + text", "Icon only (short)"));
	private final Setting.Choice iconTint = add(new Setting.Choice("iconTint", "Icon colour", 0, "Original", "Match text / rule colour"));
	private final Setting.Bool iconOutline = add(new Setting.Bool("iconOutline", "Icon outline", false));
	private final Setting.Choice colorRule = add(new Setting.Choice("colorRule", "Colour by value", 0, "Off", "Higher is better (red when low)", "Lower is better (red when high)"));
	private final Setting.Num warnAt = add(new Setting.Num("warnAt", "Orange at", 0f, 0f, 5000f, 1f));
	private final Setting.Num badAt = add(new Setting.Num("badAt", "Red at", 0f, 0f, 5000f, 1f));
	private final Setting.Num refresh = add(new Setting.Num("refreshHz", "Refresh rate (Hz, 0 = every frame)", 0f, 0f, 20f, 1f));
	private static final int ICON_W = 12;
	private UnaryOperator<String> compact = TextHud::stripLabel;
	private Function<Minecraft, List<Identifier>> lineIcons;
	private List<Identifier> iconCache = List.of();
	private ItemStack own;
	private boolean ownResolved;

	public TextHud(String id, String name, String desc, Anchor a, int ox, int oy, boolean enabled,
			String sample, Function<Minecraft, List<String>> lines) {
		super(id, name, desc, a, ox, oy, enabled);
		this.sample = sample;
		this.lines = lines;
	}

	/** Text for "Icon only" mode (drops the label). Widgets can override the default "Label: value" rule. */
	public TextHud compact(UnaryOperator<String> f) {
		this.compact = f;
		return this;
	}

	/** One texture per line (e.g. potion effect icons), evaluated together with the lines. */
	public TextHud lineIcons(Function<Minecraft, List<Identifier>> f) {
		this.lineIcons = f;
		return this;
	}

	/** Ships a default colour rule for this widget (mode 1 = higher is better, 2 = lower is better). */
	public TextHud rule(int mode, float warn, float bad) {
		colorRule.defaults(mode);
		warnAt.defaults(warn);
		badAt.defaults(bad);
		return this;
	}

	/** Ships a default refresh rate (updates per second) for this widget. */
	public TextHud refreshHz(float hz) {
		refresh.defaults(hz);
		return this;
	}

	/** Rule colour for the current value, or 0. */
	private int ruleTint(Minecraft mc) {
		if (colorRule.index == 0) return 0;
		List<String> l = data(mc);
		if (l == null || l.isEmpty()) return 0;
		float v = ColorRule.firstNumber(l.get(0));
		return Float.isNaN(v) ? 0 : ColorRule.tint(colorRule.index, warnAt.value, badAt.value, v);
	}

	private static String stripLabel(String s) {
		int i = s.indexOf(": ");
		return i > 0 && i <= 12 ? s.substring(i + 2) : s;
	}

	private ItemStack own() {
		if (!ownResolved) {
			ownResolved = true;
			own = dev.hudedit.gui.Icons.own(this);
		}
		return own;
	}

	private boolean perLine() {
		return lineIcons != null && !iconCache.isEmpty();
	}

	private boolean hasIcon() {
		return icons.index != 0 && (perLine() || Glyphs.has(id) || own() != null);
	}

	private List<String> shown(Minecraft mc) {
		List<String> l = current(mc);
		if (icons.index != 2 || compact == null) return l;
		List<String> out = new ArrayList<>(l.size());
		for (String s : l) out.add(compact.apply(s));
		return out;
	}

	private List<String> cache;
	private int cacheFrame = -1;
	private long cacheAt;

	/** Lines for this frame; reused within a frame and, with Lazy HUD on, for a short interval. */
	private List<String> data(Minecraft mc) {
		long iv = refresh.value > 0 ? (long) (1000f / refresh.value) : LazyHud.intervalMs(), now = System.currentTimeMillis();
		if (cacheFrame >= 0 && (cacheFrame == LazyHud.frame || (iv > 0 && now - cacheAt < iv))) return cache;
		cache = lines.apply(mc);
		iconCache = lineIcons == null ? List.of() : lineIcons.apply(mc);
		cacheFrame = LazyHud.frame;
		cacheAt = now;
		return cache;
	}

	private List<String> current(Minecraft mc) {
		List<String> l = data(mc);
		return l == null || l.isEmpty() ? List.of(sample) : l;
	}

	@Override
	public void render(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || idle()) return;
		List<String> l = data(mc);
		if (l == null || l.isEmpty()) return;
		super.render(g);
	}

	@Override
	protected int contentW(Minecraft mc) {
		int w = 0;
		for (String s : shown(mc)) w = Math.max(w, mc.font.width(s));
		return Math.round((w + (hasIcon() ? ICON_W : 0)) * textScale.value);
	}

	@Override
	protected int contentH(Minecraft mc) {
		return Math.max(9, Math.round((current(mc).size() * 10 - 1) * textScale.value));
	}

	@Override
	protected void renderContent(GuiGraphics g, Minecraft mc, int x, int y) {
		var pose = g.pose();
		pose.pushMatrix();
		pose.translate(x, y);
		pose.scale(textScale.value, textScale.value);
		int off = hasIcon() ? ICON_W : 0;
		List<String> ls = shown(mc);
		int rule = ruleTint(mc);
		tint = rule;
		int i = 0;
		for (String s : ls) text(g, mc, s, off, 10 * i++);
		tint = 0;
		if (off > 0 && alpha > 0.3f) {
			if (perLine()) {
				for (int k = 0; k < Math.min(ls.size(), iconCache.size()); k++) {
					Identifier id = iconCache.get(k);
					if (id != null) g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 10 * k, 0f, 0f, 9, 9, 18, 18, 18, 18);
				}
			} else {
				int gt = iconTint.index == 0 ? -1 : (rule != 0 ? rule : textColor.rgb);
				if (!Glyphs.draw(g, id, 0, 0, mc, gt, iconOutline.value)) dev.hudedit.gui.Icons.draw(g, own(), 0, -1, 0.7f);
			}
		}
		pose.popMatrix();
	}
}
