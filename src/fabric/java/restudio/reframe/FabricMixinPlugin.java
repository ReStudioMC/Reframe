package restudio.reframe;

import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.VersionParsingException;

import java.util.List;

public final class FabricMixinPlugin extends FrameMixinPlugin {
    @Override
    public List<String> getMixins() {
        FabricLoader loader = FabricLoader.getInstance();
        if (loader.getEnvironmentType() != EnvType.CLIENT) return List.of();
        String minecraft = FrameFabric.minecraftVersion();
        String minimum = FrameVariants.loaderVersion("fabric", minecraft);
        Version version = loader.getModContainer("fabricloader").orElseThrow().getMetadata().getVersion();
        try {
            if (version.compareTo(Version.parse(minimum)) < 0) {
                throw new IllegalStateException("ReFrame requires Fabric Loader " + minimum + " or newer on Minecraft " + minecraft);
            }
        } catch (VersionParsingException error) {
            throw new IllegalStateException("Invalid Fabric Loader version in the ReFrame version index", error);
        }
        return FrameVariants.mixins("fabric", minecraft);
    }
}
