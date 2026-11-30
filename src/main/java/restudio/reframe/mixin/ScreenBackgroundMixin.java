package restudio.reframe.mixin;

//#if MC >= 26.1
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#else
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.PanoramaRenderer;
//#endif
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import restudio.reframe.FullFrameGui;

import static restudio.reframe.mixin.GuiTargets.GRAPHICS;

@Mixin(Screen.class)
abstract class ScreenBackgroundMixin {
    //#if MC >= 26.1
    @Unique private static final String reframe$MENU = "extractMenuBackground";
    @Unique private static final String reframe$TRANSPARENT = "extractTransparentBackground";

    @Shadow protected abstract void extractMenuBackground(GuiGraphicsExtractor graphics, int x, int y, int width, int height);
    //#else
    @Unique private static final String reframe$MENU = "renderMenuBackground";
    @Unique private static final String reframe$TRANSPARENT = "renderTransparentBackground";

    @Shadow protected abstract void renderMenuBackground(GuiGraphics graphics, int x, int y, int width, int height);
    //#endif

    @Redirect(method = reframe$MENU + "(" + GRAPHICS + ")V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;" + reframe$MENU + "(" + GRAPHICS + "IIII)V"))
    //#if MC >= 26.1
    private void reframe$menuBackground(Screen screen, GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
        FullFrameGui.drawBackground(graphics, () -> extractMenuBackground(graphics, x, y, width, height));
    //#else
    private void reframe$menuBackground(Screen screen, GuiGraphics graphics, int x, int y, int width, int height) {
        //#if MC >= 1.21.6
        FullFrameGui.drawBackground(graphics, () -> renderMenuBackground(graphics, x, y, width, height));
        //#else
        FullFrameGui.drawBackground(graphics, () -> renderMenuBackground(graphics, 0, 0, graphics.guiWidth(), graphics.guiHeight()));
        //#endif
    //#endif
    }

    @Redirect(method = reframe$TRANSPARENT, at = @At(value = "INVOKE", target = GRAPHICS + "fillGradient(IIIIII)V"))
    //#if MC >= 26.1
    private void reframe$transparentBackground(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int top, int bottom) {
    //#else
    private void reframe$transparentBackground(GuiGraphics graphics, int x0, int y0, int x1, int y1, int top, int bottom) {
    //#endif
        //#if MC >= 1.21.6
        FullFrameGui.drawBackground(graphics, () -> graphics.fillGradient(x0, y0, x1, y1, top, bottom));
        //#else
        FullFrameGui.drawBackground(graphics, () -> graphics.fillGradient(0, 0, graphics.guiWidth(), graphics.guiHeight(), top, bottom));
        //#endif
    }

    //#if MC >= 1.21.6 && MC < 26.1
    @Redirect(method = "renderPanorama", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/PanoramaRenderer;render(" + GRAPHICS + "IIZ)V"))
    private void reframe$panorama(PanoramaRenderer panorama, GuiGraphics graphics, int width, int height, boolean advance) {
        FullFrameGui.drawBackground(graphics, () -> panorama.render(graphics, width, height, advance));
    }
    //#elseif MC < 1.21.6
    @Redirect(method = "renderPanorama", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/PanoramaRenderer;render(" + GRAPHICS + "IIFF)V"))
    private void reframe$panorama(PanoramaRenderer panorama, GuiGraphics graphics, int width, int height, float alpha, float delta) {
        FullFrameGui.drawBackground(graphics, () -> panorama.render(graphics, graphics.guiWidth(), graphics.guiHeight(), alpha, delta));
    }
    //#endif
}
