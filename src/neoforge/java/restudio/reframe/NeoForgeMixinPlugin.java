package restudio.reframe;

import net.neoforged.fml.loading.LoadingModList;
import org.spongepowered.asm.mixin.MixinEnvironment;

import java.util.List;

public final class NeoForgeMixinPlugin extends FrameMixinPlugin {
    @Override
    public List<String> getMixins() {
        if (MixinEnvironment.getCurrentEnvironment().getSide() != MixinEnvironment.Side.CLIENT) return List.of();
        return FrameVariants.mixins("neoforge", minecraftVersion());
    }

    @SuppressWarnings("removal")
    static String minecraftVersion() {
        return LoadingModList.get().getMods().stream()
                .filter(mod -> mod.getModId().equals("minecraft"))
                .findFirst().orElseThrow().getVersion().toString();
    }
}
