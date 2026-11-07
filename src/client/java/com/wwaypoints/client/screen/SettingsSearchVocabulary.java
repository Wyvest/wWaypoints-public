package com.wwaypoints.client.screen;

final class SettingsSearchVocabulary {
	private SettingsSearchVocabulary() {
	}

	static String keywords(String pageLabel, String section, String label, String description) {
		String page = SettingsSearchUtil.normalizeText(pageLabel);
		String sectionText = SettingsSearchUtil.normalizeText(section);
		String labelText = SettingsSearchUtil.normalizeText(label);
		String descriptionText = SettingsSearchUtil.normalizeText(description);
		String text = (page + " " + sectionText + " " + labelText + " " + descriptionText).trim();
		StringBuilder keywords = new StringBuilder();

		addTransferAliases(keywords, text);
		addSettingIntentAliases(keywords, page, sectionText, labelText, descriptionText, text);
		return keywords.toString().trim();
	}

	private static void addTransferAliases(StringBuilder keywords, String text) {
		if (hasAny(text, "import", "load", "open")) {
			add(keywords, "receive restore bring paste upload migrate move transfer from file clipboard");
		}
		if (hasAny(text, "export", "save", "saves")) {
			add(keywords, "send share backup copy download transfer to file clipboard");
		}
		if (hasAny(text, "clipboard")) {
			add(keywords, "copy paste copied send share receive");
		}
		if (hasAny(text, "file", "wwaypoint", "wsettings")) {
			add(keywords, "disk folder browse pick save open load backup restore");
		}
		if (hasAny(text, "preset", "template")) {
			add(keywords, "save saved reusable library manage collection");
		}
		if (hasAny(text, "keybind", "key", "shortcut")) {
			add(keywords, "bind rebind controls hotkey button keyboard mouse");
		}
		if (hasAny(text, "color", "colour")) {
			add(keywords, "hue rgb hex picker swatch tint shade");
		}
		if (hasAny(text, "waypoint", "world", "xaero")) {
			add(keywords, "point marker location coordinate coords migrate transfer share send receive");
		}
	}

	private static void addSettingIntentAliases(
		StringBuilder keywords,
		String page,
		String section,
		String label,
		String description,
		String text
	) {
		if (hasAny(text, "death waypoint", "death waypoints")) {
			add(keywords, "die died dead killed kill loot grave corpse death marker last death death point deathpoint recover items respawn");
		}
		if (hasAny(label, "sort order")) {
			add(keywords, "waypoint list list order order list sort waypoints sorting alphabetical alpha abc az nearest near nearby closest proximity custom manual");
		}
		if (hasAny(label, "ui scale")) {
			add(keywords, "big bigger large larger small smaller tiny medium normal menu size ui size interface size gui scale font size text size too big too small");
		}
		if (hasAny(label, "menu background darkness")) {
			add(keywords, "dark darker darken dim dimmer backdrop background brightness transparent transparency opacity see through");
		}
		if (hasAny(label, "animations")) {
			add(keywords, "less animations fewer animations reduced motion no motion disable animations turn off animations instant snap snappy fast slow motion");
		}
		if (hasAny(label, "open waypoint menu")) {
			add(keywords, "waypoint menu waypoint list open waypoints open list waypoint screen menu key hotkey shortcut show waypoints");
		}
		if (hasAny(label, "delete all unlocked")) {
			add(keywords, "clear unlocked delete unlocked remove unlocked clear waypoints purge unlocked unlocked waypoints");
		}
		if (hasAny(section, "hide waypoints") || hasAny(label, "cycle options")) {
			add(keywords, "hide show visibility visible invisible waypoint visibility visibility mode visibility modes labels blocks cycle order");
		}
		if (hasAny(label, "toggle sneak") || hasAny(description, "toggle sneak")) {
			add(keywords, "shift crouch crouching sneak sneaking toggle sneak stay sneaking hold sneak release key cancel crawl crawling");
		}
		if (hasAny(label, "sign gui popup") || hasAny(description, "sign gui popup", "sign editor")) {
			add(keywords, "sign signs sign popup sign editor edit sign disable sign enable sign placing signs stop popup pop up popping up");
		}
		if (hasAny(label, "default label preset")) {
			add(keywords, "default preset new waypoint new waypoints label style appearance label off hidden default label");
		}
		if (hasAny(label, "block through walls", "render through walls")) {
			add(keywords, "through walls wall walls xray visible behind blocks occluded block render render through walls");
		}
		if (hasAny(label, "outline opacity")) {
			add(keywords, "outline transparent transparency opacity alpha border see through fade block outline");
		}
		if (hasAny(label, "fill opacity")) {
			add(keywords, "fill transparent transparency opacity alpha inside see through block fill");
		}
		if (hasAny(label, "outline thickness")) {
			add(keywords, "outline width border thickness thick thin block outline");
		}
		if (hasAny(label, "display mode")) {
			add(keywords, "show block label both label only block only hide hidden render in world visible visibility");
		}
		if (hasAny(label, "override label stylist")) {
			add(keywords, "per type label style use global label stylist ignore global override default label appearance");
		}
		if (hasAny(label, "label height")) {
			add(keywords, "above waypoint above head vertical height raise lower label up down move label");
		}
		if (hasAny(label, "label fade range") || hasAny(label, "fade range")) {
			add(keywords, "fade close near disappear distance hide near close range visibility");
		}
		if (hasAny(page, "quick settings") || hasAny(description, "quick override")) {
			add(keywords, "quick settings quick controls waypoint editor overrides per waypoint editor show controls hide controls");
		}
		if (hasAny(text, "hoplite")) {
			add(keywords, "hoplite uhc event server integration integrations");
		}
		if (hasAny(section, "auto supply drop") || hasAny(text, "supply drop")) {
			add(keywords, "supply drop crate drop airdrop event loot marker waypoint hoplite");
		}
		if (hasAny(section, "auto pick") || hasAny(text, "auto pick")) {
			add(keywords, "auto pick autopick pick item picked item waypoint hoplite");
		}
		if (hasAny(label, "show hidden potion effects")) {
			add(keywords, "hidden potion effects hud status effects particles hide particles show effects");
		}
		if (hasAny(label, "import from xaero", "xaero")) {
			add(keywords, "xaero xero minimap waypoint map import migrate convert old waypoints");
		}
		if (hasAny(label, "factory reset")) {
			add(keywords, "wipe delete everything delete all start over reset all data remove data uninstall clean");
		}
		if (hasAny(page, "templates") || hasAny(section, "templates")) {
			add(keywords, "template templates layout group apply rename edit delete reorder save structure");
		}
		addLabelStylistAliases(keywords, label, description, text);
	}

	private static void addLabelStylistAliases(StringBuilder keywords, String label, String description, String text) {
		if (!hasAny(text, "label", "stylist", "composer", "composition", "preview", "shape", "icon", "distance", "text")) {
			return;
		}
		if (hasAny(label, "hide when near")) {
			add(keywords, "near close close range disappear fade hide nearby too close");
		}
		if (hasAny(label, "show only when facing")) {
			add(keywords, "facing look looking aim crosshair angle point at visibility only while looking");
		}
		if (hasAny(label, "text shadow")) {
			add(keywords, "shadow drop shadow readable readability outline text contrast");
		}
		if (hasAny(label, "icon source")) {
			add(keywords, "icon initial block item source letter first letter");
		}
		if (hasAny(label, "shape type")) {
			add(keywords, "shape circle square diamond triangle marker background badge");
		}
		if (hasAny(label, "preview color", "waypoint color")) {
			add(keywords, "preview colour color sample test swatch waypoint color editor color");
		}
		if (hasAny(label, "scale", "scale all")) {
			add(keywords, "size bigger smaller grow shrink resize label size element size");
		}
		if (hasAny(label, "shorten distance")) {
			add(keywords, "short distance compact distance abbreviate abbreviated 1k 10k");
		}
		if (hasAny(label, "background", "bg opacity", "padding")) {
			add(keywords, "background bg backdrop box label box padding margin transparent opacity");
		}
	}

	private static boolean hasAny(String text, String... needles) {
		if (text == null || text.isBlank() || needles == null) {
			return false;
		}
		for (String needle : needles) {
			String normalized = SettingsSearchUtil.normalizeText(needle);
			if (!normalized.isEmpty() && text.contains(normalized)) {
				return true;
			}
		}
		return false;
	}

	private static void add(StringBuilder keywords, String words) {
		if (words != null && !words.isBlank()) {
			keywords.append(' ').append(words).append(' ');
		}
	}
}
