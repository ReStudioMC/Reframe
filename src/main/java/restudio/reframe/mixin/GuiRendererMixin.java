//#if MC >= 1.21.6
package restudio.reframe.mixin;

import com.mojang.blaze3d.platform.Window;
//#if MC >= 26.3
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTextureView;
//#else
import com.mojang.blaze3d.systems.RenderPass;
//#if MC >= 26.1
import com.mojang.blaze3d.textures.GpuTextureView;
//#if MC < 26.2
import com.mojang.blaze3d.buffers.GpuBufferSlice;
//#endif
//#endif
//#endif
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.GuiRenderer;
//#if MC >= 26.1
import net.minecraft.client.renderer.Panorama;
import net.minecraft.client.renderer.state.WindowRenderState;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.ColoredRectangleRenderState;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.joml.Matrix4f;
//#if MC < 26.2
import org.joml.Matrix4fc;
//#endif
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import restudio.reframe.FullFrameGui.Background;
//#else
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
//#endif
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import restudio.reframe.Frame;
import restudio.reframe.FullFrameGui;

@Mixin(GuiRenderer.class)
abstract class GuiRendererMixin {
    //#if MC >= 26.1
    @Shadow @Final private GuiRenderState renderState;
    @Unique private GpuTextureView reframe$panorama;
    @Unique private int reframe$width;
    //#endif
    @Unique private Frame.Area reframe$area;
    @Unique private int reframe$guiScale;
    @Unique private int reframe$height;
    @Unique private boolean reframe$skipDraw;

    @Inject(method = "render", at = @At("HEAD"))
    //#if MC >= 26.1 && MC < 26.2
    private void reframe$layout(GpuBufferSlice fog, CallbackInfo ci) {
    //#else
    private void reframe$layout(CallbackInfo ci) {
    //#endif
        Minecraft minecraft = Minecraft.getInstance();
        Window window = minecraft.getWindow();
        Frame frame = Frame.of(window);
        reframe$skipDraw = false;

        //#if MC >= 26.1
        //#if MC >= 26.2
        WindowRenderState state = minecraft.gameRenderer.gameRenderState().windowRenderState;
        //#else
        WindowRenderState state = minecraft.gameRenderer.getGameRenderState().windowRenderState;
        //#endif
        reframe$area = frame == null ? null : frame.guiViewport(state.width, state.height, state.guiScale);
        reframe$panorama = null;
        if (reframe$area == null) return;

        reframe$width = state.width;
        reframe$height = state.height;
        reframe$guiScale = state.guiScale;
        if (renderState.panoramaRenderState != null) {
            reframe$panorama = minecraft.getTextureManager().getTexture(Panorama.PANORAMA_OVERLAY).getTextureView();
        }
        //#else
        reframe$height = window.getHeight();
        reframe$guiScale = window.getGuiScale();
        reframe$area = frame == null ? null : frame.guiViewport(window.getWidth(), reframe$height, reframe$guiScale);
        //#endif
    }

    //#if MC >= 26.1
    //#if MC >= 26.3
    @ModifyArg(method = "draw", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/DynamicGpuData;writeTransform(Lorg/joml/Matrix4f;)Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;"))
    //#elseif MC >= 26.2
    @ModifyArg(method = "draw", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/DynamicUniforms;writeTransform(Lorg/joml/Matrix4f;)Lcom/mojang/blaze3d/buffers/GpuBufferSlice;"))
    //#else
    @ModifyArg(method = "draw", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/DynamicUniforms;writeTransform(Lorg/joml/Matrix4fc;Lorg/joml/Vector4fc;Lorg/joml/Vector3fc;Lorg/joml/Matrix4fc;)Lcom/mojang/blaze3d/buffers/GpuBufferSlice;"), index = 0)
    //#endif
    //#if MC >= 26.2
    private Matrix4f reframe$transform(Matrix4f matrix) {
    //#else
    private Matrix4fc reframe$transform(Matrix4fc matrix) {
    //#endif
        Frame.Area area = reframe$area;
        if (area == null) return matrix;
        //#if MC < 26.2
        Matrix4f transform = new Matrix4f(matrix);
        //#else
        Matrix4f transform = matrix;
        //#endif
        return transform.translate((float) area.left() / reframe$guiScale, (float) area.topInset(reframe$height) / reframe$guiScale, 0);
    }

    @ModifyVariable(method = "addElementToMesh", at = @At("HEAD"), argsOnly = true)
    private GuiElementRenderState reframe$expandBackground(GuiElementRenderState element) {
        if (element instanceof Background background) {
            element = background.element();
            if (reframe$area == null) return element;
            if (element instanceof ColoredRectangleRenderState rectangle) {
                return new ColoredRectangleRenderState(rectangle.pipeline(), rectangle.textureSetup(), reframe$fullFramePose(rectangle.pose(), background.cameraOverlay()),
                        rectangle.x0(), rectangle.y0(), rectangle.x1(), rectangle.y1(), rectangle.col1(), rectangle.col2(), FullFrameGui.FULL_FRAME, rectangle.bounds());
            }
            if (element instanceof BlitRenderState blit) return reframe$fullFrameBlit(blit, background.cameraOverlay());
        }
        if (reframe$panorama != null && element instanceof BlitRenderState blit && blit.textureSetup().texure0() == reframe$panorama) {
            return reframe$fullFrameBlit(blit, false);
        }
        return element;
    }

    @Unique
    private BlitRenderState reframe$fullFrameBlit(BlitRenderState blit, boolean cameraOverlay) {
        return new BlitRenderState(blit.pipeline(), blit.textureSetup(), reframe$fullFramePose(blit.pose(), cameraOverlay), blit.x0(), blit.y0(), blit.x1(), blit.y1(),
                blit.u0(), blit.u1(), blit.v0(), blit.v1(), blit.color(), FullFrameGui.FULL_FRAME, blit.bounds());
    }

    @Unique
    private Matrix3x2f reframe$fullFramePose(Matrix3x2fc pose, boolean cameraOverlay) {
        Frame.Area area = reframe$area;
        Matrix3x2f fullFrame = new Matrix3x2f().translation((float) -area.left() / reframe$guiScale, (float) -area.topInset(reframe$height) / reframe$guiScale);
        if (!cameraOverlay) {
            fullFrame.scale((float) reframe$width / Math.max(area.width(), reframe$guiScale), (float) reframe$height / Math.max(area.height(), reframe$guiScale));
        }
        return fullFrame.mul(pose);
    }

    //#else
    @ModifyArgs(method = "draw", at = @At(value = "INVOKE", target = "Lorg/joml/Matrix4f;setTranslation(FFF)Lorg/joml/Matrix4f;", remap = false))
    private void reframe$translate(Args args) {
        Frame.Area area = reframe$area;
        if (area == null) return;
        args.set(0, (float) area.left() / reframe$guiScale);
        args.set(1, (float) area.topInset(reframe$height) / reframe$guiScale);
    }

    @Redirect(method = "addElementToMesh", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/render/state/GuiElementRenderState;scissorArea()Lnet/minecraft/client/gui/navigation/ScreenRectangle;"))
    private ScreenRectangle reframe$drawArea(GuiElementRenderState element) {
        if (reframe$area != null && element instanceof FullFrameGui.Element marker && marker.reframe$isFullFrame()) return FullFrameGui.FULL_FRAME;
        return element.scissorArea();
    }

    //#endif

    //#if MC >= 26.3
    @Redirect(method = "executeDraw", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/RenderPass;disableScissor()V"))
    //#else
    @Redirect(method = "executeDraw", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderPass;disableScissor()V"))
    //#endif
    private void reframe$clipGui(RenderPass pass) {
        Frame.Area area = reframe$area;
        if (area == null) pass.disableScissor();
        else pass.enableScissor(area.left(), area.bottom(), area.width(), area.height());
    }

    @Inject(method = "enableScissor", at = @At("HEAD"), cancellable = true)
    private void reframe$scissor(ScreenRectangle rectangle, RenderPass pass, CallbackInfo ci) {
        Frame.Area area = reframe$area;
        if (area == null) return;
        ci.cancel();
        if (rectangle == FullFrameGui.FULL_FRAME) {
            pass.disableScissor();
            return;
        }

        int scale = reframe$guiScale;
        int width = area.width();
        int height = area.height();
        int left = Math.clamp((long) rectangle.left() * scale, 0, width);
        int right = Math.clamp((long) rectangle.right() * scale, 0, width);
        int top = Math.clamp((long) rectangle.top() * scale, 0, height);
        int bottom = Math.clamp((long) rectangle.bottom() * scale, 0, height);
        reframe$skipDraw = right <= left || bottom <= top;
        if (!reframe$skipDraw) pass.enableScissor(area.left() + left, area.top() - bottom, right - left, bottom - top);
    }

    //#if MC >= 26.2
    //#if MC >= 26.3
    @Redirect(method = "executeDraw", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/RenderPass;drawIndexed(IIIII)V"))
    //#else
    @Redirect(method = "executeDraw", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderPass;drawIndexed(IIIII)V"))
    //#endif
    private void reframe$drawClipped(RenderPass pass, int indexCount, int instanceCount, int firstIndex, int baseVertex, int firstInstance) {
        if (!reframe$skipDraw) pass.drawIndexed(indexCount, instanceCount, firstIndex, baseVertex, firstInstance);
        reframe$skipDraw = false;
    }
    //#else
    @Redirect(method = "executeDraw", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderPass;drawIndexed(IIII)V"))
    private void reframe$drawClipped(RenderPass pass, int baseVertex, int firstIndex, int indexCount, int instanceCount) {
        if (!reframe$skipDraw) pass.drawIndexed(baseVertex, firstIndex, indexCount, instanceCount);
        reframe$skipDraw = false;
    }
    //#endif
}
//#endif
