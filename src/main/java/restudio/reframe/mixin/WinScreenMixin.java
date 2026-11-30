package restudio.reframe.mixin;

//#if MC >= 26.3
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
//#elseif MC >= 1.21.6
import com.mojang.blaze3d.pipeline.RenderPipeline;
//#else
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
//#endif
//#if MC >= 26.1
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#else
import net.minecraft.client.gui.GuiGraphics;
//#endif
//#if MC >= 1.21.6
import net.minecraft.client.gui.render.TextureSetup;
//#endif
import net.minecraft.client.gui.screens.WinScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import restudio.reframe.FullFrameGui;

import static restudio.reframe.mixin.GuiTargets.BACKGROUND;
import static restudio.reframe.mixin.GuiTargets.GRAPHICS;
//#if MC >= 1.21.6
import static restudio.reframe.mixin.GuiTargets.PIPELINE;
//#endif
import static restudio.reframe.mixin.GuiTargets.RENDER;

@Mixin(WinScreen.class)
abstract class WinScreenMixin {
    //#if MC >= 26.1
    @Unique private static final String reframe$VIGNETTE = "extractVignette";
    @Shadow private void extractVignette(GuiGraphicsExtractor graphics) {
        throw new AssertionError();
    }
    //#else
    @Unique private static final String reframe$VIGNETTE = "renderVignette";
    @Shadow private void renderVignette(GuiGraphics graphics) {
        throw new AssertionError();
    }
    //#endif

    @Redirect(method = RENDER, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/WinScreen;" + reframe$VIGNETTE + "(" + GRAPHICS + ")V"))
    //#if MC >= 26.1
    private void reframe$creditsVignette(WinScreen screen, GuiGraphicsExtractor graphics) {
        FullFrameGui.drawBackground(graphics, () -> extractVignette(graphics));
    //#else
    private void reframe$creditsVignette(WinScreen screen, GuiGraphics graphics) {
        FullFrameGui.drawBackground(graphics, () -> renderVignette(graphics));
    //#endif
    }

    //#if MC < 1.21.6
    //#if MC >= 1.21.2
    @ModifyArgs(method = reframe$VIGNETTE, at = @At(value = "INVOKE",
            target = GRAPHICS + "blit(Ljava/util/function/Function;Lnet/minecraft/resources/ResourceLocation;IIFFIIII)V"))
    //#else
    @ModifyArgs(method = reframe$VIGNETTE, at = @At(value = "INVOKE",
            target = GRAPHICS + "blit(Lnet/minecraft/resources/ResourceLocation;IIIFFIIII)V"))
    //#endif
    private void reframe$vignetteDimensions(Args args, GuiGraphics graphics) {
        args.set(6, graphics.guiWidth());
        args.set(7, graphics.guiHeight());
        args.set(8, graphics.guiWidth());
        args.set(9, graphics.guiHeight());
    }
    //#endif

    //#if MC >= 1.21.6
    @Redirect(method = BACKGROUND, at = @At(value = "INVOKE",
            target = GRAPHICS + "fill(" + PIPELINE + "Lnet/minecraft/client/gui/render/TextureSetup;IIII)V"))
    //#if MC >= 26.1
    private void reframe$creditsBackground(GuiGraphicsExtractor graphics, RenderPipeline pipeline, TextureSetup texture, int x0, int y0, int x1, int y1) {
    //#else
    private void reframe$creditsBackground(GuiGraphics graphics, RenderPipeline pipeline, TextureSetup texture, int x0, int y0, int x1, int y1) {
    //#endif
        FullFrameGui.drawBackground(graphics, () -> graphics.fill(pipeline, texture, x0, y0, x1, y1));
    //#else
    @Redirect(method = BACKGROUND, at = @At(value = "INVOKE",
            target = GRAPHICS + "fillRenderType(Lnet/minecraft/client/renderer/RenderType;IIIII)V"))
    private void reframe$creditsBackground(GuiGraphics graphics, RenderType layer, int x0, int y0, int x1, int y1, int color) {
        FullFrameGui.drawBackground(graphics, () -> graphics.fillRenderType(layer, 0, 0, graphics.guiWidth(), graphics.guiHeight(), color));
    //#endif
    }
}
