//#if MC < 1.21.6
package restudio.reframe.mixin;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import restudio.reframe.FullFrameGui;

@Mixin(Gui.class)
abstract class GuiMixin {
    @Inject(method = {"renderCameraOverlays", "renderCrosshair", "renderSleepOverlay"}, at = @At("HEAD"))
    private void reframe$fullFrame(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
        ((FullFrameGui) (Object) graphics).reframe$beginCameraOverlay();
    }

    @Inject(method = {"renderCameraOverlays", "renderCrosshair", "renderSleepOverlay"}, at = @At("RETURN"))
    private void reframe$endFullFrame(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
        ((FullFrameGui) (Object) graphics).reframe$endCameraOverlay();
    }
}
//#endif
