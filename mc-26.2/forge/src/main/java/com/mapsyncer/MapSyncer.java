package com.mapsyncer;

import com.mapsyncer.client.ClientJoinHandler;
import com.mapsyncer.client.ui.PauseMenuIntegration;
import com.mapsyncer.client.MapPacketHandler;
import com.mapsyncer.client.MapPacketReceiver;
import com.mapsyncer.client.MapSyncerCommand;
import com.mapsyncer.config.ModConfig;
import com.mapsyncer.network.NetworkManager;
import com.mapsyncer.network.impl.ForgeNetworkHandler;
import com.mapsyncer.platform.Platform;
import com.mapsyncer.platform.PlatformManager;
import com.mapsyncer.platform.UpdateMode;
import com.mapsyncer.platform.impl.Forge26Platform;
import com.mapsyncer.server.CacheGenerateCommand;
import com.mapsyncer.server.ConversionOrchestrator;
import com.mapsyncer.server.DimensionRegistry;
import com.mapsyncer.server.IncrementalUpdateHandler;
import com.mapsyncer.server.IncrementalUpdateHandlerLogic;
import com.mapsyncer.server.PlayerJoinHandler;
import com.mapsyncer.server.ServerSyncHandler;
import com.mapsyncer.util.DimensionPathMapping;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.fml.ModContainer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig.Type;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * MapSyncer 主类 - Forge 26.x 版本（服务端）
 */
@Mod(MapSyncer.MOD_ID)
public class MapSyncer {

    public static final String MOD_ID = "mapsyncer";
    public static String VERSION = "unknown";
    public static final Logger LOGGER = LoggerFactory.getLogger(MapSyncer.class);

    private static ForgeNetworkHandler networkHandler;

    public MapSyncer(FMLJavaModLoadingContext context) {
        ModContainer container = context.getContainer();
        VERSION = container.getModInfo().getVersion().toString();

        PlatformManager.initialize(new Forge26Platform());
        LOGGER.info("Platform initialized: {}", PlatformManager.getPlatform().getPlatformName());

        DimensionPathMapping.getInstance().initialize(26);

        networkHandler = new ForgeNetworkHandler();
        NetworkManager.initialize(networkHandler);
        networkHandler.registerHandlers(null);
        ServerSyncHandler.register();
        LOGGER.info("NetworkManager initialized");

        context.registerConfig(Type.SERVER, ModConfig.SERVER_SPEC);
        context.registerConfig(Type.CLIENT, ModConfig.CLIENT_SPEC);

        if (FMLLoader.getDist().isClient()) {
            MapPacketReceiver.register();
            ClientJoinHandler.register();
            PauseMenuIntegration.register();
            RegisterClientCommandsEvent.BUS.addListener(MapSyncerCommand::registerClientCommands);
            TickEvent.ClientTickEvent.Post.BUS.addListener(
                    event -> MapPacketHandler.drainPendingLoadQueue());
            LOGGER.info("MapSyncer client handlers registered");
        }
        ModConfigEvent.Loading.getBus(context.getModBusGroup())
                .addListener(event -> ModConfig.bindServerConfig(event.getConfig()));

        ServerStartingEvent.BUS.addListener(this::onServerStarting);
        ServerStoppingEvent.BUS.addListener(this::onServerStopping);
        RegisterCommandsEvent.BUS.addListener(this::onRegisterCommands);

        PlayerJoinHandler.register();
        IncrementalUpdateHandler.register();
        LOGGER.info("MapSyncer initialized (Forge 26.2, server side)");
    }

    public static ForgeNetworkHandler getNetworkHandler() {
        return networkHandler;
    }

    private void onServerStarting(ServerStartingEvent event) {
        ConversionOrchestrator.tryInitIntegratedServerCache(event.getServer(), FMLPaths.GAMEDIR.get());
        DimensionRegistry.registerAllDimensions(event.getServer());

        Platform platform = PlatformManager.getPlatform();
        UpdateMode mode = platform.getIncrementalUpdateMode();
        if (mode != UpdateMode.DISABLED) {
            IncrementalUpdateHandlerLogic.getInstance().start(event.getServer());
        }
    }

    private void onServerStopping(ServerStoppingEvent event) {
        IncrementalUpdateHandlerLogic.getInstance().stop();
    }

    private void onRegisterCommands(RegisterCommandsEvent event) {
        CacheGenerateCommand.register(event.getDispatcher(), "mapsyncer");
    }
}
