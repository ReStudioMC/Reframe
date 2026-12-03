package restudio.reframe;

import net.fabricmc.loader.api.LanguageAdapter;
import net.fabricmc.loader.api.LanguageAdapterException;
import net.fabricmc.loader.api.ModContainer;

public final class FrameLanguageAdapter implements LanguageAdapter {
    @Override
    public <T> T create(ModContainer mod, String value, Class<T> type) throws LanguageAdapterException {
        String implementation = FrameVariants.implementation("fabric", FrameFabric.minecraftVersion(), value);
        return LanguageAdapter.getDefault().create(mod, implementation, type);
    }
}
