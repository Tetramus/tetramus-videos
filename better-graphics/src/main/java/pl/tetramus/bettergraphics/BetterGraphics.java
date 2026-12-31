package pl.tetramus.bettergraphics;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import pl.tetramus.bettergraphics.client.ClientSetup;

@Mod(BetterGraphics.ID)
public final class BetterGraphics {
    public static final String ID = "bettergraphics";

    public BetterGraphics(FMLJavaModLoadingContext context) {
        if (FMLEnvironment.dist.isClient()) ClientSetup.init();
    }
}
