package dev.netherroofscout;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod(NetherRoofScout.MODID)
public final class NetherRoofScout {
    public static final String MODID = "netherroofscout";

    public NetherRoofScout(FMLJavaModLoadingContext context) {
        if (FMLEnvironment.dist != Dist.CLIENT) return;
        context.registerConfig(ModConfig.Type.CLIENT, Config.SPEC);
        Client.init(context);
    }

    /** Osobna klasa, żeby serwer dedykowany nie ładował klas klienta. */
    private static final class Client {
        static void init(FMLJavaModLoadingContext context) {
            RegisterKeyMappingsEvent.BUS.addListener(ClientHandler::registerKeys);
            FMLClientSetupEvent.getBus(context.getModBusGroup())
                    .addListener(event -> event.enqueueWork(() -> new ClientHandler().register()));
        }
    }
}
