package com.wwaypoints.client.screen;

import java.nio.file.Path;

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
		return this.kind == FileDialogPickKind.PICKED && this.path != null;
	}

	boolean isCanceled() {
		return this.kind == FileDialogPickKind.CANCELED;
	}
}
