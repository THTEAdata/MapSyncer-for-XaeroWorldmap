package com.mapsyncer.client.ui;

import com.mapsyncer.client.MapPacketHandler;
import com.mapsyncer.client.MapSyncerCommandLogic;
import com.mapsyncer.client.SyncProgressTracker;
import com.mapsyncer.config.ModConfig;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * MapSyncer 同步面板（Fabric 26.x）。
 *
 * 状态 + 同步当前维度 / 同步全部 / 取消 / 自动同步开关 / 关闭。
 */
public class MapSyncerScreen extends Screen {

    private final Screen parent;
    private Button autoSyncButton;

    public MapSyncerScreen(Screen parent) {
        super(Component.literal("MapSyncer"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int y = this.height / 4 + 24;

        this.addRenderableWidget(Button.builder(Component.literal("同步当前维度"), b -> {
            MapSyncerCommandLogic.executeSyncCurrentDim();
            refresh();
        }).bounds(cx - 100, y, 200, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("同步全部维度"), b -> {
            MapSyncerCommandLogic.executeSyncAll(false);
            refresh();
        }).bounds(cx - 100, y + 24, 200, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("取消同步"), b -> {
            SyncProgressTracker.cancelTracking();
            MapPacketHandler.clearSyncData();
            MapPacketHandler.clearReceivedChunks();
            refresh();
        }).bounds(cx - 100, y + 48, 200, 20).build());

        autoSyncButton = Button.builder(autoSyncLabel(), b -> {
            boolean next = !isAutoSync();
            MapSyncerCommandLogic.setClientAutoSync(next);
            b.setMessage(autoSyncLabel());
        }).bounds(cx - 100, y + 72, 200, 20).build();
        this.addRenderableWidget(autoSyncButton);

        this.addRenderableWidget(Button.builder(Component.literal("关闭"), b -> this.onClose())
                .bounds(cx - 100, y + 108, 200, 20).build());

        var player = Minecraft.getInstance().player;
        if (player != null && player.permissions().hasPermission(new net.minecraft.server.permissions.Permission.HasCommandLevel(
                net.minecraft.server.permissions.PermissionLevel.OWNERS))) {
            this.addRenderableWidget(Button.builder(Component.literal("管理"), b ->
                            Minecraft.getInstance().setScreenAndShow(new AdminScreen(this)))
                    .bounds(cx - 100, y + 132, 200, 20).build());
        }
    }

    private void refresh() {
        if (autoSyncButton != null) {
            autoSyncButton.setMessage(autoSyncLabel());
        }
    }

    private boolean isAutoSync() {
        try {
            return ModConfig.getClientConfig(FabricLoader.getInstance().getConfigDir()).isAutoSyncEnabled();
        } catch (Throwable t) {
            return false;
        }
    }

    private Component autoSyncLabel() {
        return Component.literal("自动同步：" + (isAutoSync() ? "开" : "关"));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick);

        int cx = this.width / 2;
        int y = this.height / 4 - 12;
        var font = this.font;

        guiGraphics.centeredText(font, this.title, cx, y, 0xFFFFFF);
        guiGraphics.centeredText(font,
                Component.literal("服务端：" + (MapPacketHandler.isServerInstalled() ? "已安装" : "未检测到")),
                cx, y + 16, 0xAAAAAA);

        String dim = "未知";
        if (Minecraft.getInstance().level != null) {
            dim = Minecraft.getInstance().level.dimension().identifier().toString();
        }
        guiGraphics.centeredText(font, Component.literal("当前维度：" + dim), cx, y + 28, 0xAAAAAA);

        String progress;
        if (SyncProgressTracker.isTracking()) {
            int total = SyncProgressTracker.getTotal();
            progress = "同步中：" + SyncProgressTracker.getProcessed() + " / " + (total > 0 ? total : "?");
        } else {
            String status = SyncProgressTracker.getStatus();
            progress = status == null || status.isEmpty() ? "空闲" : status;
        }
        guiGraphics.centeredText(font, Component.literal(progress), cx, y + 40, 0x55FF55);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreenAndShow(parent);
    }
}
