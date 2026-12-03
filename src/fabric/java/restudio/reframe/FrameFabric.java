package restudio.reframe;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

public final class FrameFabric implements ClientModInitializer {
    static String minecraftVersion() {
        return FabricLoader.getInstance().getModContainer("minecraft").orElseThrow().getMetadata().getVersion().getFriendlyString();
    }

    @Override
    public void onInitializeClient() {
        FrameSettings.initialize(FabricLoader.getInstance().getConfigDir());
    }
}
