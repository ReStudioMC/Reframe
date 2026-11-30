package restudio.reframe.mixin;

//#if MC >= 1.21.6 && MC < 26.1
import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import restudio.reframe.LegacyWindow;

@Mixin(Window.class)
interface WindowHandleMixin extends LegacyWindow {
    @Override
    //#if MC >= 1.21.9
    @Accessor("handle")
    //#else
    @Accessor("window")
    //#endif
    long reframe$handle();
}
//#endif
