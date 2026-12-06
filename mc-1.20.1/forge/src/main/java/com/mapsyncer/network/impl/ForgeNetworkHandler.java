package com.mapsyncer.network.impl;

import com.mapsyncer.MapSyncer;
import com.mapsyncer.network.NetworkHandler;
import com.mapsyncer.network.PayloadContext;
import com.mapsyncer.network.ForgePayloadAdapters;
import com.mapsyncer.network.ForgePayloadAdapters.ForgeSyncRequestMessage;
import com.mapsyncer.network.ForgePayloadAdapters.ForgeSyncResponseMessage;
import com.mapsyncer.network.ForgePayloadAdapters.ForgeSyncProgressMessage;
import com.mapsyncer.network.ForgePayloadAdapters.ForgeServerInstalledMessage;
import com.mapsyncer.network.payload.AdminActionPayload;
import com.mapsyncer.network.payload.AdminResultPayload;
import com.mapsyncer.server.AdminServerHandler;
import com.mapsyncer.network.payload.ServerInstalledPayload;
import com.mapsyncer.network.payload.SyncProgressPayload;
import com.mapsyncer.network.payload.SyncRequestPayload;
import com.mapsyncer.network.payload.SyncResponsePayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * Forge 网络处理器实现（传统 SimpleNetworkWrapper 方式）
 */
public class ForgeNetworkHandler implements NetworkHandler<ServerPlayer, Object> {

    private static final String PROTOCOL_VERSION = "1";
    private static SimpleChannel CHANNEL;

    /** 已确认安装 MapSyncer 的客户端 — 仅对这些玩家发送自定义 payload */
    static final Set<UUID> confirmedPlayers = ConcurrentHashMap.newKeySet();

    private BiConsumer<SyncResponsePayload, PayloadContext> syncResponseHandler;
    private BiConsumer<SyncProgressPayload, PayloadContext> syncProgressHandler;
    private BiConsumer<ServerInstalledPayload, PayloadContext> serverInstalledHandler;
    private BiConsumer<SyncRequestPayload, PayloadContext> syncRequestHandler;
    private BiConsumer<AdminResultPayload, PayloadContext> adminResultHandler;

    private boolean registered = false;

    public void init() {
        if (CHANNEL != null) return;

        CHANNEL = NetworkRegistry.newSimpleChannel(
                new ResourceLocation(MapSyncer.MOD_ID, "main"),
                () -> PROTOCOL_VERSION,
                NetworkRegistry.acceptMissingOr(PROTOCOL_VERSION),
                NetworkRegistry.acceptMissingOr(PROTOCOL_VERSION)
        );

        CHANNEL.registerMessage(0, ForgeSyncRequestMessage.class,
                ForgeSyncRequestMessage::encode,
                ForgeSyncRequestMessage::decode,
                this::handleSyncRequest);

        CHANNEL.registerMessage(1, ForgeSyncResponseMessage.class,
                ForgeSyncResponseMessage::encode,
                ForgeSyncResponseMessage::decode,
                this::handleSyncResponse);

        CHANNEL.registerMessage(2, ForgeSyncProgressMessage.class,
                ForgeSyncProgressMessage::encode,
                ForgeSyncProgressMessage::decode,
                this::handleSyncProgress);

        CHANNEL.registerMessage(3, ForgeServerInstalledMessage.class,
                ForgeServerInstalledMessage::encode,
                ForgeServerInstalledMessage::decode,
                this::handleServerInstalled);

        CHANNEL.registerMessage(4, com.mapsyncer.network.ForgePayloadAdapters.ForgeAdminActionMessage.class,
                com.mapsyncer.network.ForgePayloadAdapters.ForgeAdminActionMessage::encode,
                com.mapsyncer.network.ForgePayloadAdapters.ForgeAdminActionMessage::decode,
                this::handleAdminAction);

        CHANNEL.registerMessage(5, com.mapsyncer.network.ForgePayloadAdapters.ForgeAdminResultMessage.class,
                com.mapsyncer.network.ForgePayloadAdapters.ForgeAdminResultMessage::encode,
                com.mapsyncer.network.ForgePayloadAdapters.ForgeAdminResultMessage::decode,
                this::handleAdminResult);
    }

    private void handleAdminAction(com.mapsyncer.network.ForgePayloadAdapters.ForgeAdminActionMessage msg,
                                   java.util.function.Supplier<net.minecraftforge.network.NetworkEvent.Context> ctxSup) {
        var ctx = ctxSup.get();
        ServerPlayer player = ctx.getSender();
        if (player == null) return;
        ctx.enqueueWork(() -> {
            var result = AdminServerHandler.handle(player, msg.getData().action(), msg.getData().arg());
            player.sendSystemMessage(Component.literal("[MapSyncer] " + result.message()));
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                    new com.mapsyncer.network.ForgePayloadAdapters.ForgeAdminResultMessage(
                            new AdminResultPayload(result.action(), result.ok(), result.message())));
        });
        ctx.setPacketHandled(true);
    }

    private void handleAdminResult(com.mapsyncer.network.ForgePayloadAdapters.ForgeAdminResultMessage msg,
                                   java.util.function.Supplier<net.minecraftforge.network.NetworkEvent.Context> ctxSup) {
        if (adminResultHandler != null) {
            adminResultHandler.accept(msg.getData(), new PayloadContext(ctxSup));
        }
        ctxSup.get().setPacketHandled(true);
    }

    private void handleSyncRequest(ForgeSyncRequestMessage msg, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer sender = ctx.get().getSender();
        if (sender != null) {
            confirmPlayer(sender.getUUID());
        }
        if (syncRequestHandler != null) {
            syncRequestHandler.accept(msg.getData(), new PayloadContext(ctx));
        }
    }

    private void handleSyncResponse(ForgeSyncResponseMessage msg, Supplier<NetworkEvent.Context> ctx) {
        if (syncResponseHandler != null) {
            syncResponseHandler.accept(msg.getData(), new PayloadContext(ctx));
        }
    }

    private void handleSyncProgress(ForgeSyncProgressMessage msg, Supplier<NetworkEvent.Context> ctx) {
        if (syncProgressHandler != null) {
            syncProgressHandler.accept(msg.getData(), new PayloadContext(ctx));
        }
    }

    private void handleServerInstalled(ForgeServerInstalledMessage msg, Supplier<NetworkEvent.Context> ctx) {
        if (serverInstalledHandler != null) {
            serverInstalledHandler.accept(msg.getData(), new PayloadContext(ctx));
        }
    }

    @Override
    public void registerHandlers(Object event) {
        if (registered) return;
        registered = true;
        init();
    }

    public void sendAdminAction(AdminActionPayload payload) {
        CHANNEL.send(PacketDistributor.SERVER.noArg(),
                new com.mapsyncer.network.ForgePayloadAdapters.ForgeAdminActionMessage(payload));
    }

    public void setAdminResultHandler(BiConsumer<AdminResultPayload, PayloadContext> handler) {
        this.adminResultHandler = handler;
    }

    public BiConsumer<AdminResultPayload, PayloadContext> getAdminResultHandler() { return adminResultHandler; }

    @Override
    public void sendToServer(SyncRequestPayload payload) {
        CHANNEL.sendToServer(new ForgeSyncRequestMessage(payload));
    }

    @Override
    public void sendToPlayer(ServerPlayer player, SyncResponsePayload payload) {
        if (!confirmedPlayers.contains(player.getUUID())) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new ForgeSyncResponseMessage(payload));
    }

    @Override
    public void sendToPlayer(ServerPlayer player, SyncProgressPayload payload) {
        if (!confirmedPlayers.contains(player.getUUID())) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new ForgeSyncProgressMessage(payload));
    }

    @Override
    public void sendToPlayer(ServerPlayer player, ServerInstalledPayload payload) {
        // Do not send the first notification until channel presence is negotiated.
        try {
            if (!CHANNEL.isRemotePresent(player.connection.connection)) return;
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new ForgeServerInstalledMessage(payload));
        } catch (RuntimeException e) {
            MapSyncer.LOGGER.warn("Could not send server_installed to {}", player.getUUID(), e);
        }
    }

    @Override
    public void registerSyncResponseHandler(BiConsumer<SyncResponsePayload, PayloadContext> handler) {
        this.syncResponseHandler = handler;
    }

    @Override
    public void registerSyncProgressHandler(BiConsumer<SyncProgressPayload, PayloadContext> handler) {
        this.syncProgressHandler = handler;
    }

    @Override
    public void registerServerInstalledHandler(BiConsumer<ServerInstalledPayload, PayloadContext> handler) {
        this.serverInstalledHandler = handler;
    }

    @Override
    public void registerSyncRequestHandler(BiConsumer<SyncRequestPayload, PayloadContext> handler) {
        this.syncRequestHandler = handler;
    }

    @Override
    public void enqueueWork(PayloadContext context, Runnable work) {
        Supplier<NetworkEvent.Context> forgeCtx = (Supplier<NetworkEvent.Context>) context.getPlatformContext();
        forgeCtx.get().enqueueWork(work);
    }

    @Override
    public ServerPlayer getPlayerFromContext(PayloadContext context) {
        Supplier<NetworkEvent.Context> forgeCtx = (Supplier<NetworkEvent.Context>) context.getPlatformContext();
        return forgeCtx.get().getSender();
    }

    /** 确认客户端安装了 MapSyncer（收到客户端请求时调用） */
    public static void confirmPlayer(UUID playerId) {
        confirmedPlayers.add(playerId);
    }

    /** 玩家断线时清理确认状态 */
    public static void onPlayerDisconnect(UUID playerId) {
        confirmedPlayers.remove(playerId);
    }
}
