package restudio.reframe.mixin;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import restudio.reframe.Frame;
//#if MC >= 1.21.6 && MC < 26.1
import restudio.reframe.LegacyWindow;
//#endif

@Mixin(Window.class)
abstract class GuiWindowMixin {
    @Shadow private int guiScaledWidth;
    @Shadow private int guiScaledHeight;

    @Redirect(method = "calculateScale", at = @At(value = "FIELD", target = "Lcom/mojang/blaze3d/platform/Window;framebufferWidth:I"))
    private int reframe$guiWidth(Window window) {
        Frame.Area area = reframe$guiArea(window);
        return area == null ? window.getWidth() : area.width();
    }

    @Redirect(method = "calculateScale", at = @At(value = "FIELD", target = "Lcom/mojang/blaze3d/platform/Window;framebufferHeight:I"))
    private int reframe$guiHeight(Window window) {
        Frame.Area area = reframe$guiArea(window);
        return area == null ? window.getHeight() : area.height();
    }

    @Inject(method = "setGuiScale", at = @At("TAIL"))
    //#if MC < 1.21.6
    private void reframe$fitGui(double guiScale, CallbackInfo ci) {
        int scale = (int) guiScale;
    //#else
    private void reframe$fitGui(int scale, CallbackInfo ci) {
    //#endif
        Frame.Area area = reframe$guiArea((Window) (Object) this);
        if (area == null || scale <= 0) return;
        guiScaledWidth = area.guiWidth(scale);
        guiScaledHeight = area.guiHeight(scale);
    }

    @Inject(method = "onResize", at = @At("RETURN"))
    //#if MC >= 26.3
    private void reframe$syncGuiWithWindowSize(int width, int height, CallbackInfo ci) {
    //#else
    private void reframe$syncGuiWithWindowSize(long handle, int width, int height, CallbackInfo ci) {
    //#endif
        Window window = (Window) (Object) this;
        if (width <= 0 || height <= 0) return;
        //#if MC >= 26.3
        if (window.isIconified()) return;
        //#elseif MC >= 26.1
        if (handle != window.handle() || window.isMinimized()) return;
        //#elseif MC >= 1.21.6
        if (handle != ((LegacyWindow) (Object) window).reframe$handle() || window.isMinimized()) return;
        //#else
        if (handle != window.getWindow()) return;
        //#endif
        Frame.Area area = reframe$guiArea(window);
        //#if MC < 1.21.6
        int scale = (int) window.getGuiScale();
        //#else
        int scale = window.getGuiScale();
        //#endif
        if (area == null || scale <= 0 || guiScaledWidth == area.guiWidth(scale) && guiScaledHeight == area.guiHeight(scale)) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.getWindow() != window || minecraft.gui == null) return;
        //#if MC >= 26.1
        minecraft.resizeGui();
        //#else
        minecraft.resizeDisplay();
        //#endif
    }

    @Unique
    private static Frame.Area reframe$guiArea(Window window) {
        Frame frame = Frame.of(window);
        return frame == null ? null : frame.guiArea(window.getWidth(), window.getHeight());
    }
}
