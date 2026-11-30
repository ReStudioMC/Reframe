package restudio.reframe.mixin;

//#if MC >= 26.3
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.textures.GpuTextureView;
//#elseif MC >= 26.2
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.textures.GpuTextureView;
//#elseif MC >= 26.1
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
//#else
import com.mojang.blaze3d.platform.Window;
//#endif
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import restudio.reframe.Frame;
//#if MC >= 26.1
import restudio.reframe.FrameTexture;
//#else
import restudio.reframe.LegacyFrameRenderer;
//#endif
//#if MC >= 26.2
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
//#endif

@Mixin(Minecraft.class)
abstract class PresentMixin {
    //#if MC >= 26.1
    @Unique private final FrameTexture reframe$texture = new FrameTexture();
    //#else
    @Unique private final LegacyFrameRenderer reframe$renderer = new LegacyFrameRenderer();
    //#endif

    //#if MC >= 26.1
    @Inject(method = "renderFrame", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/platform/Window;updateFullscreenIfChanged()V", shift = At.Shift.AFTER))
    //#else
    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;render(Lnet/minecraft/client/DeltaTracker;Z)V"))
    //#endif
    private void reframe$begin(boolean render, CallbackInfo ci) {
        Minecraft minecraft = (Minecraft) (Object) this;
        Frame frame = Frame.of(minecraft.getWindow());
        if (frame != null && minecraft.isGameLoadFinished()) frame.begin();
    }

    //#if MC >= 26.2
    //#if MC >= 26.3
    @ModifyArgs(method = "renderFrame", at = @At(value = "INVOKE",
            target = "Lcom/mojang/renderpearl/api/device/GpuSurface;blitFromTexture(Lcom/mojang/renderpearl/api/commands/CommandEncoder;Lcom/mojang/renderpearl/api/textures/GpuTextureView;)V"))
    //#else
    @ModifyArgs(method = "renderFrame", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/GpuSurface;blitFromTexture(Lcom/mojang/blaze3d/systems/CommandEncoder;Lcom/mojang/blaze3d/textures/GpuTextureView;)V"))
    //#endif
    private void reframe$draw(Args arguments) {
        Frame frame = Frame.of(((Minecraft) (Object) this).getWindow());
        if (frame == null) return;
        CommandEncoder encoder = arguments.get(0);
        GpuTextureView destination = arguments.get(1);
        reframe$texture.composite(frame, encoder, destination);
    }
    //#elseif MC >= 26.1
    @Inject(method = "renderFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;blitToScreen()V"))
    private void reframe$draw(boolean render, CallbackInfo ci) {
        Minecraft minecraft = (Minecraft) (Object) this;
        Frame frame = Frame.of(minecraft.getWindow());
        if (frame == null) return;
        RenderTarget target = minecraft.getMainRenderTarget();
        GpuTextureView destination = target.getColorTextureView();
        if (destination != null) reframe$texture.composite(frame, RenderSystem.getDevice().createCommandEncoder(), destination);
    }
    //#else
    //#if MC >= 1.21.6
    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;blitToScreen()V", shift = At.Shift.AFTER))
    //#else
    @Inject(method = "runTick", at = {
            @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;blitToScreen(II)V", shift = At.Shift.AFTER),
            @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;blitToScreen()V", shift = At.Shift.AFTER)
    })
    //#endif
    private void reframe$draw(boolean render, CallbackInfo ci) {
        Window window = ((Minecraft) (Object) this).getWindow();
        Frame frame = Frame.of(window);
        if (frame != null) reframe$renderer.draw(frame, window.getWidth(), window.getHeight());
    }
    //#endif

    //#if MC >= 26.3
    @Inject(method = "close", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/device/GpuSurface;close()V"))
    //#elseif MC >= 26.2
    @Inject(method = "close", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/GpuSurface;close()V"))
    //#elseif MC >= 26.1
    @Inject(method = "close", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/GpuDevice;close()V"))
    //#else
    @Inject(method = "close", at = @At("HEAD"))
    //#endif
    private void reframe$releaseGraphics(CallbackInfo ci) {
        //#if MC >= 26.1
        reframe$texture.close();
        //#else
        Frame frame = Frame.of(((Minecraft) (Object) this).getWindow());
        if (frame != null) frame.releaseGraphics();
        reframe$renderer.close();
        //#endif
    }
}
