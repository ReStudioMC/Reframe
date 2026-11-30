package restudio.reframe;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

public final class FrameFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        FrameSettings.initialize(FabricLoader.getInstance().getConfigDir());
    }
}
