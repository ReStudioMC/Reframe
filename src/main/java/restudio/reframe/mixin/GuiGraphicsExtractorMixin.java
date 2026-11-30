package restudio.reframe.mixin;

//#if MC >= 26.1
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import restudio.reframe.Frame;
import restudio.reframe.FullFrameGui;

@Mixin(GuiGraphicsExtractor.class)
abstract class GuiGraphicsExtractorMixin implements FullFrameGui {
    @Shadow @Final private Minecraft minecraft;
    @Shadow public abstract int guiWidth();
    @Shadow public abstract int guiHeight();
    @Unique private boolean reframe$background;
    @Unique private int reframe$cameraDepth;
    @Unique private int reframe$cameraWidth;
    @Unique private int reframe$cameraHeight;

    @Override
    public void reframe$drawBackground(Runnable draw) {
        Window window = minecraft.getWindow();
        Frame frame = Frame.of(window);
        if (frame == null || window.getGuiScale() <= 0 || frame.guiArea(window.getWidth(), window.getHeight()) == null) {
            draw.run();
            return;
        }
        boolean previous = reframe$background;
        reframe$background = true;
        try {
            draw.run();
        } finally {
            reframe$background = previous;
        }
    }

    @Override
    public void reframe$beginCameraOverlay() {
        if (++reframe$cameraDepth != 1) return;
        Window window = minecraft.getWindow();
        Frame frame = Frame.of(window);
        int guiScale = window.getGuiScale();
        int width = window.getWidth();
        int height = window.getHeight();
        if (frame == null || guiScale <= 0 || frame.guiArea(width, height) == null) return;
        reframe$cameraWidth = Math.ceilDiv(width, guiScale);
        reframe$cameraHeight = Math.ceilDiv(height, guiScale);
    }

    @Override
    public void reframe$endCameraOverlay() {
        if (--reframe$cameraDepth != 0) return;
        reframe$cameraWidth = 0;
        reframe$cameraHeight = 0;
    }

    @Override
    public int reframe$cameraWidth() {
        return reframe$cameraWidth == 0 ? guiWidth() : reframe$cameraWidth;
    }

    @Override
    public int reframe$cameraHeight() {
        return reframe$cameraHeight == 0 ? guiHeight() : reframe$cameraHeight;
    }

    @ModifyArg(method = {"innerFill",
            //#if MC >= 26.3
            "innerBlit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Lcom/mojang/renderpearl/api/textures/GpuSampler;IIIIFFFFI)V"
            //#else
            "innerBlit(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lcom/mojang/blaze3d/textures/GpuTextureView;Lcom/mojang/blaze3d/textures/GpuSampler;IIIIFFFFI)V"
            //#endif
    }, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/state/gui/GuiRenderState;addGuiElement(Lnet/minecraft/client/renderer/state/gui/GuiElementRenderState;)V"))
    private GuiElementRenderState reframe$markBackground(GuiElementRenderState element) {
        boolean camera = reframe$cameraWidth != 0;
        return (reframe$background || camera) && element.scissorArea() == null ? new Background(element, camera) : element;
    }
}
//#endif
