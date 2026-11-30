//#if MC >= 1.21.6 && MC < 26.1
package restudio.reframe.mixin;

import net.minecraft.client.gui.render.state.BlitRenderState;
import net.minecraft.client.gui.render.state.ColoredRectangleRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import restudio.reframe.FullFrameGui;

@Mixin({BlitRenderState.class, ColoredRectangleRenderState.class})
abstract class FullFrameElementMixin implements FullFrameGui.Element {
    @Unique private boolean reframe$fullFrame;

    @Override
    public void reframe$markFullFrame() {
        reframe$fullFrame = true;
    }

    @Override
    public boolean reframe$isFullFrame() {
        return reframe$fullFrame;
    }
}
//#endif
