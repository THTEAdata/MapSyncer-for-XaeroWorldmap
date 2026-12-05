package com.mapsyncer.client.ui;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;

/**
 * 在暂停菜单“开始游戏”右侧插入 MapSyncer 按钮。
 */
public final class PauseMenuIntegration {

    private PauseMenuIntegration() {}

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof PauseScreen)) return;

            int x = screen.width / 2 + 104;
            int y = screen.height / 4 + 48;
            for (var child : screen.children()) {
                if (child instanceof Button button
                        && button.getMessage().getString().equals(Component.translatable("menu.returnToGame").getString())) {
                    x = button.getX() + button.getWidth() + 4;
                    y = button.getY();
                    break;
                }
            }
            if (x + 62 > screen.width - 4) {
                x = screen.width - 66;
            }

            Button entry = Button.builder(Component.literal("MapSyncer"), b ->
                    Minecraft.getInstance().setScreenAndShow(new MapSyncerScreen(screen)))
                    .bounds(x, y, 62, 20).build();
            Screens.getWidgets(screen).add(entry);
        });
    }
}
