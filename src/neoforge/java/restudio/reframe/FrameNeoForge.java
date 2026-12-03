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
        String implementation = FrameVariants.implementation("neoforge", NeoForgeMixinPlugin.minecraftVersion(), "FrameNeoForgeConfig");
        try {
            IConfigScreenFactory factory = Class.forName(implementation).asSubclass(IConfigScreenFactory.class).getConstructor().newInstance();
            container.registerExtensionPoint(IConfigScreenFactory.class, factory);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not load ReFrame config screen " + implementation, exception);
        }
    }
}
