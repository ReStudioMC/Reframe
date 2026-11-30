package restudio.reframe.mixin;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
//#if MC >= 1.21.9
import net.minecraft.client.input.MouseButtonInfo;
//#endif
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
//#if MC < 1.21.6
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
//#else
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//#endif
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import restudio.reframe.Frame;
//#if MC >= 1.21.6 && MC < 26.1
import restudio.reframe.LegacyWindow;
//#endif

//#if MC >= 26.3
import static org.lwjgl.sdl.SDLMouse.SDL_BUTTON_LEFT;
//#endif

@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow private double xpos;
    @Shadow private double ypos;
    @Shadow private boolean mouseGrabbed;

    //#if MC >= 1.21.6
    @Inject(method = "getScaledXPos(Lcom/mojang/blaze3d/platform/Window;D)D", at = @At("HEAD"), cancellable = true)
    private static void reframe$scaleX(Window window, double x, CallbackInfoReturnable<Double> result) {
        Frame frame = Frame.of(window);
        if (frame != null) result.setReturnValue(frame.scaledX(x));
    }

    @Inject(method = "getScaledYPos(Lcom/mojang/blaze3d/platform/Window;D)D", at = @At("HEAD"), cancellable = true)
    private static void reframe$scaleY(Window window, double y, CallbackInfoReturnable<Double> result) {
        Frame frame = Frame.of(window);
        if (frame != null) result.setReturnValue(frame.scaledY(y));
    }
    //#endif

    //#if MC >= 1.21.9
    @Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
    private void reframe$button(long handle, MouseButtonInfo input, int action, CallbackInfo ci) {
        //#if MC >= 26.3
        int button = input.button() - SDL_BUTTON_LEFT;
        //#else
        int button = input.button();
        //#endif
    //#else
    @Inject(method = "onPress", at = @At("HEAD"), cancellable = true)
    private void reframe$button(long handle, int button, int action, int modifiers, CallbackInfo ci) {
    //#endif
        Frame frame = reframe$frame(handle);
        if (frame != null && frame.handleButton(xpos, ypos, button, action, mouseGrabbed)) ci.cancel();
    }

    @Inject(method = "onMove", at = @At("TAIL"))
    //#if MC >= 26.3
    private void reframe$move(long handle, double x, double y, double deltaX, double deltaY, CallbackInfo ci) {
    //#else
    private void reframe$move(long handle, double x, double y, CallbackInfo ci) {
    //#endif
        Frame frame = reframe$frame(handle);
        if (frame != null) frame.move();
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void reframe$scroll(long handle, double x, double y, CallbackInfo ci) {
        Frame frame = reframe$frame(handle);
        if (frame != null && !mouseGrabbed && frame.onFrame(xpos, ypos)) ci.cancel();
    }

    @Unique
    private Frame reframe$frame(long handle) {
        Window window = minecraft.getWindow();
        Frame frame = Frame.of(window);
        if (frame == null) return null;
        //#if MC >= 26.1
        return handle == window.handle() ? frame : null;
        //#elseif MC >= 1.21.6
        return handle == ((LegacyWindow) (Object) window).reframe$handle() ? frame : null;
        //#else
        return handle == window.getWindow() ? frame : null;
        //#endif
    }

    //#if MC < 1.21.6
    @ModifyArgs(method = "*", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;mouseClicked(DDI)Z"))
    private static void reframe$screenClick(Args args) {
        reframe$screenPointer(args);
    }

    @ModifyArgs(method = "*", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;mouseReleased(DDI)Z"))
    private static void reframe$screenRelease(Args args) {
        reframe$screenPointer(args);
    }

    @ModifyArgs(method = "*", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;mouseMoved(DD)V"))
    private static void reframe$screenMove(Args args) {
        reframe$screenPointer(args);
    }

    @ModifyArgs(method = "onScroll", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;mouseScrolled(DDDD)Z"))
    private static void reframe$screenScroll(Args args) {
        reframe$screenPointer(args);
    }

    private static void reframe$screenPointer(Args args) {
        Minecraft minecraft = Minecraft.getInstance();
        Frame frame = Frame.of(minecraft.getWindow());
        if (frame == null) return;
        args.set(0, frame.scaledX(minecraft.mouseHandler.xpos()));
        args.set(1, frame.scaledY(minecraft.mouseHandler.ypos()));
    }

    @ModifyArgs(method = "*", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;mouseDragged(DDIDD)Z"))
    private static void reframe$screenDrag(Args args) {
        Minecraft minecraft = Minecraft.getInstance();
        Window window = minecraft.getWindow();
        Frame frame = Frame.of(window);
        if (frame == null || frame.guiArea(window.getWidth(), window.getHeight()) == null || window.getGuiScale() <= 0) return;
        args.set(0, frame.scaledX(minecraft.mouseHandler.xpos()));
        args.set(1, frame.scaledY(minecraft.mouseHandler.ypos()));
        args.set(3, (double) args.get(3) * window.getWidth() / (Math.max(1, window.getGuiScaledWidth()) * window.getGuiScale()));
        args.set(4, (double) args.get(4) * window.getHeight() / (Math.max(1, window.getGuiScaledHeight()) * window.getGuiScale()));
    }
    //#endif
}
