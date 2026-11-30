//#if MC >= 26.1
package restudio.reframe;

//#if MC >= 26.3
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
//#else
//#if MC >= 26.2
import com.mojang.blaze3d.GpuFormat;
//#else
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.textures.TextureFormat;
//#endif
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
//#endif
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.RenderPipelines;

import java.awt.image.BufferedImage;
//#if MC >= 26.2
import java.util.Optional;
//#else
import java.util.OptionalInt;
//#endif

public final class FrameTexture implements AutoCloseable {
    private GpuTexture texture;
    private GpuTextureView view;
    private final FramePixels pixels = new FramePixels();

    private void upload(CommandEncoder encoder, BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        if (texture == null || texture.getWidth(0) != width || texture.getHeight(0) != height) {
            closeTexture();
            GpuDevice device = RenderSystem.getDevice();
            //#if MC >= 26.2
            var format = GpuFormat.RGBA8_UNORM;
            //#else
            var format = TextureFormat.RGBA8;
            //#endif
            texture = device.createTexture("ReFrame", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, format, width, height, 1, 1);
            view = device.createTextureView(texture);
        }

        //#if MC >= 26.2
        pixels.upload(image, (data, x, y, stripWidth, stripHeight) -> encoder.writeToTexture(texture, data, 0, 0, x, y, stripWidth, stripHeight));
        //#else
        pixels.upload(image, (data, x, y, stripWidth, stripHeight) -> encoder.writeToTexture(texture, data, NativeImage.Format.RGBA, 0, 0, x, y, stripWidth, stripHeight));
        //#endif
    }

    public void composite(Frame frame, CommandEncoder encoder, GpuTextureView destination) {
        frame.draw(destination.getWidth(0), destination.getHeight(0), (image, area) -> {
            if (image != null) upload(encoder, image);
            draw(encoder, destination, area);
        });
    }

    private void draw(CommandEncoder encoder, GpuTextureView destination, Frame.Area area) {
        int width = destination.getWidth(0);
        int height = destination.getHeight(0);
        //#if MC >= 26.2
        try (RenderPass pass = encoder.createRenderPass(() -> "ReFrame", destination, Optional.empty())) {
        //#else
        try (RenderPass pass = encoder.createRenderPass(() -> "ReFrame", destination, OptionalInt.empty())) {
        //#endif
            //#if MC >= 26.3
            pass.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.ENTITY_OUTLINE_BLIT));
            //#else
            pass.setPipeline(RenderPipelines.ENTITY_OUTLINE_BLIT);
            //#endif
            RenderSystem.bindDefaultUniforms(pass);
            var sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
            //#if MC >= 26.3
            pass.setUniform("InSampler", view, sampler);
            //#else
            pass.bindTexture("InSampler", view, sampler);
            //#endif
            drawStrip(pass, 0, area.top(), width, height - area.top());
            drawStrip(pass, 0, 0, width, area.bottom());
            drawStrip(pass, 0, area.bottom(), area.left(), area.top() - area.bottom());
            drawStrip(pass, area.right(), area.bottom(), width - area.right(), area.top() - area.bottom());
        }
    }

    private static void drawStrip(RenderPass pass, int x, int y, int width, int height) {
        if (width <= 0 || height <= 0) return;
        pass.enableScissor(x, y, width, height);
        //#if MC >= 26.2
        pass.draw(3, 1, 0, 0);
        //#else
        pass.draw(0, 3);
        //#endif
    }

    private void closeTexture() {
        if (view != null) view.close();
        if (texture != null) texture.close();
        view = null;
        texture = null;
    }

    @Override
    public void close() {
        closeTexture();
        pixels.close();
    }
}
//#endif
