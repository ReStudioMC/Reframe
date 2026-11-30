//#if MC < 1.21.6
package restudio.reframe.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Group;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import restudio.reframe.Frame;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Shadow @Final private Minecraft minecraft;

    @Group(name = "reframe$screenPointer", min = 1)
    @ModifyArgs(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;renderWithTooltip(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"), require = 0)
    private void reframe$screenPointer(Args args) {
        reframe$pointer(args, 1);
    }

    @Group(name = "reframe$screenPointer", min = 1)
    @ModifyArgs(method = "render", at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/client/ClientHooks;drawScreen(Lnet/minecraft/client/gui/screens/Screen;Lnet/minecraft/client/gui/GuiGraphics;IIF)V", remap = false), require = 0)
    private void reframe$neoforgePointer(Args args) {
        reframe$pointer(args, 2);
    }

    @ModifyArgs(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Overlay;render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"))
    private void reframe$overlayPointer(Args args) {
        reframe$pointer(args, 1);
    }

    private void reframe$pointer(Args args, int first) {
        Frame frame = Frame.of(minecraft.getWindow());
        if (frame == null) return;
        args.set(first, (int) frame.scaledX(minecraft.mouseHandler.xpos()));
        args.set(first + 1, (int) frame.scaledY(minecraft.mouseHandler.ypos()));
    }
}
//#endif
