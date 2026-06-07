package com.seeds.mmceobserver.client;

import com.google.gson.JsonObject;

public class StyleEntry {
    public final String text;
    public final String textWithoutTier;
    public final int color;
    public final String fontStyle;
    public final float scale;
    public final boolean shadow;
    public final float backgroundAlpha;
    public final int outlineColor;

    public StyleEntry(String text, int color, String fontStyle, float scale, boolean shadow, float backgroundAlpha, int outlineColor) {
        this(text, text, color, fontStyle, scale, shadow, backgroundAlpha, outlineColor);
    }

    public StyleEntry(String text, String textWithoutTier, int color, String fontStyle, float scale, boolean shadow, float backgroundAlpha, int outlineColor) {
        this.text = text;
        this.textWithoutTier = textWithoutTier;
        this.color = color;
        this.fontStyle = "normal";
        this.scale = scale;
        this.shadow = shadow;
        this.backgroundAlpha = backgroundAlpha;
        this.outlineColor = outlineColor;
    }

    public String applyFontStyle(boolean showTier) {
        return showTier ? text : textWithoutTier;
    }

    public StyleEntry withSafeOverrides(JsonObject obj) {
        int nextColor = obj.has("color") ? parseColor(readString(obj, "color", "#FFFFFF")) : color;
        boolean nextShadow = obj.has("shadow") ? obj.get("shadow").getAsBoolean() : shadow;
        return new StyleEntry(text, textWithoutTier, nextColor, "normal", scale, nextShadow, 0.0F, outlineColor);
    }

    public JsonObject toJson() {
        JsonObject obj = new JsonObject();
        obj.addProperty("text", text);
        obj.addProperty("textWithoutTier", textWithoutTier);
        obj.addProperty("color", String.format("#%06X", color & 0xFFFFFF));
        obj.addProperty("fontStyle", "normal");
        obj.addProperty("scale", scale);
        obj.addProperty("shadow", shadow);
        obj.addProperty("backgroundAlpha", backgroundAlpha);
        obj.addProperty("outlineColor", String.format("#%06X", outlineColor & 0xFFFFFF));
        return obj;
    }

    public static StyleEntry fromJson(JsonObject obj) {
        String text = readString(obj, "text", "");
        String textWithoutTier = readString(obj, "textWithoutTier", text);
        int color = parseColor(readString(obj, "color", "#FFFFFF"));
        String fontStyle = "normal";
        float scale = obj.has("scale") ? obj.get("scale").getAsFloat() : 1.0F;
        boolean shadow = !obj.has("shadow") || obj.get("shadow").getAsBoolean();
        float backgroundAlpha = 0.0F;
        int outlineColor = parseColor(readString(obj, "outlineColor", "#A855F7"));
        return new StyleEntry(text, textWithoutTier, color, fontStyle, scale, shadow, backgroundAlpha, outlineColor);
    }

    private static String readString(JsonObject obj, String key, String fallback) {
        return obj.has(key) ? obj.get(key).getAsString() : fallback;
    }

    private static int parseColor(String value) {
        String cleaned = value.trim();
        if (cleaned.startsWith("#")) {
            cleaned = cleaned.substring(1);
        }
        if (cleaned.startsWith("0x") || cleaned.startsWith("0X")) {
            cleaned = cleaned.substring(2);
        }
        return Integer.parseInt(cleaned, 16) & 0xFFFFFF;
    }
}
