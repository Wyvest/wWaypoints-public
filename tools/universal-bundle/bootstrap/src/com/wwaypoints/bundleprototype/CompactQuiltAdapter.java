package com.wwaypoints.bundleprototype;

import org.quiltmc.loader.api.LanguageAdapter;
import org.quiltmc.loader.api.LanguageAdapterException;
import org.quiltmc.loader.api.ModContainer;

/** Preserves the eager bootstrap when Quilt selects the native descriptor. */
public final class CompactQuiltAdapter implements LanguageAdapter {
    public CompactQuiltAdapter() throws Exception { new CompactFabricAdapter(); }

    @Override
    public <T> T create(ModContainer mod, String value, Class<T> type)
            throws LanguageAdapterException {
        throw new LanguageAdapterException("Compact bootstrap adapter has no entrypoints");
    }
}
