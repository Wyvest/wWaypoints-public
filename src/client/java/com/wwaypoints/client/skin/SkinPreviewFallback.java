package com.wwaypoints.client.skin;

import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

final class SkinPreviewFallback {
    // MCHeads can return HTTP 200 with this Steve face when a real account lookup fails.
    // Even an account genuinely using Steve must take the official path in this case.
    private static final String STEVE = "9291b83e2adb2cdd2379d7b914ee1bed36b344a4f771b62fccfd8844a70bb5e4";

    private SkinPreviewFallback() { }

    static boolean matches(int[] faceAndHatArgb) {
        ByteBuffer pixels = ByteBuffer.allocate(faceAndHatArgb.length * Integer.BYTES);
        for (int pixel : faceAndHatArgb) pixels.putInt(pixel);
        try {
            return STEVE.equals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(pixels.array())));
        } catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
}
