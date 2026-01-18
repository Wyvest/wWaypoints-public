package com.wwaypoints.client;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

public final class WwTagRegistry {
	private WwTagRegistry() {
	}

	public static List<WwConfig.CustomTag> tags(WwConfig cfg) {
		if (cfg == null) {
			return List.of();
		}
		if (cfg.customTags == null) {
			cfg.customTags = new ArrayList<>();
		}
		return cfg.customTags;
	}

	public static WwConfig.CustomTag getById(WwConfig cfg, String id) {
		if (cfg == null || id == null || id.isBlank()) {
			return null;
		}
		for (WwConfig.CustomTag t : tags(cfg)) {
			if (t != null && id.equals(t.id)) {
				return t;
			}
		}
		return null;
	}

	public static String nameForId(WwConfig cfg, String id) {
		WwConfig.CustomTag t = getById(cfg, id);
		if (t == null || t.name == null || t.name.isBlank()) {
			return "";
		}
		return t.name;
	}

	public static boolean existsById(WwConfig cfg, String id) {
		return getById(cfg, id) != null;
	}

	public static boolean existsByName(WwConfig cfg, String name) {
		String n = normalizeName(name);
		if (n.isEmpty()) {
			return false;
		}
		for (WwConfig.CustomTag t : tags(cfg)) {
			String tn = normalizeName(t != null ? t.name : null);
			if (!tn.isEmpty() && tn.equalsIgnoreCase(n)) {
				return true;
			}
		}
		return false;
	}

	public static String create(WwConfig cfg, String name) {
		String n = normalizeName(name);
		if (n.isEmpty()) {
			return null;
		}
		for (WwConfig.CustomTag t : tags(cfg)) {
			if (t == null) continue;
			String tn = normalizeName(t.name);
			if (!tn.isEmpty() && tn.equalsIgnoreCase(n)) {
				return t.id;
			}
		}
		WwConfig.CustomTag tag = new WwConfig.CustomTag();
		tag.id = UUID.randomUUID().toString();
		tag.name = n;
		tag.enabled = true;
		tags(cfg).add(tag);
		return tag.id;
	}

	public static boolean setEnabled(WwConfig cfg, String id, boolean enabled) {
		WwConfig.CustomTag tag = getById(cfg, id);
		if (tag == null) {
			return false;
		}
		tag.enabled = enabled;
		return true;
	}

	public static boolean rename(WwConfig cfg, String id, String newName) {
		WwConfig.CustomTag tag = getById(cfg, id);
		if (tag == null) {
			return false;
		}
		String n = normalizeName(newName);
		if (n.isEmpty()) {
			return false;
		}
		for (WwConfig.CustomTag t : tags(cfg)) {
			if (t == null || t.id == null || t.id.equals(id)) continue;
			String tn = normalizeName(t.name);
			if (!tn.isEmpty() && tn.equalsIgnoreCase(n)) {
				return false;
			}
		}
		tag.name = n;
		return true;
	}

	public static boolean delete(WwConfig cfg, String id) {
		if (cfg == null || id == null || id.isBlank()) {
			return false;
		}
		return tags(cfg).removeIf(t -> t != null && id.equals(t.id));
	}

	public static void sanitize(WwConfig cfg) {
		if (cfg == null) {
			return;
		}
		if (cfg.customTags == null) {
			cfg.customTags = new ArrayList<>();
			return;
		}

		Set<String> seenIds = new HashSet<>();
		Set<String> seenNamesLower = new HashSet<>();
		List<WwConfig.CustomTag> cleaned = new ArrayList<>();
		for (WwConfig.CustomTag t : cfg.customTags) {
			if (t == null) continue;
			String id = t.id != null ? t.id.trim() : "";
			String name = normalizeName(t.name);
			if (id.isEmpty() || name.isEmpty()) {
				continue;
			}
			String lower = name.toLowerCase(Locale.ROOT);
			if (!seenIds.add(id) || !seenNamesLower.add(lower)) {
				continue;
			}
			t.id = id;
			t.name = name;
			cleaned.add(t);
		}
		cfg.customTags.clear();
		cfg.customTags.addAll(cleaned);
	}

	private static String normalizeName(String name) {
		if (name == null) {
			return "";
		}
		String trimmed = name.trim();
		if (trimmed.isEmpty()) {
			return "";
		}
		return trimmed.replaceAll("\\s+", " ");
	}
}
