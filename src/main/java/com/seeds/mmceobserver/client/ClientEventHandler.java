package com.seeds.mmceobserver.client;

import com.seeds.mmceobserver.MMCEObserver;
import com.seeds.mmceobserver.common.ItemObserverGoggles;
import com.seeds.mmceobserver.common.MMCEControllerIntrospector;
import com.seeds.mmceobserver.common.network.ControllerPanelDataMessage;
import com.seeds.mmceobserver.common.network.ControllerPanelRequestMessage;
import com.seeds.mmceobserver.common.network.NetworkHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.opengl.GL11;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class ClientEventHandler {
    private static final int SCAN_INTERVAL_TICKS = 10;
    private static final int PANEL_REQUEST_INTERVAL_TICKS = 20;
    private static final int PANEL_DATA_TIMEOUT_TICKS = 60;
    private static final int TOP_ITEM_OVERLAY_HIDE_TICKS = 60;
    private static final int LABEL_LINE_SPACING = 10;
    private static final int PANEL_LINE_SPACING = 10;
    private static final int PANEL_MAX_TEXT_WIDTH = 170;
    private static final int PANEL_PROGRESS_WIDTH = 150;
    private static final int PANEL_PROGRESS_HEIGHT = 8;
    private static final int PANEL_PADDING = 5;
    private static final double PANEL_Y_OFFSET = 2.25D;
    private static final float PANEL_SCALE = 0.014F;

    private static ClientEventHandler instance;

    private final ObserverStyleConfig config;
    private final List<ObservedLabel> visibleLabels = new ArrayList<>();
    private final Map<BlockPos, ControllerPanelData> controllerPanelData = new HashMap<>();
    private final Set<BlockPos> controllerPanelTargets = new HashSet<>();
    private int scanTicker;
    private int panelRequestTicker;
    private int topItemOverlayHideTicks;
    private RayTraceResult hiddenDroppedItemHit;

    public ClientEventHandler(File configDir) {
        instance = this;
        this.config = new ObserverStyleConfig(configDir);
        this.config.load();
    }

    @SubscribeEvent
    public void onModelRegistry(ModelRegistryEvent event) {
        ModelLoader.setCustomModelResourceLocation(
            MMCEObserver.OBSERVER_GOGGLES,
            0,
            new ModelResourceLocation(MMCEObserver.MODID + ":observer_goggles", "inventory")
        );
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayer player = mc.player;
        if (player == null || mc.world == null) {
            visibleLabels.clear();
            clearControllerPanel();
            topItemOverlayHideTicks = 0;
            hiddenDroppedItemHit = null;
            return;
        }

        restoreHiddenDroppedItemHit(mc);

        ItemStack goggles = getWornGoggles(player);
        boolean wearingGoggles = !goggles.isEmpty();

        if (wearingGoggles && isLookingAtDroppedItem(mc)) {
            topItemOverlayHideTicks = TOP_ITEM_OVERLAY_HIDE_TICKS;
        } else if (topItemOverlayHideTicks > 0) {
            topItemOverlayHideTicks--;
        }

        updateControllerPanelRequest(mc, player, goggles);

        if (!wearingGoggles || !ItemObserverGoggles.shouldShowFunctionalHatches(goggles)) {
            visibleLabels.clear();
            return;
        }

        scanTicker--;
        if (scanTicker > 0) {
            return;
        }
        scanTicker = SCAN_INTERVAL_TICKS;

        scanLabels(player);
    }

    @SubscribeEvent
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (tryOpenSettingsGui(event)) {
            event.setCanceled(true);
            event.setCancellationResult(EnumActionResult.SUCCESS);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onRenderGameOverlayPre(RenderGameOverlayEvent.Pre event) {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayer player = mc.player;
        if (player == null || mc.world == null || !isWearingGoggles(player)) {
            return;
        }

        if (event.getType() == RenderGameOverlayEvent.ElementType.ALL) {
            hideDroppedItemHitForTop(mc, player);
            return;
        }

        if (event.getType() == RenderGameOverlayEvent.ElementType.TEXT) {
            if (isLookingAtDroppedItem(mc)) {
                hideDroppedItemHitForTop(mc, player);
            }
            if (hiddenDroppedItemHit != null) {
                event.setCanceled(true);
                topItemOverlayHideTicks = TOP_ITEM_OVERLAY_HIDE_TICKS;
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onRenderGameOverlayPost(RenderGameOverlayEvent.Post event) {
        if (hiddenDroppedItemHit == null || (event.getType() != RenderGameOverlayEvent.ElementType.TEXT && event.getType() != RenderGameOverlayEvent.ElementType.ALL)) {
            return;
        }

        restoreHiddenDroppedItemHit(Minecraft.getMinecraft());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onRenderWorldLast(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayer player = mc.player;
        if (player == null || mc.world == null) {
            return;
        }

        ItemStack goggles = getWornGoggles(player);
        boolean wearingGoggles = !goggles.isEmpty();
        if (wearingGoggles) {
            hideDroppedItemHitForTop(mc, player);
        }

        boolean shouldRenderPanel = shouldRenderControllerPanel(goggles);
        if ((!shouldRenderPanel && visibleLabels.isEmpty()) || !wearingGoggles) {
            return;
        }

        RenderManager renderManager = mc.getRenderManager();
        double cameraX = renderManager.viewerPosX;
        double cameraY = renderManager.viewerPosY;
        double cameraZ = renderManager.viewerPosZ;

        if (topItemOverlayHideTicks > 0) {
            return;
        }

        GlStateManager.pushMatrix();
        try {
            GlStateManager.disableLighting();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(
                GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE,
                GlStateManager.DestFactor.ZERO
            );

            boolean throughWalls = config.isThroughWalls();
            if (throughWalls) {
                GlStateManager.disableDepth();
                GlStateManager.depthMask(false);
            }

            if (ItemObserverGoggles.shouldShowFunctionalHatches(goggles) && !visibleLabels.isEmpty()) {
                renderOutlines(cameraX, cameraY, cameraZ);
            }

            if (ItemObserverGoggles.shouldShowFunctionalHatches(goggles) && ItemObserverGoggles.shouldRenderText(goggles)) {
                boolean showTier = ItemObserverGoggles.shouldShowTier(goggles);
                for (ObservedLabel label : visibleLabels) {
                    renderLabel(mc, renderManager, label, cameraX, cameraY, cameraZ, showTier);
                }
            }

            if (shouldRenderPanel) {
                GlStateManager.enableDepth();
                GlStateManager.depthMask(true);
                GlStateManager.enableTexture2D();
                for (ControllerPanelData data : controllerPanelData.values()) {
                    renderControllerPanel(mc, renderManager, player, data, cameraX, cameraY, cameraZ, event.getPartialTicks());
                }
            }
        } finally {
            GL11.glLineWidth(1.0F);
            GlStateManager.enableDepth();
            GlStateManager.enableTexture2D();
            GlStateManager.disableBlend();
            GlStateManager.disableLighting();
            GlStateManager.enableCull();
            GlStateManager.depthMask(true);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.popMatrix();
        }
    }

    private boolean isLookingAtDroppedItem(Minecraft mc) {
        RayTraceResult hit = mc.objectMouseOver;
        return hit != null && hit.typeOfHit == RayTraceResult.Type.ENTITY && hit.entityHit instanceof EntityItem;
    }

    private void hideDroppedItemHitForTop(Minecraft mc, EntityPlayer player) {
        if (!isWearingGoggles(player) || !isLookingAtDroppedItem(mc)) {
            return;
        }

        hiddenDroppedItemHit = mc.objectMouseOver;
        mc.objectMouseOver = null;
        topItemOverlayHideTicks = TOP_ITEM_OVERLAY_HIDE_TICKS;
    }

    private void restoreHiddenDroppedItemHit(Minecraft mc) {
        if (hiddenDroppedItemHit == null) {
            return;
        }

        if (mc.player != null && mc.world != null && mc.objectMouseOver == null) {
            mc.objectMouseOver = hiddenDroppedItemHit;
        }
        hiddenDroppedItemHit = null;
    }

    public static void acceptControllerPanelData(ControllerPanelDataMessage message) {
        if (instance != null) {
            BlockPos pos = message.getPos();
            if (!message.isStructureFormed()) {
                instance.controllerPanelData.remove(pos);
                return;
            }
            if (instance.controllerPanelTargets.contains(pos)) {
                instance.controllerPanelData.put(pos, new ControllerPanelData(message));
            }
        }
    }

    private void updateControllerPanelRequest(Minecraft mc, EntityPlayer player, ItemStack goggles) {
        if (goggles.isEmpty() || !ItemObserverGoggles.shouldShowControllerPanel(goggles)) {
            clearControllerPanel();
            return;
        }

        ageControllerPanelData();

        panelRequestTicker--;
        if (panelRequestTicker > 0) {
            return;
        }

        panelRequestTicker = PANEL_REQUEST_INTERVAL_TICKS;
        Set<BlockPos> targets = findControllerPanelTargets(mc, player, goggles);
        controllerPanelTargets.clear();
        controllerPanelTargets.addAll(targets);
        removeControllerPanelDataOutsideRange(player, goggles);
        removeControllerPanelDataOutsideLimit(goggles);

        for (BlockPos target : targets) {
            NetworkHandler.CHANNEL.sendToServer(new ControllerPanelRequestMessage(target));
        }
    }

    private void clearControllerPanel() {
        controllerPanelData.clear();
        controllerPanelTargets.clear();
        panelRequestTicker = 0;
    }

    private boolean shouldRenderControllerPanel(ItemStack goggles) {
        return !controllerPanelData.isEmpty()
            && !goggles.isEmpty()
            && ItemObserverGoggles.shouldShowControllerPanel(goggles);
    }

    private void removeControllerPanelDataOutsideRange(EntityPlayer player, ItemStack goggles) {
        int range = ItemObserverGoggles.getControllerPanelRange(goggles);
        Iterator<BlockPos> iterator = controllerPanelData.keySet().iterator();
        while (iterator.hasNext()) {
            if (!isWithinRange(player, iterator.next(), range)) {
                iterator.remove();
            }
        }
    }

    private void removeControllerPanelDataOutsideLimit(ItemStack goggles) {
        if (ItemObserverGoggles.getControllerPanelLimit(goggles) == 0) {
            return;
        }
        Iterator<BlockPos> iterator = controllerPanelData.keySet().iterator();
        while (iterator.hasNext()) {
            if (!controllerPanelTargets.contains(iterator.next())) {
                iterator.remove();
            }
        }
    }

    private void ageControllerPanelData() {
        Iterator<Map.Entry<BlockPos, ControllerPanelData>> iterator = controllerPanelData.entrySet().iterator();
        while (iterator.hasNext()) {
            ControllerPanelData data = iterator.next().getValue();
            data.age++;
            if (data.age > PANEL_DATA_TIMEOUT_TICKS) {
                iterator.remove();
            }
        }
    }

    private Set<BlockPos> findControllerPanelTargets(Minecraft mc, EntityPlayer player, ItemStack goggles) {
        int range = ItemObserverGoggles.getControllerPanelRange(goggles);
        int rangeSq = range * range;
        BlockPos origin = player.getPosition();
        List<ControllerPanelTarget> found = new ArrayList<>();

        for (int x = origin.getX() - range; x <= origin.getX() + range; x++) {
            for (int y = origin.getY() - range; y <= origin.getY() + range; y++) {
                if (y < 0 || y >= mc.world.getHeight()) {
                    continue;
                }
                for (int z = origin.getZ() - range; z <= origin.getZ() + range; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    double distanceSq = pos.distanceSq(origin);
                    if (distanceSq > rangeSq) {
                        continue;
                    }

                    TileEntity tile = mc.world.getTileEntity(pos);
                    if (MMCEControllerIntrospector.isControllerTile(tile)) {
                        found.add(new ControllerPanelTarget(pos, distanceSq));
                    }
                }
            }
        }

        found.sort(Comparator.comparingDouble(target -> target.distanceSq));
        int limit = ItemObserverGoggles.getControllerPanelLimit(goggles);
        int maxTargets = limit == 0 ? found.size() : Math.min(limit, found.size());
        Set<BlockPos> targets = new LinkedHashSet<>();
        for (int i = 0; i < maxTargets; i++) {
            ControllerPanelTarget target = found.get(i);
            targets.add(target.pos);
        }
        return targets;
    }

    private boolean isWithinRange(EntityPlayer player, BlockPos pos, int range) {
        double x = player.posX - (pos.getX() + 0.5D);
        double y = player.posY - (pos.getY() + 0.5D);
        double z = player.posZ - (pos.getZ() + 0.5D);
        double allowed = range + 1.0D;
        return x * x + y * y + z * z <= allowed * allowed;
    }

    private boolean isWearingGoggles(EntityPlayer player) {
        return !getWornGoggles(player).isEmpty();
    }

    private ItemStack getWornGoggles(EntityPlayer player) {
        ItemStack head = player.getItemStackFromSlot(EntityEquipmentSlot.HEAD);
        return !head.isEmpty() && head.getItem() == MMCEObserver.OBSERVER_GOGGLES ? head : ItemStack.EMPTY;
    }

    private boolean tryOpenSettingsGui(PlayerInteractEvent event) {
        if (!event.getWorld().isRemote || event.getHand() != EnumHand.MAIN_HAND) {
            return false;
        }
        EntityPlayer player = event.getEntityPlayer();
        ItemStack stack = event.getItemStack();
        if (player == null || !player.isSneaking() || stack.isEmpty() || stack.getItem() != MMCEObserver.OBSERVER_GOGGLES) {
            return false;
        }
        MMCEObserver.proxy.openGogglesSettings(player);
        return true;
    }

    private void scanLabels(EntityPlayer player) {
        Minecraft mc = Minecraft.getMinecraft();
        int range = ItemObserverGoggles.getRange(getWornGoggles(player));
        int maxLabels = config.getMaxLabels();

        BlockPos origin = player.getPosition();
        int rangeSq = range * range;
        List<ObservedLabel> found = new ArrayList<>();

        for (int x = origin.getX() - range; x <= origin.getX() + range; x++) {
            for (int y = origin.getY() - range; y <= origin.getY() + range; y++) {
                if (y < 0 || y >= mc.world.getHeight()) {
                    continue;
                }
                for (int z = origin.getZ() - range; z <= origin.getZ() + range; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    double distanceSq = pos.distanceSq(origin);
                    if (distanceSq > rangeSq) {
                        continue;
                    }

                    StyleEntry style = config.findStyle(mc.world.getBlockState(pos));
                    if (style != null && !style.text.isEmpty()) {
                        found.add(new ObservedLabel(pos, style, distanceSq));
                    }
                }
            }
        }

        found.sort(Comparator.comparingDouble(label -> label.distanceSq));
        if (found.size() > maxLabels) {
            found = new ArrayList<>(found.subList(0, maxLabels));
        }

        visibleLabels.clear();
        visibleLabels.addAll(found);
    }

    private void renderOutlines(double cameraX, double cameraY, double cameraZ) {
        GlStateManager.disableTexture2D();
        GL11.glLineWidth(2.0F);

        for (ObservedLabel label : visibleLabels) {
            int color = label.style.outlineColor;
            float red = (float) (color >> 16 & 255) / 255.0F;
            float green = (float) (color >> 8 & 255) / 255.0F;
            float blue = (float) (color & 255) / 255.0F;
            AxisAlignedBB box = new AxisAlignedBB(label.pos).grow(0.003D).offset(-cameraX, -cameraY, -cameraZ);
            RenderGlobal.drawSelectionBoundingBox(box, red, green, blue, 0.85F);
        }

        GL11.glLineWidth(1.0F);
        GlStateManager.enableTexture2D();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private void renderLabel(Minecraft mc, RenderManager renderManager, ObservedLabel label, double cameraX, double cameraY, double cameraZ, boolean showTier) {
        StyleEntry style = label.style;
        String renderedText = style.applyFontStyle(showTier);
        String[] lines = renderedText.split("\\n", -1);
        int textHeight = mc.fontRenderer.FONT_HEIGHT + Math.max(0, lines.length - 1) * LABEL_LINE_SPACING;
        float textTop = -textHeight / 2.0F;
        float scale = 0.025F * Math.max(0.1F, style.scale);
        float x = (float) (label.pos.getX() + 0.5D - cameraX);
        float y = (float) (label.pos.getY() + 0.5D - cameraY);
        float z = (float) (label.pos.getZ() + 0.5D - cameraZ);

        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.rotate(-renderManager.playerViewY, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(renderManager.playerViewX, 1.0F, 0.0F, 0.0F);
        GlStateManager.scale(-scale, -scale, scale);

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            mc.fontRenderer.drawString(line, -mc.fontRenderer.getStringWidth(line) / 2.0F, textTop + i * LABEL_LINE_SPACING, style.color, style.shadow);
        }
        GlStateManager.popMatrix();
    }

    private void renderControllerPanel(Minecraft mc, RenderManager renderManager, EntityPlayer player, ControllerPanelData data,
                                       double cameraX, double cameraY, double cameraZ, float partialTicks) {
        List<PanelLine> lines = buildControllerPanelLines(mc, data);
        if (lines.isEmpty()) {
            return;
        }

        List<PanelLine> wrapped = new ArrayList<>();
        int maxWidth = 0;
        for (PanelLine line : lines) {
            if (line.progressBar) {
                wrapped.add(line);
                maxWidth = Math.max(maxWidth, PANEL_PROGRESS_WIDTH);
                continue;
            }
            List<String> wrappedText = mc.fontRenderer.listFormattedStringToWidth(line.text, PANEL_MAX_TEXT_WIDTH);
            if (wrappedText.isEmpty()) {
                wrappedText.add("");
            }
            for (String text : wrappedText) {
                wrapped.add(new PanelLine(text, line.color));
                maxWidth = Math.max(maxWidth, mc.fontRenderer.getStringWidth(text));
            }
        }

        int contentHeight = 0;
        for (PanelLine line : wrapped) {
            contentHeight += line.getHeight(mc);
        }
        int width = Math.max(maxWidth, PANEL_PROGRESS_WIDTH) + PANEL_PADDING * 2;
        int height = contentHeight + PANEL_PADDING * 2;
        double centerX = data.pos.getX() + 0.5D;
        double centerZ = data.pos.getZ() + 0.5D;
        double playerX = player.prevPosX + (player.posX - player.prevPosX) * partialTicks;
        double playerZ = player.prevPosZ + (player.posZ - player.prevPosZ) * partialTicks;
        double towardPlayerX = playerX - centerX;
        double towardPlayerZ = playerZ - centerZ;
        double horizontalDistance = Math.sqrt(towardPlayerX * towardPlayerX + towardPlayerZ * towardPlayerZ);
        if (horizontalDistance > 1.0E-4D) {
            centerX += towardPlayerX / horizontalDistance;
            centerZ += towardPlayerZ / horizontalDistance;
        }

        float x = (float) (centerX - cameraX);
        float y = (float) (data.pos.getY() + PANEL_Y_OFFSET - cameraY);
        float z = (float) (centerZ - cameraZ);

        GlStateManager.pushMatrix();
        GlStateManager.depthMask(false);
        try {
            GlStateManager.translate(x, y, z);
            GlStateManager.rotate(-renderManager.playerViewY, 0.0F, 1.0F, 0.0F);
            GlStateManager.rotate(renderManager.playerViewX, 1.0F, 0.0F, 0.0F);
            GlStateManager.scale(-PANEL_SCALE, -PANEL_SCALE, PANEL_SCALE);

            int left = -width / 2;
            int top = -height / 2;
            Gui.drawRect(left, top, left + width, top + height, 0xAA101820);
            Gui.drawRect(left, top, left + width, top + 2, 0xCC55D6FF);

            int rowTop = -contentHeight / 2;
            for (PanelLine line : wrapped) {
                if (line.progressBar) {
                    drawProgressBar(mc, line, rowTop);
                } else {
                    mc.fontRenderer.drawString(line.text, -mc.fontRenderer.getStringWidth(line.text) / 2.0F, rowTop, line.color, true);
                }
                rowTop += line.getHeight(mc);
            }
        } finally {
            GlStateManager.depthMask(true);
            GlStateManager.popMatrix();
        }
    }

    private void drawProgressBar(Minecraft mc, PanelLine line, int rowTop) {
        int left = -PANEL_PROGRESS_WIDTH / 2;
        int top = rowTop + 1;
        int right = left + PANEL_PROGRESS_WIDTH;
        int bottom = top + PANEL_PROGRESS_HEIGHT;
        int filled = Math.max(0, Math.min(PANEL_PROGRESS_WIDTH, PANEL_PROGRESS_WIDTH * line.progress / 100));

        Gui.drawRect(left - 1, top - 1, right + 1, bottom + 1, 0xFF222222);
        Gui.drawRect(left, top, right, bottom, 0xAA243447);
        Gui.drawRect(left, top, left + filled, bottom, 0xCC99FFBF);

        int textX = -mc.fontRenderer.getStringWidth(line.text) / 2;
        mc.fontRenderer.drawString(line.text, textX, top - 1, line.color, true);
    }

    private List<PanelLine> buildControllerPanelLines(Minecraft mc, ControllerPanelData data) {
        List<PanelLine> lines = new ArrayList<>();
        String none = I18n.format("panel.mmceobserver.controller.none");
        lines.add(new PanelLine(I18n.format("panel.mmceobserver.controller.title", resolveMachineName(data)), 0x55D6FF));

        if (data.threads.isEmpty()) {
            lines.add(new PanelLine(I18n.format("panel.mmceobserver.controller.thread", I18n.format("gui.factory.thread", 0), localizeOrRaw(data.statusKey, none)), 0xFCA5A5));
        } else {
            for (ControllerPanelDataMessage.ThreadData thread : data.threads) {
                String threadName = resolveThreadName(thread);
                if (thread.getParallelism() > 1) {
                    threadName = threadName + " (" + I18n.format("gui.controller.parallelism", thread.getParallelism()) + ")";
                }
                lines.add(new PanelLine(
                    I18n.format("panel.mmceobserver.controller.thread", threadName, localizeOrRaw(thread.getStatusKey(), none)),
                    thread.isCrafting() ? 0x86EFAC : 0xFCA5A5
                ));
                if (thread.getTotalTick() > 0) {
                    int percent = Math.min(100, Math.max(0, thread.getTick() * 100 / thread.getTotalTick()));
                    lines.add(PanelLine.progress(I18n.format("panel.mmceobserver.controller.thread_progress", percent + "%"), percent));
                }
            }
        }

        String searchMs = String.format(Locale.ROOT, "%.2f", data.searchUsedTime / 1000.0F);
        lines.add(new PanelLine(I18n.format("panel.mmceobserver.controller.latency", data.usedTime, searchMs), 0xDDD6FE));
        return lines;
    }

    private String resolveMachineName(ControllerPanelData data) {
        String translationKey = getMachineTranslationKey(data.machineRegistryName);
        if (!translationKey.isEmpty() && I18n.hasKey(translationKey)) {
            return I18n.format(translationKey);
        }
        if (!data.machineFallbackName.isEmpty() && !looksLikeMachineId(data.machineFallbackName)) {
            return data.machineFallbackName;
        }
        return I18n.format("panel.mmceobserver.controller.unknown");
    }

    private String getMachineTranslationKey(String registryName) {
        int separator = registryName.indexOf(':');
        if (separator <= 0 || separator >= registryName.length() - 1) {
            return "";
        }
        return "tile." + registryName.substring(0, separator) + "." + registryName.substring(separator + 1) + ".name";
    }

    private boolean looksLikeMachineId(String text) {
        return text.indexOf(':') >= 0 || text.startsWith("tile.") || text.startsWith("modularmachinery.");
    }

    private String localizeOrRaw(String key, String fallback) {
        if (key == null || key.isEmpty()) {
            return fallback;
        }
        return I18n.hasKey(key) ? I18n.format(key) : key;
    }

    private String resolveThreadName(ControllerPanelDataMessage.ThreadData thread) {
        if (thread.isCoreThread() && !thread.getThreadName().isEmpty()) {
            return I18n.hasKey(thread.getThreadName()) ? I18n.format(thread.getThreadName()) : thread.getThreadName();
        }
        return I18n.format("gui.factory.thread", thread.getIndex());
    }

    private static class PanelLine {
        private final String text;
        private final int color;
        private final boolean progressBar;
        private final int progress;

        private PanelLine(String text, int color) {
            this.text = text;
            this.color = color;
            this.progressBar = false;
            this.progress = 0;
        }

        private PanelLine(String text, int color, boolean progressBar, int progress) {
            this.text = text;
            this.color = color;
            this.progressBar = progressBar;
            this.progress = progress;
        }

        private static PanelLine progress(String text, int progress) {
            return new PanelLine(text, 0xFFFFFF, true, Math.max(0, Math.min(100, progress)));
        }

        private int getHeight(Minecraft mc) {
            return progressBar ? PANEL_PROGRESS_HEIGHT + 4 : PANEL_LINE_SPACING;
        }
    }

    private static class ObservedLabel {
        private final BlockPos pos;
        private final StyleEntry style;
        private final double distanceSq;

        private ObservedLabel(BlockPos pos, StyleEntry style, double distanceSq) {
            this.pos = pos;
            this.style = style;
            this.distanceSq = distanceSq;
        }
    }

    private static class ControllerPanelTarget {
        private final BlockPos pos;
        private final double distanceSq;

        private ControllerPanelTarget(BlockPos pos, double distanceSq) {
            this.pos = pos;
            this.distanceSq = distanceSq;
        }
    }

    private static class ControllerPanelData {
        private final BlockPos pos;
        private final boolean factory;
        private final boolean structureFormed;
        private final String machineRegistryName;
        private final String machineFallbackName;
        private final String statusKey;
        private final int parallelism;
        private final int maxParallelism;
        private final int runningThreads;
        private final int maxThreads;
        private final int usedTime;
        private final int searchUsedTime;
        private final String workMode;
        private final long executeGroupId;
        private final List<ControllerPanelDataMessage.ThreadData> threads;
        private int age;

        private ControllerPanelData(ControllerPanelDataMessage message) {
            this.pos = message.getPos();
            this.factory = message.isFactory();
            this.structureFormed = message.isStructureFormed();
            this.machineRegistryName = message.getMachineRegistryName();
            this.machineFallbackName = message.getMachineFallbackName();
            this.statusKey = message.getStatusKey();
            this.parallelism = message.getParallelism();
            this.maxParallelism = message.getMaxParallelism();
            this.runningThreads = message.getRunningThreads();
            this.maxThreads = message.getMaxThreads();
            this.usedTime = message.getUsedTime();
            this.searchUsedTime = message.getSearchUsedTime();
            this.workMode = message.getWorkMode();
            this.executeGroupId = message.getExecuteGroupId();
            this.threads = new ArrayList<>(message.getThreads());
        }
    }
}
