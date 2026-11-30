package restudio.reframe;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@Mod(value = "reframe", dist = Dist.CLIENT)
public final class FrameNeoForge {
    public FrameNeoForge(ModContainer container) {
        FrameSettings.initialize(FMLPaths.CONFIGDIR.get());
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> new FrameOptionsScreen(parent));
    }
}
