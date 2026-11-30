//#if MC < 26.1
package restudio.reframe;

import org.lwjgl.opengl.GL;
import org.lwjgl.system.MemoryStack;

import java.awt.image.BufferedImage;
import java.nio.IntBuffer;

import static org.lwjgl.opengl.GL33C.*;

public final class LegacyFrameRenderer implements AutoCloseable {
    private static final String VERTEX = """
            #version 150
            out vec2 uv;
            void main() {
                uv = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2);
                gl_Position = vec4(uv * 2.0 - 1.0, 0.0, 1.0);
            }
            """;
    private static final String FRAGMENT = """
            #version 150
            uniform sampler2D frame;
            in vec2 uv;
            out vec4 pixel;
            void main() {
                pixel = texture(frame, uv);
            }
            """;

    private int program;
    private int vertexArray;
    private int texture;
    private int textureWidth;
    private int textureHeight;
    private final FramePixels pixels = new FramePixels();

    public boolean draw(Frame frame, int width, int height) {
        return frame.draw(width, height, (image, area) -> render(width, height, image, area));
    }

    private void render(int width, int height, BufferedImage image, Frame.Area area) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer viewport = stack.mallocInt(4);
            IntBuffer scissor = stack.mallocInt(4);
            glGetIntegerv(GL_VIEWPORT, viewport);
            glGetIntegerv(GL_SCISSOR_BOX, scissor);
            int framebuffer = glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
            int boundProgram = glGetInteger(GL_CURRENT_PROGRAM);
            int boundArray = glGetInteger(GL_VERTEX_ARRAY_BINDING);
            int activeTexture = glGetInteger(GL_ACTIVE_TEXTURE);
            int srcRgb = glGetInteger(GL_BLEND_SRC_RGB);
            int dstRgb = glGetInteger(GL_BLEND_DST_RGB);
            int srcAlpha = glGetInteger(GL_BLEND_SRC_ALPHA);
            int dstAlpha = glGetInteger(GL_BLEND_DST_ALPHA);
            int blendRgb = glGetInteger(GL_BLEND_EQUATION_RGB);
            int blendAlpha = glGetInteger(GL_BLEND_EQUATION_ALPHA);
            boolean blend = glIsEnabled(GL_BLEND);
            boolean depth = glIsEnabled(GL_DEPTH_TEST);
            boolean cull = glIsEnabled(GL_CULL_FACE);
            boolean stencil = glIsEnabled(GL_STENCIL_TEST);
            boolean clipped = glIsEnabled(GL_SCISSOR_TEST);
            var capabilities = GL.getCapabilities();
            boolean samplers = capabilities.OpenGL33 || capabilities.GL_ARB_sampler_objects;

            glActiveTexture(GL_TEXTURE0);
            int boundTexture = glGetInteger(GL_TEXTURE_BINDING_2D);
            int sampler = samplers ? glGetInteger(GL_SAMPLER_BINDING) : 0;
            try {
                if (program == 0) initialize();
                glBindTexture(GL_TEXTURE_2D, texture);
                if (samplers) glBindSampler(0, 0);
                if (image != null) upload(image);
                if (textureWidth == 0) return;

                glBindFramebuffer(GL_DRAW_FRAMEBUFFER, 0);
                glViewport(0, 0, width, height);
                glUseProgram(program);
                glBindVertexArray(vertexArray);
                glDisable(GL_DEPTH_TEST);
                glDisable(GL_CULL_FACE);
                glDisable(GL_STENCIL_TEST);
                glEnable(GL_BLEND);
                glBlendEquation(GL_FUNC_ADD);
                glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
                glEnable(GL_SCISSOR_TEST);
                strip(0, area.top(), width, height - area.top());
                strip(0, 0, width, area.bottom());
                strip(0, area.bottom(), area.left(), area.top() - area.bottom());
                strip(area.right(), area.bottom(), width - area.right(), area.top() - area.bottom());
            } finally {
                glBindTexture(GL_TEXTURE_2D, boundTexture);
                if (samplers) glBindSampler(0, sampler);
                glActiveTexture(activeTexture);
                glBindFramebuffer(GL_DRAW_FRAMEBUFFER, framebuffer);
                glViewport(viewport.get(0), viewport.get(1), viewport.get(2), viewport.get(3));
                glScissor(scissor.get(0), scissor.get(1), scissor.get(2), scissor.get(3));
                glUseProgram(boundProgram);
                glBindVertexArray(boundArray);
                glBlendEquationSeparate(blendRgb, blendAlpha);
                glBlendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
                setEnabled(GL_BLEND, blend);
                setEnabled(GL_DEPTH_TEST, depth);
                setEnabled(GL_CULL_FACE, cull);
                setEnabled(GL_STENCIL_TEST, stencil);
                setEnabled(GL_SCISSOR_TEST, clipped);
            }
        }
    }

    private void initialize() {
        int vertex = compile(GL_VERTEX_SHADER, VERTEX);
        int fragment = 0;
        try {
            fragment = compile(GL_FRAGMENT_SHADER, FRAGMENT);
            program = glCreateProgram();
            glAttachShader(program, vertex);
            glAttachShader(program, fragment);
            glLinkProgram(program);
            if (glGetProgrami(program, GL_LINK_STATUS) == GL_FALSE) {
                throw new IllegalStateException("Could not link ReFrame shader: " + glGetProgramInfoLog(program));
            }
            glUseProgram(program);
            glUniform1i(glGetUniformLocation(program, "frame"), 0);
            vertexArray = glGenVertexArrays();
            texture = glGenTextures();
            glBindTexture(GL_TEXTURE_2D, texture);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        } catch (RuntimeException | LinkageError failure) {
            close();
            throw failure;
        } finally {
            glDeleteShader(vertex);
            if (fragment != 0) glDeleteShader(fragment);
        }
    }

    private static int compile(int type, String source) {
        int shader = glCreateShader(type);
        glShaderSource(shader, source);
        glCompileShader(shader);
        if (glGetShaderi(shader, GL_COMPILE_STATUS) == GL_FALSE) {
            String log = glGetShaderInfoLog(shader);
            glDeleteShader(shader);
            throw new IllegalStateException("Could not compile ReFrame shader: " + log);
        }
        return shader;
    }

    private void upload(BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();

        int buffer = glGetInteger(GL_PIXEL_UNPACK_BUFFER_BINDING);
        int rowLength = glGetInteger(GL_UNPACK_ROW_LENGTH);
        int skipPixels = glGetInteger(GL_UNPACK_SKIP_PIXELS);
        int skipRows = glGetInteger(GL_UNPACK_SKIP_ROWS);
        int alignment = glGetInteger(GL_UNPACK_ALIGNMENT);
        glBindBuffer(GL_PIXEL_UNPACK_BUFFER, 0);
        glPixelStorei(GL_UNPACK_ROW_LENGTH, 0);
        glPixelStorei(GL_UNPACK_SKIP_PIXELS, 0);
        glPixelStorei(GL_UNPACK_SKIP_ROWS, 0);
        glPixelStorei(GL_UNPACK_ALIGNMENT, Integer.BYTES);
        try {
            if (textureWidth != width || textureHeight != height) {
                glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, width, height, 0, GL_RGBA, GL_UNSIGNED_BYTE, 0L);
                textureWidth = width;
                textureHeight = height;
            }
            pixels.upload(image, (data, x, y, stripWidth, stripHeight) ->
                    glTexSubImage2D(GL_TEXTURE_2D, 0, x, y, stripWidth, stripHeight, GL_RGBA, GL_UNSIGNED_BYTE, data));
        } finally {
            glPixelStorei(GL_UNPACK_ROW_LENGTH, rowLength);
            glPixelStorei(GL_UNPACK_SKIP_PIXELS, skipPixels);
            glPixelStorei(GL_UNPACK_SKIP_ROWS, skipRows);
            glPixelStorei(GL_UNPACK_ALIGNMENT, alignment);
            glBindBuffer(GL_PIXEL_UNPACK_BUFFER, buffer);
        }
    }

    private static void strip(int x, int y, int width, int height) {
        if (width <= 0 || height <= 0) return;
        glScissor(x, y, width, height);
        glDrawArrays(GL_TRIANGLES, 0, 3);
    }

    private static void setEnabled(int capability, boolean enabled) {
        if (enabled) glEnable(capability);
        else glDisable(capability);
    }

    @Override
    public void close() {
        if (texture != 0) glDeleteTextures(texture);
        if (vertexArray != 0) glDeleteVertexArrays(vertexArray);
        if (program != 0) glDeleteProgram(program);
        texture = 0;
        vertexArray = 0;
        program = 0;
        textureWidth = 0;
        textureHeight = 0;
        pixels.close();
    }
}
//#endif
