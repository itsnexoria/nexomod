package dev.hudedit;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

/** Shared pieces for the command groups: the /nexo prefix and tab-completion. */
final class CmdSupport {
	static void sub(CommandDispatcher<FabricClientCommandSource> d, LiteralArgumentBuilder<FabricClientCommandSource> b) {
		d.register(literal("nexo").then(b));
	}


	static java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> suggest(com.mojang.brigadier.suggestion.SuggestionsBuilder b, java.util.Collection<String> options) {
		for (String o : dev.hudedit.core.Completion.filter(b.getRemaining(), options)) b.suggest(o);
		return b.buildFuture();
	}

	private CmdSupport() {}
}
