package com.mapsyncer.network.impl;

import com.mapsyncer.network.ForgePayloadAdapters;
import com.mapsyncer.network.NetworkHandler;
import com.mapsyncer.network.PayloadContext;
import com.mapsyncer.network.payload.AdminActionPayload;
import com.mapsyncer.network.payload.AdminResultPayload;
import com.mapsyncer.server.AdminServerHandler;
import com.mapsyncer.network.payload.ServerInstalledPayload;
import com.mapsyncer.network.payload.SyncProgressPayload;
import com.mapsyncer.network.payload.SyncRequestPayload;
import com.mapsyncer.network.payload.SyncResponsePayload;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.network.CustomPayloadEvent;
import net.minecraftforge.network.Channel;
import net.minecraftforge.network.ChannelBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;

/**
 * Forge 26.x 网络处理器。
 *
 * <p>Forge 26.3 使用 ChannelBuilder.payloadChannel() 的新网络 API；
 * 每个 payload 建一个 optional 通道，服务端只对协商过该通道的客户端发送。</p>
 */
public class ForgeNetworkHandler implements NetworkHandler<ServerPlayer, Object> {

    private static final Logger LOGGER = LoggerFactory.getLogger(ForgeNetworkHandler.class);

    private final AtomicBoolean payloadsRegistered = new AtomicBoolean(false);
    private final Map<CustomPacketPayload.Type<?>, Channel<CustomPacketPayload>> channels = new HashMap<>();
    private final Set<UUID> confirmedPlayers = ConcurrentHashMap.newKeySet();

    private BiConsumer<SyncResponsePayload, PayloadContext> syncResponseHandler;
    private BiConsumer<SyncProgressPayload, PayloadContext> syncProgressHandler;
    private BiConsumer<ServerInstalledPayload, PayloadContext> serverInstalledHandler;
    private BiConsumer<SyncRequestPayload, PayloadContext> syncRequestHandler;
    private BiConsumer<AdminResultPayload, PayloadContext> adminResultHandler;

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void registerHandlers(Object ignored) {
        if (!payloadsRegistered.compareAndSet(false, true)) return;

        register(ForgePayloadAdapters.ForgeSyncRequestPayload.TYPE,
                ForgePayloadAdapters.ForgeSyncRequestPayload.STREAM_CODEC,
                (payload, ctx) -> {
                    if (ctx.getSender() != null) {
                        confirmedPlayers.add(ctx.getSender().getUUID());
                    }
                    if (syncRequestHandler != null) {
                        syncRequestHandler.accept(((ForgePayloadAdapters.ForgeSyncRequestPayload) payload).data(),
                                new PayloadContext(ctx));
                    }
                });

        register(ForgePayloadAdapters.ForgeSyncResponsePayload.TYPE,
                ForgePayloadAdapters.ForgeSyncResponsePayload.STREAM_CODEC,
                (payload, ctx) -> {
                    if (syncResponseHandler != null) {
                        syncResponseHandler.accept(((ForgePayloadAdapters.ForgeSyncResponsePayload) payload).data(),
                                new PayloadContext(ctx));
                    }
                });

        register(ForgePayloadAdapters.ForgeSyncProgressPayload.TYPE,
                ForgePayloadAdapters.ForgeSyncProgressPayload.STREAM_CODEC,
                (payload, ctx) -> {
                    if (syncProgressHandler != null) {
                        syncProgressHandler.accept(((ForgePayloadAdapters.ForgeSyncProgressPayload) payload).data(),
                                new PayloadContext(ctx));
                    }
                });

        register(ForgePayloadAdapters.ForgeServerInstalledPayload.TYPE,
                ForgePayloadAdapters.ForgeServerInstalledPayload.STREAM_CODEC,
                (payload, ctx) -> {
                    if (serverInstalledHandler != null) {
                        serverInstalledHandler.accept(((ForgePayloadAdapters.ForgeServerInstalledPayload) payload).data(),
                                new PayloadContext(ctx));
                    }
                });

        register(ForgePayloadAdapters.ForgeAdminActionPayload.TYPE,
                ForgePayloadAdapters.ForgeAdminActionPayload.STREAM_CODEC,
                (payload, ctx) -> {
                    ctx.setPacketHandled(true);
                    ServerPlayer player = ctx.getSender();
                    if (player == null) return;
                    ctx.enqueueWork(() -> {
                        var data = ((ForgePayloadAdapters.ForgeAdminActionPayload) payload).data();
                        var result = AdminServerHandler.handle(player, data.action(), data.arg());
                        player.sendSystemMessage(Component.literal("[MapSyncer] " + result.message()));
                        Channel<CustomPacketPayload> out = channels.get(ForgePayloadAdapters.ForgeAdminResultPayload.TYPE);
                        if (out != null) {
                            out.send(new ForgePayloadAdapters.ForgeAdminResultPayload(
                                    new AdminResultPayload(result.action(), result.ok(), result.message())),
                                    player.connection.getConnection());
                        }
                    });
                });

        register(ForgePayloadAdapters.ForgeAdminResultPayload.TYPE,
                ForgePayloadAdapters.ForgeAdminResultPayload.STREAM_CODEC,
                (payload, ctx) -> {
                    ctx.setPacketHandled(true);
                    if (adminResultHandler != null) {
                        adminResultHandler.accept(((ForgePayloadAdapters.ForgeAdminResultPayload) payload).data(),
                                new PayloadContext(ctx));
                    }
                });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private <T extends CustomPacketPayload> void register(CustomPacketPayload.Type<T> type,
                                                          StreamCodec<RegistryFriendlyByteBuf, T> codec,
                                                          BiConsumer<CustomPacketPayload, CustomPayloadEvent.Context> handler) {
        Channel<CustomPacketPayload> channel = ChannelBuilder.named(type.id())
                .optional()
                .payloadChannel()
                .play().bidirectional()
                .addMain(type, codec, (payload, ctx) -> {
                    ctx.setPacketHandled(true);
                    ctx.enqueueWork(() -> handler.accept(payload, ctx));
                })
                .build();
        channels.put(type, channel);
    }

    /** 客户端发送管理动作 */
    public void sendAdminAction(AdminActionPayload payload) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.getConnection() == null) return;
        var connection = mc.getConnection().getConnection();
        Channel<CustomPacketPayload> ch = channels.get(ForgePayloadAdapters.ForgeAdminActionPayload.TYPE);
        if (ch != null && ch.isRemotePresent(connection)) {
            ch.send(new ForgePayloadAdapters.ForgeAdminActionPayload(payload), connection);
        }
    }

    public void setAdminResultHandler(BiConsumer<AdminResultPayload, PayloadContext> handler) {
        this.adminResultHandler = handler;
    }

    public BiConsumer<AdminResultPayload, PayloadContext> getAdminResultHandler() { return adminResultHandler; }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void sendToServer(SyncRequestPayload payload) {
        var minecraft = net.minecraft.client.Minecraft.getInstance();
        if (minecraft.getConnection() == null) return;
        var connection = minecraft.getConnection().getConnection();
        Channel<CustomPacketPayload> channel = channels.get(ForgePayloadAdapters.ForgeSyncRequestPayload.TYPE);
        if (channel != null && channel.isRemotePresent(connection)) {
            channel.send(new ForgePayloadAdapters.ForgeSyncRequestPayload(payload), connection);
        }
    }

    @Override
    public void sendToPlayer(ServerPlayer player, SyncResponsePayload payload) {
        if (!confirmedPlayers.contains(player.getUUID())) return;
        send(player, new ForgePayloadAdapters.ForgeSyncResponsePayload(payload));
    }

    @Override
    public void sendToPlayer(ServerPlayer player, SyncProgressPayload payload) {
        if (!confirmedPlayers.contains(player.getUUID())) return;
        send(player, new ForgePayloadAdapters.ForgeSyncProgressPayload(payload));
    }

    @Override
    public void sendToPlayer(ServerPlayer player, ServerInstalledPayload payload) {
        try {
            send(player, new ForgePayloadAdapters.ForgeServerInstalledPayload(payload));
        } catch (RuntimeException e) {
            LOGGER.warn("Could not send server_installed to {}", player.getUUID(), e);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void send(ServerPlayer player, CustomPacketPayload payload) {
        Channel<CustomPacketPayload> channel = channels.get(payload.type());
        if (channel == null) return;
        var connection = player.connection.getConnection();
        if (channel.isRemotePresent(connection)) {
            channel.send(payload, connection);
        }
    }

    public void onPlayerDisconnect(UUID playerId) {
        confirmedPlayers.remove(playerId);
    }

    @Override public void registerSyncResponseHandler(BiConsumer<SyncResponsePayload, PayloadContext> h) { this.syncResponseHandler = h; }
    @Override public void registerSyncProgressHandler(BiConsumer<SyncProgressPayload, PayloadContext> h) { this.syncProgressHandler = h; }
    @Override public void registerServerInstalledHandler(BiConsumer<ServerInstalledPayload, PayloadContext> h) { this.serverInstalledHandler = h; }
    @Override public void registerSyncRequestHandler(BiConsumer<SyncRequestPayload, PayloadContext> h) { this.syncRequestHandler = h; }

    @Override
    public void enqueueWork(PayloadContext context, Runnable work) {
        ((CustomPayloadEvent.Context) context.getPlatformContext()).enqueueWork(work);
    }

    @Override
    public ServerPlayer getPlayerFromContext(PayloadContext context) {
        return ((CustomPayloadEvent.Context) context.getPlatformContext()).getSender();
    }
}
