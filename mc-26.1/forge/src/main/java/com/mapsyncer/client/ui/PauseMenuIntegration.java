package com.mapsyncer.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.event.ScreenEvent;

/** Forge 26.x 暂停菜单入口。 */
public final class PauseMenuIntegration {

    private PauseMenuIntegration() {}

    public static void register() {
        ScreenEvent.Init.Post.BUS.addListener(event -> {
            if (!(event.getScreen() instanceof PauseScreen screen)) return;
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
            if (x + 62 > screen.width - 4) x = screen.width - 66;
            event.addListener(Button.builder(Component.literal("MapSyncer"), b ->
                            Minecraft.getInstance().setScreenAndShow(new MapSyncerScreen(screen)))
                    .bounds(x, y, 62, 20).build());
        });
    }
}
