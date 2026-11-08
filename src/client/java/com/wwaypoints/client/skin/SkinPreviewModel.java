package com.wwaypoints.client.skin;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** Body model metadata comes from the account profile, never from avatar pixels. */
final class SkinPreviewModel {
    private static final java.util.Map<GameProfile, java.util.Optional<String>> MODELS = new java.util.WeakHashMap<>();
    private SkinPreviewModel() { }

    static synchronized String fromProfile(GameProfile profile) {
        if (profile == null) return null;
        return MODELS.computeIfAbsent(profile, key -> java.util.Optional.ofNullable(readProfile(key))).orElse(null);
    }

    private static String readProfile(GameProfile profile) {
        //? if >=1.21.9 {
        var textures = profile.properties().get("textures");
        //?} else {
        /*var textures = profile.getProperties().get("textures");
        *///?}
        for (var property : textures) {
            //? if >=1.20.2 {
            String model = decode(property.value());
            //?} else {
            /*String model = decode(property.getValue());
            *///?}
            if (model != null) return model;
        }
        return null;
    }

    static String decode(String encoded) {
        try {
            var root = JsonParser.parseString(new String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_8)).getAsJsonObject();
            var skin = root.getAsJsonObject("textures").getAsJsonObject("SKIN");
            if (skin == null || !skin.has("url")) return null;
            if (!skin.has("metadata")) return "default";
            var metadata = skin.getAsJsonObject("metadata");
            if (!metadata.has("model")) return "default";
            String model = metadata.get("model").getAsString();
            return model.equals("slim") || model.equals("default") ? model : null;
        } catch (RuntimeException invalid) { return null; }
    }
}
