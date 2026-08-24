package com.seeds.mmceobserver.client;

import com.seeds.mmceobserver.MMCEObserver;
import com.seeds.mmceobserver.common.ItemObserverGoggles;
import com.seeds.mmceobserver.common.network.GogglesSettingsMessage;
import com.seeds.mmceobserver.common.network.NetworkHandler;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;

import java.io.IOException;

public class GuiObserverGogglesSettings extends GuiScreen {
    private static final int BUTTON_HATCH_OBSERVER = 0;
    private static final int BUTTON_RANGE = 1;
    private static final int BUTTON_TEXT_MODE = 2;
    private static final int BUTTON_CONTROLLER_PANEL = 3;
    private static final int BUTTON_CONTROLLER_RANGE = 4;
    private static final int BUTTON_CONTROLLER_LIMIT = 5;
    private static final int BUTTON_DONE = 6;

    private boolean functionalHatchObserver;
    private int range;
    private int textMode;
    private boolean controllerPanel;
    private int controllerPanelRange;
    private int controllerPanelLimit;

    @Override
    public void initGui() {
        ItemStack goggles = getHeldGoggles();
        if (goggles.isEmpty()) {
            mc.displayGuiScreen(null);
            return;
        }

        functionalHatchObserver = ItemObserverGoggles.shouldShowFunctionalHatches(goggles);
        range = ItemObserverGoggles.getRange(goggles);
        textMode = ItemObserverGoggles.getTextMode(goggles);
        controllerPanel = ItemObserverGoggles.shouldShowControllerPanel(goggles);
        controllerPanelRange = ItemObserverGoggles.getControllerPanelRange(goggles);
        controllerPanelLimit = ItemObserverGoggles.getControllerPanelLimit(goggles);

        buttonList.clear();
        int centerX = width / 2;
        int top = height / 2 - 86;
        buttonList.add(new GuiButton(BUTTON_HATCH_OBSERVER, centerX - 100, top, 200, 20, ""));
        buttonList.add(new GuiButton(BUTTON_RANGE, centerX - 100, top + 24, 200, 20, ""));
        buttonList.add(new GuiButton(BUTTON_TEXT_MODE, centerX - 100, top + 48, 200, 20, ""));
        buttonList.add(new GuiButton(BUTTON_CONTROLLER_PANEL, centerX - 100, top + 72, 200, 20, ""));
        buttonList.add(new GuiButton(BUTTON_CONTROLLER_RANGE, centerX - 100, top + 96, 200, 20, ""));
        buttonList.add(new GuiButton(BUTTON_CONTROLLER_LIMIT, centerX - 100, top + 120, 200, 20, ""));
        buttonList.add(new GuiButton(BUTTON_DONE, centerX - 60, top + 156, 120, 20, I18n.format("gui.mmceobserver.settings.done")));
        updateButtonLabels();
    }

    @Override
    public void updateScreen() {
        if (getHeldGoggles().isEmpty()) {
            mc.displayGuiScreen(null);
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == BUTTON_DONE) {
            mc.displayGuiScreen(null);
            return;
        }
        if (button.id == BUTTON_HATCH_OBSERVER) {
            functionalHatchObserver = !functionalHatchObserver;
        } else if (button.id == BUTTON_RANGE) {
            range = nextValue(ItemObserverGoggles.getAllowedRanges(), range);
        } else if (button.id == BUTTON_TEXT_MODE) {
            textMode = nextTextMode(textMode);
        } else if (button.id == BUTTON_CONTROLLER_PANEL) {
            controllerPanel = !controllerPanel;
        } else if (button.id == BUTTON_CONTROLLER_RANGE) {
            controllerPanelRange = nextValue(ItemObserverGoggles.getAllowedControllerPanelRanges(), controllerPanelRange);
        } else if (button.id == BUTTON_CONTROLLER_LIMIT) {
            controllerPanelLimit = nextValue(ItemObserverGoggles.getAllowedControllerPanelLimits(), controllerPanelLimit);
        }
        updateButtonLabels();
        NetworkHandler.CHANNEL.sendToServer(new GogglesSettingsMessage(functionalHatchObserver, range, textMode, controllerPanel, controllerPanelRange, controllerPanelLimit));
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(fontRenderer, I18n.format("gui.mmceobserver.settings.title"), width / 2, height / 2 - 110, 0x55D6FF);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    private void updateButtonLabels() {
        for (GuiButton button : buttonList) {
            if (button.id == BUTTON_HATCH_OBSERVER) {
                button.displayString = I18n.format("gui.mmceobserver.settings.hatch_observer", I18n.format(functionalHatchObserver ? "gui.mmceobserver.settings.on" : "gui.mmceobserver.settings.off"));
            } else if (button.id == BUTTON_RANGE) {
                button.displayString = I18n.format("gui.mmceobserver.settings.range", range);
            } else if (button.id == BUTTON_TEXT_MODE) {
                button.displayString = I18n.format("gui.mmceobserver.settings.text_mode", I18n.format(ItemObserverGoggles.getTextModeTranslationKey(textMode)));
            } else if (button.id == BUTTON_CONTROLLER_PANEL) {
                button.displayString = I18n.format("gui.mmceobserver.settings.controller_panel", I18n.format(controllerPanel ? "gui.mmceobserver.settings.on" : "gui.mmceobserver.settings.off"));
            } else if (button.id == BUTTON_CONTROLLER_RANGE) {
                button.displayString = I18n.format("gui.mmceobserver.settings.controller_panel_range", controllerPanelRange);
            } else if (button.id == BUTTON_CONTROLLER_LIMIT) {
                button.displayString = I18n.format("gui.mmceobserver.settings.controller_panel_limit", formatControllerPanelLimit(controllerPanelLimit));
            }
        }
    }

    private ItemStack getHeldGoggles() {
        if (mc.player == null) {
            return ItemStack.EMPTY;
        }
        ItemStack held = mc.player.getHeldItemMainhand();
        return !held.isEmpty() && held.getItem() == MMCEObserver.OBSERVER_GOGGLES ? held : ItemStack.EMPTY;
    }

    private static int nextValue(int[] values, int current) {
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) {
                return values[(i + 1) % values.length];
            }
        }
        return values.length == 0 ? current : values[0];
    }

    private static int nextTextMode(int current) {
        if (current == ItemObserverGoggles.TEXT_MODE_SHOW_TIER) {
            return ItemObserverGoggles.TEXT_MODE_HIDE_TIER;
        }
        if (current == ItemObserverGoggles.TEXT_MODE_HIDE_TIER) {
            return ItemObserverGoggles.TEXT_MODE_HIDE_TEXT;
        }
        return ItemObserverGoggles.TEXT_MODE_SHOW_TIER;
    }

    private String formatControllerPanelLimit(int limit) {
        return limit == 0 ? I18n.format("gui.mmceobserver.settings.all") : Integer.toString(limit);
    }
}
