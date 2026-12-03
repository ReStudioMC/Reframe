package restudio.reframe;

import net.minecraft.client.gui.screens.Screen;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

public final class FrameNeoForgeConfig implements IConfigScreenFactory {
    @Override
    public Screen createScreen(ModContainer mod, Screen parent) {
        return new FrameOptionsScreen(parent);
    }
}
