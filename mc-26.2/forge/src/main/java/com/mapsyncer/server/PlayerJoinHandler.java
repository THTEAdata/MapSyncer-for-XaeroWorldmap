package com.mapsyncer.server;

import com.mapsyncer.MapSyncer;
import com.mapsyncer.network.impl.ForgeNetworkHandler;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.TickEvent;

/**
 * Forge 玩家加入/离开 + 服务端 tick 事件注册。
 */
public final class PlayerJoinHandler {

    private PlayerJoinHandler() {}

    public static void register() {
        PlayerEvent.PlayerLoggedInEvent.BUS.addListener(event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                MinecraftServer server = player.level().getServer();
                PlayerJoinHandlerLogic.onPlayerJoin(player, server);
            }
        });

        PlayerEvent.PlayerLoggedOutEvent.BUS.addListener(event -> {
            PlayerJoinHandlerLogic.onPlayerLeave(event.getEntity().getUUID());
            ForgeNetworkHandler handler = MapSyncer.getNetworkHandler();
            if (handler != null) {
                handler.onPlayerDisconnect(event.getEntity().getUUID());
            }
        });

        ServerStoppedEvent.BUS.addListener(event -> PlayerJoinHandlerLogic.onServerStopped());

        TickEvent.ServerTickEvent.Post.BUS.addListener(
                event -> PlayerJoinHandlerLogic.onServerTick(event.server()));
    }
}
