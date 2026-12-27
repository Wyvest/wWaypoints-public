package com.wwaypoints.client.screen;

import java.awt.HeadlessException;
import java.io.File;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;

/** Swing never asks before replacing a file, so confirm the final name, including its extension, here. */
final class SaveFileChooser extends JFileChooser {
	private final String extension;
	private boolean replaceConfirmed;

	SaveFileChooser(String extension) throws HeadlessException {
		this.extension = extension;
	}

	FileDialogPick pick() {
		return FileDialogPick.picked(getSelectedFile().toPath(), replaceConfirmed);
	}

	@Override
	public void approveSelection() {
		File selected = getSelectedFile();
		if (getDialogType() == SAVE_DIALOG && selected != null) {
			File output = ExportFileUtil.ensureExtension(selected.toPath(), extension).toFile();
			replaceConfirmed = output.exists();
			if (replaceConfirmed && JOptionPane.showConfirmDialog(this,
				output.getName() + " already exists. Do you want to replace it?", getDialogTitle(),
				JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
				return;
			}
			setSelectedFile(output);
		}
		super.approveSelection();
	}
}
