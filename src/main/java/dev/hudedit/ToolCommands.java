package dev.hudedit;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;

/** Registers the /nexo command groups (one class per group: Nav, Utility, Chat, Settings). */
public final class ToolCommands {
	public static void register() {
		ClientCommandRegistrationCallback.EVENT.register((d, ctx) -> {
			NavCommands.register(d);
			UtilityCommands.register(d);
			ChatCommands.register(d);
			SettingsCommands.register(d);
			// short alias: /nx goto 100 200 works like /nexo goto 100 200
			d.register(literal("nx").redirect(d.getRoot().getChild("nexo")));
		});
	}

	private ToolCommands() {}
}
