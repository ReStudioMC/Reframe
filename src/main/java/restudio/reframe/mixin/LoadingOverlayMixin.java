package restudio.reframe.mixin;

//#if MC >= 26.1
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#else
import net.minecraft.client.gui.GuiGraphics;
//#endif
//#if MC < 1.21.6
import net.minecraft.client.renderer.RenderType;
//#endif
import net.minecraft.client.gui.screens.LoadingOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import restudio.reframe.FullFrameGui;

import static restudio.reframe.mixin.GuiTargets.GRAPHICS;
import static restudio.reframe.mixin.GuiTargets.RENDER;

@Mixin(LoadingOverlay.class)
abstract class LoadingOverlayMixin {
    //#if MC >= 1.21.6
    @Redirect(method = RENDER, at = @At(value = "INVOKE", target = GRAPHICS + "fill(IIIII)V"))
    //#if MC >= 26.1
    private void reframe$loadingFade(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int color) {
    //#else
    private void reframe$loadingFade(GuiGraphics graphics, int x0, int y0, int x1, int y1, int color) {
    //#endif
        FullFrameGui.drawBackground(graphics, () -> graphics.fill(x0, y0, x1, y1, color));
    //#else
    @Redirect(method = RENDER, at = @At(value = "INVOKE", target = GRAPHICS + "fill(Lnet/minecraft/client/renderer/RenderType;IIIII)V"))
    private void reframe$loadingFade(GuiGraphics graphics, RenderType layer, int x0, int y0, int x1, int y1, int color) {
        FullFrameGui.drawBackground(graphics, () -> graphics.fill(layer, 0, 0, graphics.guiWidth(), graphics.guiHeight(), color));
    //#endif
    }
}
