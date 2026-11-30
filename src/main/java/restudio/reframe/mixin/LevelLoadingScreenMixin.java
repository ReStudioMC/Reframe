package restudio.reframe.mixin;

//#if MC >= 1.21.9
//#if MC >= 26.3
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
//#else
import com.mojang.blaze3d.pipeline.RenderPipeline;
//#endif
//#if MC >= 26.1
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#else
import net.minecraft.client.gui.GuiGraphics;
//#endif
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import restudio.reframe.FullFrameGui;

import static restudio.reframe.mixin.GuiTargets.BACKGROUND;
import static restudio.reframe.mixin.GuiTargets.GRAPHICS;
import static restudio.reframe.mixin.GuiTargets.PIPELINE;

@Mixin(LevelLoadingScreen.class)
abstract class LevelLoadingScreenMixin {
    @Redirect(method = BACKGROUND, at = @At(value = "INVOKE",
            target = GRAPHICS + "blitSprite(" + PIPELINE + "Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;IIII)V"))
    //#if MC >= 26.1
    private void reframe$netherBackground(GuiGraphicsExtractor graphics, RenderPipeline pipeline, TextureAtlasSprite sprite, int x, int y, int width, int height) {
    //#else
    private void reframe$netherBackground(GuiGraphics graphics, RenderPipeline pipeline, TextureAtlasSprite sprite, int x, int y, int width, int height) {
    //#endif
        FullFrameGui.drawBackground(graphics, () -> graphics.blitSprite(pipeline, sprite, x, y, width, height));
    }

    @Redirect(method = BACKGROUND, at = @At(value = "INVOKE",
            target = GRAPHICS + "fill(" + PIPELINE + "Lnet/minecraft/client/gui/render/TextureSetup;IIII)V"))
    //#if MC >= 26.1
    private void reframe$endBackground(GuiGraphicsExtractor graphics, RenderPipeline pipeline, TextureSetup texture, int x0, int y0, int x1, int y1) {
    //#else
    private void reframe$endBackground(GuiGraphics graphics, RenderPipeline pipeline, TextureSetup texture, int x0, int y0, int x1, int y1) {
    //#endif
        FullFrameGui.drawBackground(graphics, () -> graphics.fill(pipeline, texture, x0, y0, x1, y1));
    }
}
//#endif
