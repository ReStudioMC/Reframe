package restudio.reframe.mixin;

//#if MC < 26.1
import com.mojang.blaze3d.platform.Window;
//#if MC < 1.21.6
import com.mojang.blaze3d.vertex.PoseStack;
//#endif
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
//#if MC >= 1.21.6
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;
import org.spongepowered.asm.mixin.Final;
//#else
import net.minecraft.client.renderer.MultiBufferSource;
//#endif
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
//#if MC >= 1.21.6
import org.spongepowered.asm.mixin.injection.ModifyArg;
//#else
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//#endif
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//#if MC < 1.21.6
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
//#endif
import restudio.reframe.Frame;
import restudio.reframe.FullFrameGui;

@Mixin(GuiGraphics.class)
abstract class GuiGraphicsMixin implements FullFrameGui {
//#if MC >= 1.21.6
    @Shadow @Final private Minecraft minecraft;
    @Shadow public abstract Matrix3x2fStack pose();
//#else
    @Shadow public abstract PoseStack pose();
    @Unique private Frame.Area reframe$viewport;
    @Unique private double reframe$scale;
    @Unique private int reframe$width;
    @Unique private int reframe$height;
//#endif
    @Unique private int reframe$fullDepth;
    @Unique private boolean reframe$fullFrame;
    @Unique private int reframe$cameraWidth;
    @Unique private int reframe$cameraHeight;

    //#if MC < 1.21.6
    @Inject(method = "<init>(Lnet/minecraft/client/Minecraft;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;)V", at = @At("RETURN"))
    private void reframe$viewport(Minecraft minecraft, MultiBufferSource.BufferSource buffers, CallbackInfo ci) {
        Window window = minecraft.getWindow();
        Frame frame = Frame.of(window);
        if (frame == null) return;
        reframe$scale = window.getGuiScale();
        if (reframe$scale < 1) return;
        reframe$width = window.getWidth();
        reframe$height = window.getHeight();
        reframe$viewport = frame.guiViewport(reframe$width, reframe$height, (int) reframe$scale);
        if (reframe$viewport != null) pose().translate(reframe$viewport.left() / reframe$scale, reframe$viewport.topInset(reframe$height) / reframe$scale, 0);
    }
    //#endif

    @Override
    public void reframe$drawBackground(Runnable draw) {
        reframe$beginFullFrame(false);
        try {
            draw.run();
        } finally {
            reframe$endFullFrame();
        }
    }

    @Override
    public void reframe$beginCameraOverlay() {
        reframe$beginFullFrame(true);
    }

    @Override
    public void reframe$endCameraOverlay() {
        reframe$endFullFrame();
    }

    @Unique
    private void reframe$beginFullFrame(boolean cameraOverlay) {
        if (reframe$fullDepth++ != 0) return;
        //#if MC >= 1.21.6
        Window window = minecraft.getWindow();
        Frame frame = Frame.of(window);
        int scale = window.getGuiScale();
        int width = window.getWidth();
        int height = window.getHeight();
        Frame.Area area = frame == null ? null : frame.guiViewport(width, height, scale);
        if (area == null) return;
        Matrix3x2fStack pose = pose();
        Matrix3x2f original = new Matrix3x2f(pose);
        pose.pushMatrix().translation(-(float) area.left() / scale, -(float) area.topInset(height) / scale);
        if (cameraOverlay) {
            reframe$cameraWidth = Math.ceilDiv(width, scale);
            reframe$cameraHeight = Math.ceilDiv(height, scale);
        } else {
            pose.scale((float) width / Math.max(area.width(), scale), (float) height / Math.max(area.height(), scale));
        }
        pose.mul(original);
        //#else
        if (reframe$viewport == null) return;
        pose().pushPose();
        pose().translate(-reframe$viewport.left() / reframe$scale, -reframe$viewport.topInset(reframe$height) / reframe$scale, 0);
        reframe$cameraWidth = (int) Math.ceil(reframe$width / reframe$scale);
        reframe$cameraHeight = (int) Math.ceil(reframe$height / reframe$scale);
        //#endif
        reframe$fullFrame = true;
    }

    @Unique
    private void reframe$endFullFrame() {
        if (--reframe$fullDepth != 0 || !reframe$fullFrame) return;
        //#if MC >= 1.21.6
        pose().popMatrix();
        //#else
        pose().popPose();
        //#endif
        reframe$fullFrame = false;
        reframe$cameraWidth = 0;
        reframe$cameraHeight = 0;
    }

    @Inject(method = "guiWidth", at = @At("HEAD"), cancellable = true)
    private void reframe$fullWidth(CallbackInfoReturnable<Integer> result) {
        if (reframe$cameraWidth > 0) result.setReturnValue(reframe$cameraWidth);
    }

    @Inject(method = "guiHeight", at = @At("HEAD"), cancellable = true)
    private void reframe$fullHeight(CallbackInfoReturnable<Integer> result) {
        if (reframe$cameraHeight > 0) result.setReturnValue(reframe$cameraHeight);
    }

    //#if MC >= 1.21.6
    @ModifyArg(method = {"submitColoredRectangle", "submitBlit"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/render/state/GuiRenderState;submitGuiElement(Lnet/minecraft/client/gui/render/state/GuiElementRenderState;)V"))
    private GuiElementRenderState reframe$markFullFrame(GuiElementRenderState element) {
        if (reframe$fullFrame && element.scissorArea() == null && element instanceof FullFrameGui.Element marker) marker.reframe$markFullFrame();
        return element;
    }
    //#else
    @ModifyArgs(method = "applyScissor", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;enableScissor(IIII)V"))
    private void reframe$moveScissor(Args args) {
        Frame.Area area = reframe$viewport;
        if (area == null || reframe$fullDepth > 0) return;
        int x = (int) args.get(0) + area.left();
        int y = (int) args.get(1) - area.topInset(reframe$height);
        int left = Math.max(x, area.left());
        int bottom = Math.max(y, area.bottom());
        args.set(0, left);
        args.set(1, bottom);
        args.set(2, Math.max(0, Math.min(x + (int) args.get(2), area.right()) - left));
        args.set(3, Math.max(0, Math.min(y + (int) args.get(3), area.top()) - bottom));
    }
    //#endif
}
//#endif
