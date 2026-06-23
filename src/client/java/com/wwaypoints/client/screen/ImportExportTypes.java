package com.wwaypoints.client.screen;

import java.nio.file.Path;

enum TargetMode {
	CURRENT_WORLD,
	ALL_WORLDS
}

record ExportTarget(TargetMode mode, String label) {
	boolean isAllWorlds() {
		return mode == TargetMode.ALL_WORLDS;
	}
}

enum FileDialogPickKind {
	PICKED,
	CANCELED,
	FAILED
}

record FileDialogPick(FileDialogPickKind kind, Path path) {
	static FileDialogPick picked(Path path) {
		return new FileDialogPick(FileDialogPickKind.PICKED, path);
	}

	static FileDialogPick canceled() {
		return new FileDialogPick(FileDialogPickKind.CANCELED, null);
	}

	static FileDialogPick failed() {
		return new FileDialogPick(FileDialogPickKind.FAILED, null);
	}

	boolean isPicked() {
		return kind == FileDialogPickKind.PICKED && path != null;
	}

	boolean isCanceled() {
		return kind == FileDialogPickKind.CANCELED;
	}
}

enum MergeConflictPolicy {
	KEEP_CURRENT,
	OVERRIDE_CONFLICTS
}
