package restudio.reframe.mixin;

//#if MC >= 26.1 && MC < 26.3
import com.mojang.blaze3d.opengl.GlBackend;
//#endif
import com.mojang.blaze3d.platform.DisplayData;
//#if MC >= 26.2
import com.mojang.blaze3d.platform.MonitorManager;
//#elseif MC < 26.1
import com.mojang.blaze3d.platform.ScreenManager;
//#endif
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.platform.WindowEventHandler;
//#if MC >= 26.3
import com.mojang.renderpearl.api.device.GpuBackend;
//#elseif MC >= 26.1
import com.mojang.blaze3d.systems.GpuBackend;
//#endif
//#if MC >= 26.2 && MC < 26.3
import com.mojang.blaze3d.vulkan.VulkanBackend;
//#endif
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
//#if MC >= 26.1
import org.spongepowered.asm.mixin.Shadow;
//#endif
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import restudio.reframe.Frame;
//#if MC >= 1.21.6 && MC < 26.1
import restudio.reframe.LegacyWindow;
//#endif
import restudio.reframe.WindowAccess;

@Mixin(Window.class)
abstract class WindowMixin implements Frame.Host {
    //#if MC >= 26.3
    @Shadow private boolean fullscreen;
    @Shadow private boolean fullscreenRequested;
    //#elseif MC >= 26.1
    @Shadow private boolean actuallyFullscreen;
    //#endif
    @Unique private Frame reframe$frame;

    //#if MC >= 26.3
    @Inject(method = "<init>(Lcom/mojang/blaze3d/platform/WindowEventHandler;Lcom/mojang/blaze3d/platform/DisplayData;Ljava/lang/String;ZLjava/lang/String;Lcom/mojang/blaze3d/platform/MonitorManager;Lcom/mojang/renderpearl/api/device/GpuBackend;I)V", at = @At("RETURN"))
    private void reframe$initialize(WindowEventHandler events, DisplayData display, String videoMode, boolean exclusiveFullscreen,
                                    String title, MonitorManager monitors, GpuBackend backend, int monitorIndex, CallbackInfo ci) {
    //#elseif MC >= 26.2
    @Inject(method = "<init>", at = @At("RETURN"))
    private void reframe$initialize(WindowEventHandler events, DisplayData display, String videoMode, boolean exclusiveFullscreen,
                                    String title, MonitorManager monitors, GpuBackend backend, CallbackInfo ci) {
        if (!(backend instanceof GlBackend || backend instanceof VulkanBackend)) return;
    //#elseif MC >= 26.1
    @Inject(method = "<init>", at = @At("RETURN"))
    private void reframe$initialize(WindowEventHandler events, DisplayData display, String videoMode,
                                    String title, GpuBackend backend, CallbackInfo ci) {
        if (!(backend instanceof GlBackend)) return;
    //#else
    @Inject(method = "<init>", at = @At("RETURN"))
    private void reframe$initialize(WindowEventHandler events, ScreenManager monitors, DisplayData display, String videoMode,
                                    String title, CallbackInfo ci) {
    //#endif
        if (!WindowAccess.supported()) return;
        Window window = (Window) (Object) this;
        //#if MC >= 26.3
        reframe$frame = new Frame(window, window.handle(), title, () -> fullscreenRequested, () -> Minecraft.getInstance().resizeGui());
        //#elseif MC >= 26.1
        reframe$frame = new Frame(window, window.handle(), title, window::isFullscreen, () -> Minecraft.getInstance().resizeGui());
        //#elseif MC >= 1.21.6
        reframe$frame = new Frame(window, ((LegacyWindow) (Object) this).reframe$handle(), title, window::isFullscreen,
                () -> Minecraft.getInstance().resizeDisplay());
        //#else
        reframe$frame = new Frame(window, window.getWindow(), title, window::isFullscreen, () -> Minecraft.getInstance().resizeDisplay());
        reframe$frame.setCloseCallback(() -> Minecraft.getInstance().stop());
        //#endif
    }

    @Override
    public Frame reframe$getFrame() {
        return reframe$frame;
    }

    @Inject(method = "setTitle", at = @At("HEAD"))
    private void reframe$setTitle(String title, CallbackInfo ci) {
        if (reframe$frame != null) reframe$frame.setTitle(title);
    }

    //#if MC >= 1.21.6
    @Inject(method = "setWindowCloseCallback", at = @At("HEAD"))
    private void reframe$setCloseCallback(Runnable callback, CallbackInfo ci) {
        if (reframe$frame != null) reframe$frame.setCloseCallback(callback);
    }
    //#endif

    //#if MC >= 26.1
    @Inject(method = "updateFullscreenIfChanged", at = @At("HEAD"))
    //#else
    @Inject(method = "updateFullscreen", at = @At("HEAD"))
    //#endif
    private void reframe$enterFullscreen(CallbackInfo ci) {
        if (reframe$frame == null) return;
        //#if MC >= 26.3
        if (!fullscreen && fullscreenRequested) reframe$frame.detach();
        //#elseif MC >= 26.1
        if (!actuallyFullscreen && ((Window) (Object) this).isFullscreen()) reframe$frame.detach();
        //#else
        if (((Window) (Object) this).isFullscreen()) reframe$frame.detach();
        //#endif
    }

    //#if MC >= 26.1
    @Inject(method = "close", at = @At("HEAD"))
    private void reframe$releaseGraphics(CallbackInfo ci) {
        if (reframe$frame != null) reframe$frame.releaseGraphics();
    }
    //#endif

    @Inject(method = "close", at = @At("RETURN"))
    private void reframe$windowDestroyed(CallbackInfo ci) {
        reframe$frame = null;
    }
}
