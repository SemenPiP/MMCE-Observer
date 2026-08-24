package com.seeds.mmceobserver.common;

import com.seeds.mmceobserver.MMCEObserver;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nullable;
import java.util.List;

public class ItemObserverGoggles extends Item {
    private static final String RANGE_TAG = "Range";
    private static final String FUNCTIONAL_HATCH_OBSERVER_TAG = "FunctionalHatchObserver";
    private static final String SHOW_TIER_TAG = "ShowTier";
    private static final String TEXT_MODE_TAG = "TextMode";
    private static final String CONTROLLER_PANEL_TAG = "ControllerPanel";
    private static final String CONTROLLER_PANEL_RANGE_TAG = "ControllerPanelRange";
    private static final String CONTROLLER_PANEL_LIMIT_TAG = "ControllerPanelLimit";
    public static final int TEXT_MODE_SHOW_TIER = 0;
    public static final int TEXT_MODE_HIDE_TIER = 1;
    public static final int TEXT_MODE_HIDE_TEXT = 2;
    private static final int DEFAULT_RANGE = 16;
    private static final int DEFAULT_CONTROLLER_PANEL_RANGE = 16;
    private static final int DEFAULT_CONTROLLER_PANEL_LIMIT = 0;
    private static final int[] RANGES = {16, 24, 32, 40, 48};
    private static final int[] CONTROLLER_PANEL_RANGES = {4, 8, 12, 16, 24};
    private static final int[] CONTROLLER_PANEL_LIMITS = {1, 2, 4, 6, 8, 10, 12, 16, 20, 30, 0};

    public ItemObserverGoggles() {
        setRegistryName(MMCEObserver.MODID, "observer_goggles");
        setTranslationKey(MMCEObserver.MODID + ".observer_goggles");
        setMaxStackSize(1);
        setCreativeTab(MMCEObserver.creativeTab());
    }

    @Override
    public boolean isValidArmor(ItemStack stack, EntityEquipmentSlot armorType, Entity entity) {
        return armorType == EntityEquipmentSlot.HEAD;
    }

    @Nullable
    @Override
    public EntityEquipmentSlot getEquipmentSlot(ItemStack stack) {
        return EntityEquipmentSlot.HEAD;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World worldIn, EntityPlayer playerIn, EnumHand handIn) {
        ItemStack held = playerIn.getHeldItem(handIn);
        if (handIn == EnumHand.MAIN_HAND && playerIn.isSneaking()) {
            if (worldIn.isRemote) {
                MMCEObserver.proxy.openGogglesSettings(playerIn);
            }
            return new ActionResult<>(EnumActionResult.SUCCESS, held);
        }

        ItemStack head = playerIn.getItemStackFromSlot(EntityEquipmentSlot.HEAD);
        if (head.isEmpty()) {
            if (!worldIn.isRemote) {
                ItemStack equipped = held.copy();
                equipped.setCount(1);
                playerIn.setItemStackToSlot(EntityEquipmentSlot.HEAD, equipped);
                held.shrink(1);
            }
            return new ActionResult<>(EnumActionResult.SUCCESS, held);
        }
        return new ActionResult<>(EnumActionResult.PASS, held);
    }

    public static int getRange(ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() != MMCEObserver.OBSERVER_GOGGLES || !stack.hasTagCompound()) {
            return DEFAULT_RANGE;
        }
        return normalizeRange(stack.getTagCompound().getInteger(RANGE_TAG));
    }

    public static int[] getAllowedRanges() {
        return RANGES.clone();
    }

    public static boolean shouldShowFunctionalHatches(ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() != MMCEObserver.OBSERVER_GOGGLES || !stack.hasTagCompound()) {
            return true;
        }
        NBTTagCompound tag = stack.getTagCompound();
        return !tag.hasKey(FUNCTIONAL_HATCH_OBSERVER_TAG) || tag.getBoolean(FUNCTIONAL_HATCH_OBSERVER_TAG);
    }

    public static int cycleRange(ItemStack stack) {
        int next = nextRange(getRange(stack));
        setRange(stack, next);
        return next;
    }

    public static boolean cycleWornRange(EntityPlayer player) {
        ItemStack head = player.getItemStackFromSlot(EntityEquipmentSlot.HEAD);
        if (head.isEmpty() || head.getItem() != MMCEObserver.OBSERVER_GOGGLES) {
            return false;
        }
        notifyRange(player, cycleRange(head));
        return true;
    }

    public static boolean shouldShowTier(ItemStack stack) {
        return getTextMode(stack) == TEXT_MODE_SHOW_TIER;
    }

    public static boolean shouldRenderText(ItemStack stack) {
        return getTextMode(stack) != TEXT_MODE_HIDE_TEXT;
    }

    public static int getTextMode(ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() != MMCEObserver.OBSERVER_GOGGLES || !stack.hasTagCompound()) {
            return TEXT_MODE_SHOW_TIER;
        }
        NBTTagCompound tag = stack.getTagCompound();
        if (tag.hasKey(TEXT_MODE_TAG)) {
            return normalizeTextMode(tag.getInteger(TEXT_MODE_TAG));
        }
        if (tag.hasKey(SHOW_TIER_TAG) && !tag.getBoolean(SHOW_TIER_TAG)) {
            return TEXT_MODE_HIDE_TIER;
        }
        return TEXT_MODE_SHOW_TIER;
    }

    public static int cycleTextMode(ItemStack stack) {
        int next = nextTextMode(getTextMode(stack));
        setTextMode(stack, next);
        return next;
    }

    public static boolean cycleHeldTextMode(EntityPlayer player) {
        ItemStack held = player.getHeldItemMainhand();
        if (held.isEmpty() || held.getItem() != MMCEObserver.OBSERVER_GOGGLES) {
            return false;
        }
        notifyTextMode(player, cycleTextMode(held));
        return true;
    }

    public static boolean shouldShowControllerPanel(ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() != MMCEObserver.OBSERVER_GOGGLES || !stack.hasTagCompound()) {
            return true;
        }
        NBTTagCompound tag = stack.getTagCompound();
        return !tag.hasKey(CONTROLLER_PANEL_TAG) || tag.getBoolean(CONTROLLER_PANEL_TAG);
    }

    public static boolean toggleControllerPanel(ItemStack stack) {
        boolean enabled = !shouldShowControllerPanel(stack);
        setControllerPanel(stack, enabled);
        return enabled;
    }

    public static boolean toggleHeldControllerPanel(EntityPlayer player) {
        ItemStack held = player.getHeldItemMainhand();
        if (held.isEmpty() || held.getItem() != MMCEObserver.OBSERVER_GOGGLES) {
            return false;
        }
        notifyControllerPanel(player, toggleControllerPanel(held));
        return true;
    }

    public static int getControllerPanelRange(ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() != MMCEObserver.OBSERVER_GOGGLES || !stack.hasTagCompound()) {
            return DEFAULT_CONTROLLER_PANEL_RANGE;
        }
        return normalizeControllerPanelRange(stack.getTagCompound().getInteger(CONTROLLER_PANEL_RANGE_TAG));
    }

    public static int[] getAllowedControllerPanelRanges() {
        return CONTROLLER_PANEL_RANGES.clone();
    }

    public static int getControllerPanelLimit(ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() != MMCEObserver.OBSERVER_GOGGLES || !stack.hasTagCompound()) {
            return DEFAULT_CONTROLLER_PANEL_LIMIT;
        }
        return normalizeControllerPanelLimit(stack.getTagCompound().getInteger(CONTROLLER_PANEL_LIMIT_TAG));
    }

    public static int[] getAllowedControllerPanelLimits() {
        return CONTROLLER_PANEL_LIMITS.clone();
    }

    public static int cycleControllerPanelRange(ItemStack stack) {
        int next = nextControllerPanelRange(getControllerPanelRange(stack));
        setControllerPanelRange(stack, next);
        return next;
    }

    public static boolean cycleHeldControllerPanelRange(EntityPlayer player) {
        ItemStack held = player.getHeldItemMainhand();
        if (held.isEmpty() || held.getItem() != MMCEObserver.OBSERVER_GOGGLES) {
            return false;
        }
        notifyControllerPanelRange(player, cycleControllerPanelRange(held));
        return true;
    }

    public static boolean applySettings(ItemStack stack, boolean functionalHatchObserver, int range, int textMode, boolean controllerPanel, int controllerPanelRange, int controllerPanelLimit) {
        if (stack.isEmpty() || stack.getItem() != MMCEObserver.OBSERVER_GOGGLES) {
            return false;
        }
        setFunctionalHatchObserver(stack, functionalHatchObserver);
        setRange(stack, range);
        setTextMode(stack, textMode);
        setControllerPanel(stack, controllerPanel);
        setControllerPanelRange(stack, controllerPanelRange);
        setControllerPanelLimit(stack, controllerPanelLimit);
        return true;
    }

    private static void setRange(ItemStack stack, int range) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) {
            tag = new NBTTagCompound();
            stack.setTagCompound(tag);
        }
        tag.setInteger(RANGE_TAG, normalizeRange(range));
    }

    private static void setFunctionalHatchObserver(ItemStack stack, boolean enabled) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) {
            tag = new NBTTagCompound();
            stack.setTagCompound(tag);
        }
        tag.setBoolean(FUNCTIONAL_HATCH_OBSERVER_TAG, enabled);
    }

    private static int nextRange(int current) {
        for (int i = 0; i < RANGES.length; i++) {
            if (RANGES[i] == current) {
                return RANGES[(i + 1) % RANGES.length];
            }
        }
        return RANGES[0];
    }

    private static int normalizeRange(int range) {
        for (int allowed : RANGES) {
            if (allowed == range) {
                return allowed;
            }
        }
        return DEFAULT_RANGE;
    }

    private static int nextControllerPanelRange(int current) {
        for (int i = 0; i < CONTROLLER_PANEL_RANGES.length; i++) {
            if (CONTROLLER_PANEL_RANGES[i] == current) {
                return CONTROLLER_PANEL_RANGES[(i + 1) % CONTROLLER_PANEL_RANGES.length];
            }
        }
        return CONTROLLER_PANEL_RANGES[0];
    }

    private static int normalizeControllerPanelRange(int range) {
        for (int allowed : CONTROLLER_PANEL_RANGES) {
            if (allowed == range) {
                return allowed;
            }
        }
        return DEFAULT_CONTROLLER_PANEL_RANGE;
    }

    private static int normalizeControllerPanelLimit(int limit) {
        for (int allowed : CONTROLLER_PANEL_LIMITS) {
            if (allowed == limit) {
                return allowed;
            }
        }
        return DEFAULT_CONTROLLER_PANEL_LIMIT;
    }

    private static int nextTextMode(int current) {
        if (current == TEXT_MODE_SHOW_TIER) {
            return TEXT_MODE_HIDE_TIER;
        }
        if (current == TEXT_MODE_HIDE_TIER) {
            return TEXT_MODE_HIDE_TEXT;
        }
        return TEXT_MODE_SHOW_TIER;
    }

    private static int normalizeTextMode(int textMode) {
        if (textMode == TEXT_MODE_HIDE_TIER || textMode == TEXT_MODE_HIDE_TEXT) {
            return textMode;
        }
        return TEXT_MODE_SHOW_TIER;
    }

    private static void setTextMode(ItemStack stack, int textMode) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) {
            tag = new NBTTagCompound();
            stack.setTagCompound(tag);
        }
        int normalized = normalizeTextMode(textMode);
        tag.setInteger(TEXT_MODE_TAG, normalized);
        tag.setBoolean(SHOW_TIER_TAG, normalized == TEXT_MODE_SHOW_TIER);
    }

    private static void setControllerPanel(ItemStack stack, boolean enabled) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) {
            tag = new NBTTagCompound();
            stack.setTagCompound(tag);
        }
        tag.setBoolean(CONTROLLER_PANEL_TAG, enabled);
    }

    private static void setControllerPanelRange(ItemStack stack, int range) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) {
            tag = new NBTTagCompound();
            stack.setTagCompound(tag);
        }
        tag.setInteger(CONTROLLER_PANEL_RANGE_TAG, normalizeControllerPanelRange(range));
    }

    private static void setControllerPanelLimit(ItemStack stack, int limit) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) {
            tag = new NBTTagCompound();
            stack.setTagCompound(tag);
        }
        tag.setInteger(CONTROLLER_PANEL_LIMIT_TAG, normalizeControllerPanelLimit(limit));
    }

    private static void notifyRange(EntityPlayer player, int range) {
        player.sendStatusMessage(new TextComponentString("\u89c2\u5bdf\u8303\u56f4: " + range), false);
    }

    private static void notifyTextMode(EntityPlayer player, int textMode) {
        player.sendStatusMessage(new TextComponentString("\u5b57\u4f53\u663e\u793a: " + getTextModeName(textMode)), false);
    }

    private static void notifyControllerPanel(EntityPlayer player, boolean enabled) {
        player.sendStatusMessage(new TextComponentString("\u63a7\u5236\u5668\u9762\u677f: " + getControllerPanelName(enabled)), false);
    }

    private static void notifyControllerPanelRange(EntityPlayer player, int range) {
        player.sendStatusMessage(new TextComponentString("\u63a7\u5236\u5668\u9762\u677f\u8303\u56f4: " + range), false);
    }

    public static String getTextModeName(int textMode) {
        if (textMode == TEXT_MODE_HIDE_TIER) {
            return "\u9690\u85cf\u7b49\u7ea7";
        }
        if (textMode == TEXT_MODE_HIDE_TEXT) {
            return "\u9690\u85cf\u5168\u90e8\u5b57\u4f53";
        }
        return "\u663e\u793a\u7b49\u7ea7";
    }

    public static String getControllerPanelName(boolean enabled) {
        return enabled ? "\u5f00" : "\u5173";
    }

    @Override
    public void getSubItems(CreativeTabs tab, NonNullList<ItemStack> items) {
        if (isInCreativeTab(tab)) {
            items.add(new ItemStack(this));
        }
    }

    @SideOnly(Side.CLIENT)
    @Override
    public void addInformation(ItemStack stack, @Nullable World worldIn, List<String> tooltip, ITooltipFlag flagIn) {
        tooltip.add(I18n.format("tooltip.mmceobserver.observer_goggles.open_settings"));
    }

    public static String getTextModeTranslationKey(int textMode) {
        if (textMode == TEXT_MODE_HIDE_TIER) {
            return "tooltip.mmceobserver.observer_goggles.text_mode.hide_tier";
        }
        if (textMode == TEXT_MODE_HIDE_TEXT) {
            return "tooltip.mmceobserver.observer_goggles.text_mode.hide_text";
        }
        return "tooltip.mmceobserver.observer_goggles.text_mode.show_tier";
    }
}
