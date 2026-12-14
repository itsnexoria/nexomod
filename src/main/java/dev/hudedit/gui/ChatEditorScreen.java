package dev.hudedit.gui;

import com.mojang.blaze3d.platform.InputConstants;

import dev.hudedit.core.Draw;
import dev.hudedit.core.Theme;
import dev.hudedit.modules.ChatEditor;
import dev.hudedit.modules.ChatEditor.Rule;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/** Editor for the chat rules: a list on the left, the selected rule's fields on the right, and a live preview. */
public final class ChatEditorScreen extends Screen {
	private final Screen parent;
	private int sel;
	private String test = "Nexus: hello world, this is a test message";

	public ChatEditorScreen(Screen parent) {
		super(Component.literal("Chat editor"));
		this.parent = parent;
	}

	private Rule cur() {
		return sel >= 0 && sel < ChatEditor.RULES.size() ? ChatEditor.RULES.get(sel) : null;
	}

	private int colorIndex(Rule r) {
		for (int i = 0; i < ChatEditor.PALETTE.length; i++) if (ChatEditor.PALETTE[i] == r.color) return i;
		return 0;
	}

	@Override
	protected void init() {
		int lx = 10, lw = 150, rx = 172, rw = Math.min(260, width - rx - 10);
		int rows = Math.max(0, Math.min(ChatEditor.RULES.size(), Math.max(1, (height - 90) / 20)));
		for (int i = 0; i < rows; i++) {
			final int idx = i;
			Rule r = ChatEditor.RULES.get(i);
			String label = (i == sel ? "> " : "") + (r.enabled ? "" : "(off) ") + r.name;
			addRenderableWidget(Button.builder(Component.literal(label), b -> {
				sel = idx;
				rebuildWidgets();
			}).bounds(lx, 30 + i * 20, lw, 18).build());
		}
		int by = 30 + rows * 20 + 4;
		addRenderableWidget(Button.builder(Component.literal("+ New rule"), b -> addRule()).bounds(lx, by, 73, 18).build());
		addRenderableWidget(Button.builder(Component.literal("Delete"), b -> {
			if (cur() == null) return;
			ChatEditor.RULES.remove(sel);
			sel = Math.max(0, Math.min(sel, ChatEditor.RULES.size() - 1));
			ChatEditor.save();
			rebuildWidgets();
		}).bounds(lx + 77, by, 73, 18).build());
		addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(width - 70, 5, 60, 18).build());

		Rule r = cur();
		if (r == null) return;
		field(rx, 40, rw, "Name", r.name, v -> r.name = v);
		field(rx, 70, rw, "Match (text, or a regex when Regex is on)", r.match, v -> r.match = v);
		field(rx, 100, rw, "Replace with (empty = keep the text)", r.replace, v -> r.replace = v);
		field(rx, 130, rw, "Add this before the whole message", r.prefix, v -> r.prefix = v);
		int bw = (rw - 8) / 3;
		toggle(rx, 160, bw, "Enabled", r.enabled, () -> r.enabled = !r.enabled);
		toggle(rx + bw + 4, 160, bw, "Regex", r.regex, () -> r.regex = !r.regex);
		toggle(rx + (bw + 4) * 2, 160, bw, "Hide message", r.hide, () -> r.hide = !r.hide);
		toggle(rx, 184, bw, "Bold", r.bold, () -> r.bold = !r.bold);
		toggle(rx + bw + 4, 184, bw, "Italic", r.italic, () -> r.italic = !r.italic);
		toggle(rx + (bw + 4) * 2, 184, bw, "Underline", r.underline, () -> r.underline = !r.underline);
		addRenderableWidget(Button.builder(Component.literal("Color: " + ChatEditor.PALETTE_NAMES[colorIndex(r)]), b -> {
			r.color = ChatEditor.PALETTE[(colorIndex(r) + 1) % ChatEditor.PALETTE.length];
			ChatEditor.save();
			rebuildWidgets();
		}).bounds(rx, 208, rw, 18).build());
		EditBox tb = new EditBox(font, rx, 240, rw, 16, Component.literal("Test"));
		tb.setMaxLength(200);
		tb.setValue(test);
		tb.setResponder(v -> test = v);
		addRenderableWidget(tb);
	}

	private void addRule() {
		if (ChatEditor.RULES.size() >= ChatEditor.MAX_RULES) return;
		ChatEditor.RULES.add(new Rule());
		sel = ChatEditor.RULES.size() - 1;
		ChatEditor.save();
		rebuildWidgets();
	}

	/** "+" (or N) adds a rule too, as the empty screen says, as long as you are not typing in a box. */
	@Override
	public boolean keyPressed(KeyEvent e) {
		boolean typing = getFocused() instanceof EditBox eb && eb.isFocused();
		if (!typing && (e.key() == InputConstants.KEY_EQUALS || e.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ADD || e.key() == InputConstants.KEY_N)) {
			addRule();
			return true;
		}
		return super.keyPressed(e);
	}

	private void field(int x, int y, int w, String label, String value, java.util.function.Consumer<String> set) {
		EditBox b = new EditBox(font, x, y, w, 16, Component.literal(label));
		b.setMaxLength(120);
		b.setValue(value);
		b.setResponder(v -> {
			set.accept(v);
			ChatEditor.save();
		});
		addRenderableWidget(b);
	}

	private void toggle(int x, int y, int w, String label, boolean on, Runnable flip) {
		addRenderableWidget(Button.builder(Component.literal(label + ": " + (on ? "on" : "off")), b -> {
			flip.run();
			ChatEditor.save();
			rebuildWidgets();
		}).bounds(x, y, w, 18).build());
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}

	@Override
	public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
		if (Theme.frosted()) super.renderBackground(g, mx, my, pt); // the game's menu blur
		Draw.screenBack(g, width, height);
		Draw.headerBar(g, width);
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		super.render(g, mx, my, pt);
		g.drawString(font, "Chat editor - rules change how chat looks (max " + ChatEditor.MAX_RULES + ")", 8, 8, Theme.headText(), true);
		Rule r = cur();
		int rx = 172;
		if (r == null) {
			g.drawString(font, "No rules yet. Click '+ New rule' (or press + / N).", rx, 44, 0xFFAAAAAA, true);
			return;
		}
		g.drawString(font, "Name", rx, 30, 0xFFAAAAAA, false);
		g.drawString(font, "Match (text, or a regex when Regex is on)", rx, 60, 0xFFAAAAAA, false);
		g.drawString(font, "Replace with (empty = keep the text)", rx, 90, 0xFFAAAAAA, false);
		g.drawString(font, "Add this before the whole message", rx, 120, 0xFFAAAAAA, false);
		g.drawString(font, "Test message", rx, 230, 0xFFAAAAAA, false);
		g.drawString(font, "Preview", rx, 262, 0xFFAAAAAA, false);
		Component out = r.hide ? Component.literal("(this rule hides matching messages)") : ChatEditor.preview(Component.literal(test), r);
		g.drawString(font, out.getVisualOrderText(), rx, 274, 0xFFFFFFFF, true);
	}
}
