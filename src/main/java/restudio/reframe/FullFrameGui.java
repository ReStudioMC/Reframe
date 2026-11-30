package restudio.reframe;

//#if MC >= 26.1
//#if MC >= 26.3
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
//#else
import com.mojang.blaze3d.pipeline.RenderPipeline;
//#endif
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
//#endif
//#if MC >= 1.21.6
import net.minecraft.client.gui.navigation.ScreenRectangle;
//#endif

public interface FullFrameGui {
    void reframe$drawBackground(Runnable draw);

    void reframe$beginCameraOverlay();

    void reframe$endCameraOverlay();

    static void drawBackground(Object graphics, Runnable draw) {
        ((FullFrameGui) graphics).reframe$drawBackground(draw);
    }

    //#if MC >= 1.21.6
    ScreenRectangle FULL_FRAME = new ScreenRectangle(-1, -1, 0, 0);
    //#endif

    //#if MC >= 26.1
    int reframe$cameraWidth();

    int reframe$cameraHeight();

    record Background(GuiElementRenderState element, boolean cameraOverlay) implements GuiElementRenderState {
        @Override
        public void buildVertices(VertexConsumer vertices) {
            element.buildVertices(vertices);
        }

        @Override
        public RenderPipeline pipeline() {
            return element.pipeline();
        }

        @Override
        public TextureSetup textureSetup() {
            return element.textureSetup();
        }

        @Override
        public ScreenRectangle scissorArea() {
            return element.scissorArea();
        }

        @Override
        public ScreenRectangle bounds() {
            return element.bounds();
        }
    }
    //#elseif MC >= 1.21.6
    interface Element {
        void reframe$markFullFrame();

        boolean reframe$isFullFrame();
    }
    //#endif
}
