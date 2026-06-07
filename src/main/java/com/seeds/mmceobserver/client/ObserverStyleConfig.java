package com.seeds.mmceobserver.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.seeds.mmceobserver.MMCEObserver;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

public class ObserverStyleConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final int OUTLINE_INPUT = 0x22C55E;
    private static final int OUTLINE_OUTPUT = 0xEF4444;
    private static final int OUTLINE_NEUTRAL = 0xA855F7;
    private static final float DEFAULT_SCALE = 1.0F;
    private static final float DEFAULT_BACKGROUND_ALPHA = 0.0F;

    private final File configFile;
    private final Map<String, Map<String, StyleEntry>> labels = new LinkedHashMap<>();
    private int renderDistance = 16;
    private boolean throughWalls = true;
    private int maxLabels = 256;

    public ObserverStyleConfig(File configDir) {
        this.configFile = new File(new File(configDir, MMCEObserver.MODID), "styles.json");
    }

    public void load() {
        labels.clear();
        loadDefaults();

        if (!configFile.isFile()) {
            writeDefaultConfig();
            return;
        }

        try (InputStreamReader reader = new InputStreamReader(new java.io.FileInputStream(configFile), StandardCharsets.UTF_8)) {
            JsonObject root = new JsonParser().parse(reader).getAsJsonObject();
            renderDistance = readInt(root, "renderDistance", renderDistance);
            throughWalls = readBoolean(root, "throughWalls", throughWalls);
            maxLabels = readInt(root, "maxLabels", maxLabels);

            JsonObject labelRoot = root.getAsJsonObject("labels");
            if (labelRoot != null) {
                applySafeOverrides(labelRoot);
            }
            writeDefaultConfig();
        } catch (Exception ex) {
            MMCEObserver.logger.warn("Failed to load MMCEObserver styles.json, using built-in defaults.", ex);
            labels.clear();
            loadDefaults();
            writeDefaultConfig();
        }
    }

    public boolean isThroughWalls() {
        return throughWalls;
    }

    public int getMaxLabels() {
        return MathHelper.clamp(maxLabels, 1, 4096);
    }

    public StyleEntry findStyle(IBlockState state) {
        ResourceLocation registryName = state.getBlock().getRegistryName();
        if (registryName == null) {
            return null;
        }

        Map<String, StyleEntry> variants = labels.get(registryName.toString());
        if (variants == null) {
            return null;
        }

        String variant = getVariantName(state);
        StyleEntry style = variants.get(variant);
        if (style != null) {
            return style;
        }
        return variants.get("default");
    }

    private void applySafeOverrides(JsonObject labelRoot) {
        for (Map.Entry<String, JsonElement> blockEntry : labelRoot.entrySet()) {
            Map<String, StyleEntry> defaultVariants = labels.get(blockEntry.getKey());
            if (defaultVariants == null || !blockEntry.getValue().isJsonObject()) {
                continue;
            }

            JsonObject byVariant = blockEntry.getValue().getAsJsonObject();
            for (Map.Entry<String, JsonElement> variantEntry : byVariant.entrySet()) {
                StyleEntry defaultStyle = defaultVariants.get(variantEntry.getKey());
                if (defaultStyle == null || !variantEntry.getValue().isJsonObject()) {
                    continue;
                }
                defaultVariants.put(variantEntry.getKey(), defaultStyle.withSafeOverrides(variantEntry.getValue().getAsJsonObject()));
            }
        }
    }

    private static String getVariantName(IBlockState state) {
        String size = getNamedPropertyValue(state, "size");
        if (size != null) {
            return size;
        }
        String type = getNamedPropertyValue(state, "type");
        if (type != null) {
            return type;
        }
        String variant = getNamedPropertyValue(state, "variant");
        if (variant != null) {
            return variant;
        }
        return "default";
    }

    private static String getNamedPropertyValue(IBlockState state, String propertyName) {
        for (Map.Entry<IProperty<?>, Comparable<?>> entry : state.getProperties().entrySet()) {
            if (propertyName.equals(entry.getKey().getName())) {
                Comparable<?> value = entry.getValue();
                if (value instanceof IStringSerializable) {
                    return ((IStringSerializable) value).getName();
                }
                return String.valueOf(value);
            }
        }
        return null;
    }

    private void writeDefaultConfig() {
        File parent = configFile.getParentFile();
        if (!parent.isDirectory() && !parent.mkdirs()) {
            MMCEObserver.logger.warn("Failed to create config directory: {}", parent);
            return;
        }

        JsonObject root = new JsonObject();
        root.addProperty("renderDistance", renderDistance);
        root.addProperty("throughWalls", throughWalls);
        root.addProperty("maxLabels", maxLabels);

        JsonObject labelRoot = new JsonObject();
        for (Map.Entry<String, Map<String, StyleEntry>> blockEntry : labels.entrySet()) {
            JsonObject byVariant = new JsonObject();
            for (Map.Entry<String, StyleEntry> variantEntry : blockEntry.getValue().entrySet()) {
                byVariant.add(variantEntry.getKey(), variantEntry.getValue().toJson());
            }
            labelRoot.add(blockEntry.getKey(), byVariant);
        }
        root.add("labels", labelRoot);

        try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(configFile), StandardCharsets.UTF_8)) {
            GSON.toJson(root, writer);
        } catch (Exception ex) {
            MMCEObserver.logger.warn("Failed to write default MMCEObserver styles.json.", ex);
        }
    }

    private static int readInt(JsonObject root, String key, int fallback) {
        return root.has(key) ? root.get(key).getAsInt() : fallback;
    }

    private static boolean readBoolean(JsonObject root, String key, boolean fallback) {
        return root.has(key) ? root.get(key).getAsBoolean() : fallback;
    }

    private void addTiered(String registryName, String resourceName, String direction, int textColor, int outlineColor, boolean hasVacuum, boolean hasUltimate) {
        Map<String, StyleEntry> map = new LinkedHashMap<>();
        addTier(map, "tiny", 1, resourceName, direction, textColor, outlineColor);
        addTier(map, "small", 2, resourceName, direction, textColor, outlineColor);
        addTier(map, "normal", 3, resourceName, direction, textColor, outlineColor);
        addTier(map, "reinforced", 4, resourceName, direction, textColor, outlineColor);
        addTier(map, "big", 5, resourceName, direction, textColor, outlineColor);
        addTier(map, "huge", 6, resourceName, direction, textColor, outlineColor);
        addTier(map, "ludicrous", 7, resourceName, direction, textColor, outlineColor);
        if (hasVacuum) {
            addTier(map, "vacuum", 8, resourceName, direction, textColor, outlineColor);
        }
        if (hasUltimate) {
            addTier(map, "ultimate", 8, resourceName, direction, textColor, outlineColor);
        }
        labels.put(registryName, map);
    }

    private void addTier(Map<String, StyleEntry> map, String variant, int level, String resourceName, String direction, int textColor, int outlineColor) {
        map.put(variant, style(level + "\u7ea7" + resourceName + "\n" + direction, resourceName + "\n" + direction, textColor, outlineColor));
    }

    private void addTypeLevels(String registryName, String resourceName, int textColor) {
        Map<String, StyleEntry> map = new LinkedHashMap<>();
        map.put("normal", style("1\u7ea7" + resourceName, resourceName, textColor, OUTLINE_NEUTRAL));
        map.put("reinforced", style("2\u7ea7" + resourceName, resourceName, textColor, OUTLINE_NEUTRAL));
        map.put("elite", style("3\u7ea7" + resourceName, resourceName, textColor, OUTLINE_NEUTRAL));
        map.put("super", style("4\u7ea7" + resourceName, resourceName, textColor, OUTLINE_NEUTRAL));
        map.put("ultimate", style("5\u7ea7" + resourceName, resourceName, textColor, OUTLINE_NEUTRAL));
        labels.put(registryName, map);
    }

    private void addDefault(String registryName, String text, int textColor, int outlineColor) {
        Map<String, StyleEntry> map = new LinkedHashMap<>();
        map.put("default", style(text, textColor, outlineColor));
        labels.put(registryName, map);
    }

    private void addVariantIO(String registryName, String resourceName, int inputColor, int outputColor) {
        Map<String, StyleEntry> map = new LinkedHashMap<>();
        map.put("input", style(resourceName + "\n\u8f93\u5165", inputColor, OUTLINE_INPUT));
        map.put("output", style(resourceName + "\n\u8f93\u51fa", outputColor, OUTLINE_OUTPUT));
        labels.put(registryName, map);
    }

    private StyleEntry style(String text, int textColor, int outlineColor) {
        return new StyleEntry(text, textColor, "normal", DEFAULT_SCALE, true, DEFAULT_BACKGROUND_ALPHA, outlineColor);
    }

    private StyleEntry style(String text, String textWithoutTier, int textColor, int outlineColor) {
        return new StyleEntry(text, textWithoutTier, textColor, "normal", DEFAULT_SCALE, true, DEFAULT_BACKGROUND_ALPHA, outlineColor);
    }

    private void loadDefaults() {
        addTiered("modularmachinery:blockinputbus", "\u7269\u54c1", "\u8f93\u5165", 0x55D6FF, OUTLINE_INPUT, false, false);
        addTiered("modularmachinery:blockoutputbus", "\u7269\u54c1", "\u8f93\u51fa", 0xFFC857, OUTLINE_OUTPUT, false, false);
        addTiered("modularmachinery:blockfluidinputhatch", "\u6db2\u4f53", "\u8f93\u5165", 0x2DD4BF, OUTLINE_INPUT, true, false);
        addTiered("modularmachinery:blockfluidoutputhatch", "\u6db2\u4f53", "\u8f93\u51fa", 0x38BDF8, OUTLINE_OUTPUT, true, false);
        addTiered("modularmachinery:blockenergyinputhatch", "\u80fd\u6e90", "\u8f93\u5165", 0xF87171, OUTLINE_INPUT, false, true);
        addTiered("modularmachinery:blockenergyoutputhatch", "\u80fd\u6e90", "\u8f93\u51fa", 0xFBBF24, OUTLINE_OUTPUT, false, true);

        Map<String, StyleEntry> smart = new LinkedHashMap<>();
        smart.put("number", style("\u667a\u80fd\u63a5\u53e3", 0xC084FC, OUTLINE_NEUTRAL));
        smart.put("string", style("\u667a\u80fd\u63a5\u53e3", 0xD8B4FE, OUTLINE_NEUTRAL));
        labels.put("modularmachinery:blocksmartinterface", smart);
        addTypeLevels("modularmachinery:blockparallelcontroller", "\u5e76\u884c\u63a7\u5236\u5668", 0xA3E635);
        addTypeLevels("modularmachinery:blockupgradebus", "\u5347\u7ea7\u603b\u7ebf", 0xF472B6);

        addDefault("modularmachinery:blockwillproviderinput", "\u610f\u5fd7\n\u8f93\u5165", 0xEF4444, OUTLINE_INPUT);
        addDefault("modularmachinery:blockwillprovideroutput", "\u610f\u5fd7\n\u8f93\u51fa", 0xF97316, OUTLINE_OUTPUT);
        addDefault("modularmachinery:blocklifeessenceproviderinput", "\u751f\u547d\u6e90\u8d28\n\u8f93\u5165", 0xDC2626, OUTLINE_INPUT);
        addDefault("modularmachinery:blocklifeessenceprovideroutput", "\u751f\u547d\u6e90\u8d28\n\u8f93\u51fa", 0xFB7185, OUTLINE_OUTPUT);
        addDefault("modularmachinery:blockaspectproviderinput", "\u6e90\u8d28\n\u8f93\u5165", 0xA78BFA, OUTLINE_INPUT);
        addDefault("modularmachinery:blockaspectprovideroutput", "\u6e90\u8d28\n\u8f93\u51fa", 0xC4B5FD, OUTLINE_OUTPUT);
        addDefault("modularmachinery:blockgridproviderinput", "GP\n\u8f93\u5165", 0x22C55E, OUTLINE_INPUT);
        addDefault("modularmachinery:blockgridprovideroutput", "GP\n\u8f93\u51fa", 0x86EFAC, OUTLINE_OUTPUT);
        addDefault("modularmachinery:blockstarlightproviderinput", "\u661f\u80fd\n\u8f93\u5165", 0x60A5FA, OUTLINE_INPUT);
        addDefault("modularmachinery:blockstarlightprovideroutput", "\u661f\u80fd\n\u8f93\u51fa", 0x93C5FD, OUTLINE_OUTPUT);
        addDefault("modularmachinery:blockconstellationprovider", "\u661f\u5ea7\u68c0\u6d4b", 0x818CF8, OUTLINE_NEUTRAL);
        addDefault("modularmachinery:blockauraproviderinput", "\u7075\u6c14\n\u8f93\u5165", 0x34D399, OUTLINE_INPUT);
        addDefault("modularmachinery:blockauraprovideroutput", "\u7075\u6c14\n\u8f93\u51fa", 0x6EE7B7, OUTLINE_OUTPUT);
        addDefault("modularmachinery:blockrainbowprovider", "\u5f69\u8679\n\u8f93\u5165", 0xF0ABFC, OUTLINE_INPUT);
        addDefault("modularmachinery:blockmanaproviderinput", "\u9b54\u529b\n\u8f93\u5165", 0x38BDF8, OUTLINE_INPUT);
        addDefault("modularmachinery:blockmanaprovideroutput", "\u9b54\u529b\n\u8f93\u51fa", 0x0EA5E9, OUTLINE_OUTPUT);
        addDefault("modularmachinery:blockimpetusproviderinput", "\u5143\u52a8\n\u8f93\u5165", 0xFDE047, OUTLINE_INPUT);
        addDefault("modularmachinery:blockimpetusprovideroutput", "\u5143\u52a8\n\u8f93\u51fa", 0xFACC15, OUTLINE_OUTPUT);

        addDefault("modularmachinery:blockmeiteminputbus", "ME\u7269\u54c1\n\u8f93\u5165", 0x55D6FF, OUTLINE_INPUT);
        addDefault("modularmachinery:blockmeitemoutputbus", "ME\u7269\u54c1\n\u8f93\u51fa", 0xFFC857, OUTLINE_OUTPUT);
        addDefault("modularmachinery:blockmefluidinputbus", "ME\u6db2\u4f53\n\u8f93\u5165", 0x2DD4BF, OUTLINE_INPUT);
        addDefault("modularmachinery:blockmefluidoutputbus", "ME\u6db2\u4f53\n\u8f93\u51fa", 0x38BDF8, OUTLINE_OUTPUT);
        addDefault("modularmachinery:blockmepatternprovider", "ME\u6837\u677f", 0xF9A8D4, OUTLINE_NEUTRAL);

        addDefault("modularmachineryaddons:blockfluxproviderinput", "\u5492\u6ce2\n\u8f93\u5165", 0xA78BFA, OUTLINE_INPUT);
        addDefault("modularmachineryaddons:blockfluxprovideroutput", "\u5492\u6ce2\n\u8f93\u51fa", 0xC084FC, OUTLINE_OUTPUT);
        addDefault("modularmachineryaddons:blockmeteorprovideroutput", "\u5760\u661f\n\u8f93\u51fa", 0xF97316, OUTLINE_OUTPUT);
        addDefault("modularmachineryaddons:blockwillmultichunkproviderinput", "\u610f\u5fd7\n\u8f93\u5165", 0xEF4444, OUTLINE_INPUT);
        addDefault("modularmachineryaddons:blockwillmultichunkprovideroutput", "\u610f\u5fd7\n\u8f93\u51fa", 0xF97316, OUTLINE_OUTPUT);
        addDefault("modularmachineryaddons:blockdimensionproviderinput", "\u7ef4\u5ea6\n\u8f93\u5165", 0x818CF8, OUTLINE_INPUT);
        addDefault("modularmachineryaddons:blockbiomeproviderinput", "\u7fa4\u7cfb\n\u8f93\u5165", 0x84CC16, OUTLINE_INPUT);
        addDefault("modularmachineryaddons:blockvisproviderinput", "\u9b54\u529b\n\u8f93\u5165", 0x38BDF8, OUTLINE_INPUT);
        addDefault("modularmachineryaddons:blockvisprovideroutput", "\u9b54\u529b\n\u8f93\u51fa", 0x0EA5E9, OUTLINE_OUTPUT);
        addDefault("modularmachineryaddons:blockmeessentiainputbus", "ME\u6e90\u8d28\n\u8f93\u5165", 0xA78BFA, OUTLINE_INPUT);
        addDefault("modularmachineryaddons:blockmeessentiaoutputbus", "ME\u6e90\u8d28\n\u8f93\u51fa", 0xC4B5FD, OUTLINE_OUTPUT);

        addDefault("gugu-utils:environmenthatch", "\u73af\u5883\u4f20\u611f", 0xA7F3D0, OUTLINE_NEUTRAL);
        addDefault("gugu-utils:energyoutputport", "\u80fd\u6e90\u7aef\u53e3\n\u8f93\u51fa", 0xFBBF24, OUTLINE_OUTPUT);
        addVariantIO("gugu-utils:aspecthatch", "\u6e90\u8d28", 0xA78BFA, 0xC4B5FD);
        addVariantIO("gugu-utils:sparkmanahatch", "\u9b54\u529b", 0x38BDF8, 0x0EA5E9);

        addDefault("whimcraft:blockmeaspectinputbus", "GU-ME\u6e90\u8d28\n\u8f93\u5165", 0xA78BFA, OUTLINE_INPUT);
        addDefault("whimcraft:blockmeaspectoutputbus", "GU-ME\u6e90\u8d28\n\u8f93\u51fa", 0xC4B5FD, OUTLINE_OUTPUT);
        addDefault("whimcraft:blockmeaspectinputbusmmce", "MC-ME\u6e90\u8d28\n\u8f93\u5165", 0xA78BFA, OUTLINE_INPUT);
        addDefault("whimcraft:blockmeaspectoutputbusmmce", "MC-ME\u6e90\u8d28\n\u8f93\u51fa", 0xC4B5FD, OUTLINE_OUTPUT);
    }
}
