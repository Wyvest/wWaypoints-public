package com.wwaypoints.client.screen;

import com.wwaypoints.client.label.compose.LabelComposition;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntFunction;

final class SettingsComposerSelectionModel {
	private SettingsComposerSelectionModel() {
	}

	static List<String> kinds(LabelComposition comp) {
		List<String> ordered = new ArrayList<>();
		if (comp == null) {
			return ordered;
		}
		if (comp.layerOrder == null) {
			comp.layerOrder = new ArrayList<>();
		}
		for (String kind : comp.layerOrder) {
			if (comp.elementForKind(kind) != null && !ordered.contains(kind)) {
				ordered.add(kind);
			}
		}
		if (comp.icon != null && !ordered.contains("icon")) {
			ordered.add("icon");
		}
		if (comp.text != null && !ordered.contains("text")) {
			ordered.add("text");
		}
		if (comp.distance != null && !ordered.contains("distance")) {
			ordered.add("distance");
		}
		if (comp.shape != null && !ordered.contains("shape")) {
			ordered.add("shape");
		}
		comp.layerOrder.clear();
		comp.layerOrder.addAll(ordered);
		return ordered;
	}

	static String label(String kind) {
		return switch (kind) {
			case "icon" -> "Icon";
			case "text" -> "Text";
			case "distance" -> "Distance";
			case "shape" -> "Shape";
			default -> "Element";
		};
	}

	static int index(String kind) {
		return switch (kind) {
			case "icon" -> 0;
			case "text" -> 1;
			case "distance" -> 2;
			case "shape" -> 3;
			default -> -1;
		};
	}

	static String kindForIndex(int idx) {
		return switch (idx) {
			case 0 -> "icon";
			case 1 -> "text";
			case 2 -> "distance";
			case 3 -> "shape";
			default -> "";
		};
	}

	static String layerKindAtRow(List<String> kinds, int displayIdx) {
		return displayIdx >= 0 && displayIdx < kinds.size() ? kinds.get(kinds.size() - 1 - displayIdx) : "";
	}

	static int dataIdxFromDisplay(List<String> kinds, int displayIdx) {
		return kinds.isEmpty() ? 0 : Mth.clamp(kinds.size() - 1 - displayIdx, 0, kinds.size() - 1);
	}

	static void clear(LinkedHashSet<String> selection, SelectedKind selectedKind) {
		selection.clear();
		selectedKind.value = "";
	}

	static void single(LinkedHashSet<String> selection, SelectedKind selectedKind, String kind) {
		selection.clear();
		if (kind != null && !kind.isEmpty()) {
			selection.add(kind);
			selectedKind.value = kind;
		} else {
			selectedKind.value = "";
		}
	}

	static void toggle(LinkedHashSet<String> selection, SelectedKind selectedKind, String kind) {
		if (kind != null && !kind.isEmpty()) {
			if (selection.contains(kind)) {
				selection.remove(kind);
			} else {
				selection.add(kind);
			}
			selectedKind.value = primary(selection);
		}
	}

	static void add(LinkedHashSet<String> selection, SelectedKind selectedKind, String kind) {
		if (kind != null && !kind.isEmpty()) {
			selection.add(kind);
			if (selectedKind.value.isEmpty()) {
				selectedKind.value = kind;
			}
		}
	}

	static boolean contains(LinkedHashSet<String> selection, String kind) {
		return kind != null && !kind.isEmpty() && selection.contains(kind);
	}

	static String primary(LinkedHashSet<String> selection) {
		return selection.isEmpty() ? "" : selection.iterator().next();
	}

	static int[] bounds(float[] precise) {
		if (precise == null) {
			return null;
		}
		int minX = (int)Math.floor(precise[0]);
		int minY = (int)Math.floor(precise[1]);
		int maxX = (int)Math.ceil(precise[0] + precise[2]);
		int maxY = (int)Math.ceil(precise[1] + precise[3]);
		return new int[]{minX, minY, Math.max(1, maxX - minX), Math.max(1, maxY - minY)};
	}

	static float[] boundsF(
		LinkedHashSet<String> selection,
		float[] screenXF,
		float[] screenYF,
		float[] screenWF,
		float[] screenHF
	) {
		if (selection.isEmpty()) {
			return null;
		}
		float minX = Float.POSITIVE_INFINITY;
		float minY = Float.POSITIVE_INFINITY;
		float maxX = Float.NEGATIVE_INFINITY;
		float maxY = Float.NEGATIVE_INFINITY;
		boolean any = false;
		for (String kind : selection) {
			int idx = index(kind);
			if (idx >= 0 && screenWF[idx] > 0.0F && screenHF[idx] > 0.0F) {
				any = true;
				minX = Math.min(minX, screenXF[idx]);
				minY = Math.min(minY, screenYF[idx]);
				maxX = Math.max(maxX, screenXF[idx] + screenWF[idx]);
				maxY = Math.max(maxY, screenYF[idx] + screenHF[idx]);
			}
		}
		return !any ? null : new float[]{minX, minY, Math.max(0.001F, maxX - minX), Math.max(0.001F, maxY - minY)};
	}

	static String commitMarquee(
		int[] marqueeRect,
		float[] screenXF,
		float[] screenYF,
		float[] screenWF,
		float[] screenHF,
		boolean additive,
		Set<String> baseline,
		LinkedHashSet<String> selection,
		IntFunction<String> kindForIndex
	) {
		if (marqueeRect == null) {
			return primary(selection);
		}
		int mx0 = marqueeRect[0];
		int my0 = marqueeRect[1];
		LinkedHashSet<String> hits = new LinkedHashSet<>();

		for (int i = 0; i < 4; i++) {
			if (screenWF[i] > 0.0F && screenHF[i] > 0.0F) {
				float ex0 = screenXF[i];
				float ey0 = screenYF[i];
				if (SettingsComposerCanvasModel.rectsOverlap(ex0, ey0, screenWF[i], screenHF[i], mx0, my0, marqueeRect[2], marqueeRect[3])) {
					hits.add(kindForIndex.apply(i));
				}
			}
		}

		selection.clear();
		if (additive) {
			selection.addAll(baseline);

			for (String k : hits) {
				if (baseline.contains(k)) {
					selection.remove(k);
				} else {
					selection.add(k);
				}
			}
		} else {
			selection.addAll(hits);
		}

		return primary(selection);
	}

	static final class SelectedKind {
		String value;

		SelectedKind(String value) {
			this.value = value != null ? value : "";
		}
	}
}







