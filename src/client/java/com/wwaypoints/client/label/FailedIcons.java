package com.wwaypoints.client.label;

import java.util.LinkedHashMap;
import java.util.Map;

/** Images that could not be read, kept apart from loaded textures so a failure never evicts one. */
final class FailedIcons {
	static final int MAX = 256;

	private final Map<String, Long> failures = new LinkedHashMap<>() {
		@Override
		protected boolean removeEldestEntry(Map.Entry<String, Long> eldest) {
			return size() > MAX;
		}
	};

	void add(String filename, long lastModified) {
		failures.put(filename, lastModified);
	}

	/** False once the file has changed, so it is read again. */
	boolean contains(String filename, long lastModified) {
		Long failed = failures.get(filename);
		return failed != null && failed == lastModified;
	}

	void remove(String filename) {
		failures.remove(filename);
	}

	void clear() {
		failures.clear();
	}
}
