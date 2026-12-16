//? if neoforge && >=26.4 {
/*package com.wwaypoints.client;

import com.mojang.brigadier.CommandDispatcher;
import java.util.IdentityHashMap;
import net.neoforged.neoforge.server.command.CommandHelper;
import com.wwaypoints.client.dev.DeveloperPreviewState;
import net.minecraft.commands.suggestions.CustomSuggestion;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.server.permissions.PermissionSetSupplier;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NeoForgeCommandMergeTest {
	@Test void everyClientCommandCanBeCopiedIntoTheLoginSuggestionTree() throws Exception {
		String previous = System.getProperty(DeveloperPreviewState.ENABLE_PROPERTY);
		try {
			for (boolean developer : new boolean[]{false, true}) {
				System.setProperty(DeveloperPreviewState.ENABLE_PROPERTY, Boolean.toString(developer));
				var dispatcher = new CommandDispatcher<PermissionSetSupplier>();
				ClientCommandRegistrar.registerCommands(dispatcher, (x, y, z, hint) -> fail(), client -> fail());
				var merged = new CommandDispatcher<PermissionSetSupplier>();
				var root = merged.getRoot();
				PermissionSetSupplier source = () -> PermissionSet.NO_PERMISSIONS;
				CommandHelper.mergeCommandNode(dispatcher.getRoot(), root, new IdentityHashMap<>(), source,
					context -> 0, suggestions -> CustomSuggestion.unwrapOrThrow(suggestions).toBrigadier());
				var parsed = merged.parse("coords Example", source);
				assertEquals("Example", parsed.getContext().getArguments().get("player").getResult());
				assertTrue(parsed.getReader().getRemaining().isEmpty());
				assertSame(root.getChild(ChatWaypointIntegration.ADD_COMMAND), root.getChild("add_add").getRedirect());
				assertNotNull(root.getChild("wutility"));
				var dev = root.getChild("dev");
				assertEquals(developer, dev != null);
				if (developer) {
					var requirement = dev.getRequirement();
					assertTrue(requirement.test(source));
					System.clearProperty(DeveloperPreviewState.ENABLE_PROPERTY);
					assertFalse(requirement.test(source));
				}
			}
		} finally {
			if (previous == null) System.clearProperty(DeveloperPreviewState.ENABLE_PROPERTY);
			else System.setProperty(DeveloperPreviewState.ENABLE_PROPERTY, previous);
		}
	}
}
*///?}
