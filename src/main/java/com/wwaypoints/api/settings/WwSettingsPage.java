package com.wwaypoints.api.settings;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public interface WwSettingsPage {
	Identifier id();

	Component title();

	void build(WwSettingsPageContext context);
}
