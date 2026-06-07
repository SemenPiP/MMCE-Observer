package com.seeds.mmceobserver.client;

import com.seeds.mmceobserver.MMCEObserver;
import com.seeds.mmceobserver.common.ItemObserverGoggles;
import com.seeds.mmceobserver.common.network.CycleRangeMessage;
import com.seeds.mmceobserver.common.network.NetworkHandler;
import com.seeds.mmceobserver.common.network.ToggleTierMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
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
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class ClientEventHandler {
    private static final int SCAN_INTERVAL_TICKS = 10;
    private static final int TOP_ITEM_OVERLAY_HIDE_TICKS = 60;
    private static final int LABEL_LINE_SPACING = 10;
    private static final KeyBinding TOGGLE_TIER_KEY = new KeyBinding(
        "key.mmceobserver.toggle_text_display",
        Keyboard.KEY_Y,
        "key.categories.mmceobserver"
    );

    private final ObserverStyleConfig config;
    private final List<ObservedLabel> visibleLabels = new ArrayList<>();
    private int scanTicker;
    private int topItemOverlayHideTicks;
    private RayTraceResult hiddenDroppedItemHit;

    public ClientEventHandler(File configDir) {
        this.config = new ObserverStyleConfig(configDir);
        this.config.load();
        ClientRegistry.registerKeyBinding(TOGGLE_TIER_KEY);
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
            topItemOverlayHideTicks = 0;
            hiddenDroppedItemHit = null;
            return;
        }

        restoreHiddenDroppedItemHit(mc);

        if (isWearingGoggles(player) && isLookingAtDroppedItem(mc)) {
            topItemOverlayHideTicks = TOP_ITEM_OVERLAY_HIDE_TICKS;
        } else if (topItemOverlayHideTicks > 0) {
            topItemOverlayHideTicks--;
        }

        scanTicker--;
        if (scanTicker > 0) {
            return;
        }
        scanTicker = SCAN_INTERVAL_TICKS;

        if (!isWearingGoggles(player)) {
            visibleLabels.clear();
            return;
        }

        scanLabels(player);
    }

    @SubscribeEvent
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (trySendRangeCycle(event)) {
            event.setCanceled(true);
            event.setCancellationResult(EnumActionResult.SUCCESS);
        }
    }

    @SubscribeEvent
    public void onRightClickEmpty(PlayerInteractEvent.RightClickEmpty event) {
        trySendRangeCycle(event);
    }

    @SubscribeEvent
    public void onKeyInput(InputEvent.KeyInputEvent event) {
        if (!TOGGLE_TIER_KEY.isPressed()) {
            return;
        }

        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayer player = mc.player;
        if (player == null || mc.world == null) {
            return;
        }

        ItemStack held = player.getHeldItemMainhand();
        if (!held.isEmpty() && held.getItem() == MMCEObserver.OBSERVER_GOGGLES) {
            NetworkHandler.CHANNEL.sendToServer(new ToggleTierMessage());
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

        boolean wearingGoggles = isWearingGoggles(player);
        if (wearingGoggles) {
            hideDroppedItemHitForTop(mc, player);
        }

        if (visibleLabels.isEmpty() || !wearingGoggles) {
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

            renderOutlines(cameraX, cameraY, cameraZ);

            ItemStack goggles = getWornGoggles(player);
            if (ItemObserverGoggles.shouldRenderText(goggles)) {
                boolean showTier = ItemObserverGoggles.shouldShowTier(goggles);
                for (ObservedLabel label : visibleLabels) {
                    renderLabel(mc, renderManager, label, cameraX, cameraY, cameraZ, showTier);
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

    private boolean isWearingGoggles(EntityPlayer player) {
        return !getWornGoggles(player).isEmpty();
    }

    private ItemStack getWornGoggles(EntityPlayer player) {
        ItemStack head = player.getItemStackFromSlot(EntityEquipmentSlot.HEAD);
        return !head.isEmpty() && head.getItem() == MMCEObserver.OBSERVER_GOGGLES ? head : ItemStack.EMPTY;
    }

    private boolean trySendRangeCycle(PlayerInteractEvent event) {
        if (!event.getWorld().isRemote || event.getHand() != EnumHand.MAIN_HAND) {
            return false;
        }
        EntityPlayer player = event.getEntityPlayer();
        if (player == null || !player.isSneaking() || !event.getItemStack().isEmpty() || !isWearingGoggles(player)) {
            return false;
        }
        NetworkHandler.CHANNEL.sendToServer(new CycleRangeMessage());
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
}
