//#if MC >= 1.21.6
package restudio.reframe.mixin;

import net.minecraft.client.DeltaTracker;
//#if MC >= 26.1
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#else
import net.minecraft.client.gui.GuiGraphics;
//#endif
//#if MC >= 26.2
import net.minecraft.client.gui.Hud;
//#else
import net.minecraft.client.gui.Gui;
//#endif
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import restudio.reframe.FullFrameGui;

//#if MC >= 26.2
@Mixin(Hud.class)
//#else
@Mixin(Gui.class)
//#endif
abstract class HudMixin {
    //#if MC >= 26.1
    @Inject(method = {"extractCameraOverlays", "extractCrosshair"}, at = @At("HEAD"))
    private void reframe$beginCameraOverlay(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
    //#else
    @Inject(method = {"renderCameraOverlays", "renderCrosshair"}, at = @At("HEAD"))
    private void reframe$beginCameraOverlay(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
    //#endif
        ((FullFrameGui) (Object) graphics).reframe$beginCameraOverlay();
    }

    //#if MC >= 26.1
    @Inject(method = {"extractCameraOverlays", "extractCrosshair"}, at = @At("RETURN"))
    private void reframe$endCameraOverlay(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
    //#else
    @Inject(method = {"renderCameraOverlays", "renderCrosshair"}, at = @At("RETURN"))
    private void reframe$endCameraOverlay(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
    //#endif
        ((FullFrameGui) (Object) graphics).reframe$endCameraOverlay();
    }

    //#if MC >= 26.1
    @Redirect(method = {"extractVignette", "extractSpyglassOverlay", "extractTextureOverlay", "extractPortalOverlay", "extractConfusionOverlay", "extractCrosshair"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;guiWidth()I"))
    private int reframe$cameraWidth(GuiGraphicsExtractor graphics) {
        return ((FullFrameGui) graphics).reframe$cameraWidth();
    }

    @Redirect(method = {"extractVignette", "extractSpyglassOverlay", "extractTextureOverlay", "extractPortalOverlay", "extractConfusionOverlay", "extractCrosshair"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;guiHeight()I"))
    private int reframe$cameraHeight(GuiGraphicsExtractor graphics) {
        return ((FullFrameGui) graphics).reframe$cameraHeight();
    }

    @Redirect(method = "extractSleepOverlay", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"))
    private void reframe$sleepOverlay(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int color) {
    //#else
    @Redirect(method = "renderSleepOverlay", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;fill(IIIII)V"))
    private void reframe$sleepOverlay(GuiGraphics graphics, int x0, int y0, int x1, int y1, int color) {
    //#endif
        FullFrameGui.drawBackground(graphics, () -> graphics.fill(x0, y0, x1, y1, color));
    }
}
//#endif
