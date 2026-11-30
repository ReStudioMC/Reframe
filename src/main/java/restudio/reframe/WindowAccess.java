package restudio.reframe;

//#if MC >= 26.3
import org.lwjgl.sdl.SDL_Event;
import org.lwjgl.system.MemoryStack;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;

import static org.lwjgl.sdl.SDLEvents.SDL_EVENT_WINDOW_CLOSE_REQUESTED;
import static org.lwjgl.sdl.SDLEvents.SDL_PushEvent;
import static org.lwjgl.sdl.SDLMouse.*;
import static org.lwjgl.sdl.SDLProperties.SDL_GetPointerProperty;
import static org.lwjgl.sdl.SDLVideo.*;
//#else
import org.lwjgl.system.JNI;
import org.lwjgl.system.Platform;

import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.glfw.GLFWNativeWin32.glfwGetWin32Window;
//#endif

public final class WindowAccess {
    //#if MC >= 26.3
    private static final String DRIVER = SDL_GetCurrentVideoDriver();
    //#else
    private static final int PLATFORM_WAYLAND = 0x00060003;
    private static final int CURSOR_CAPTURED = 0x00034004;
    private static final boolean SUPPORTED = detectSupport();
    //#endif

    private final long handle;

    WindowAccess(long handle) {
        this.handle = handle;
    }

    //#if MC < 26.3
    private static boolean detectSupport() {
        if (Platform.get() != Platform.LINUX) return true;
        long getPlatform = getLibrary().getFunctionAddress("glfwGetPlatform");
        return getPlatform == 0 || JNI.invokeI(getPlatform) != PLATFORM_WAYLAND;
    }
    //#endif

    public static boolean supported() {
        //#if MC >= 26.3
        return "windows".equals(DRIVER) || "x11".equals(DRIVER) || "cocoa".equals(DRIVER);
        //#else
        return SUPPORTED;
        //#endif
    }

    boolean isWindows() {
        //#if MC >= 26.3
        return "windows".equals(DRIVER);
        //#else
        return Platform.get() == Platform.WINDOWS;
        //#endif
    }

    long windowsHandle() {
        //#if MC >= 26.3
        return SDL_GetPointerProperty(SDL_GetWindowProperties(handle), SDL_PROP_WINDOW_WIN32_HWND_POINTER, 0);
        //#else
        return glfwGetWin32Window(handle);
        //#endif
    }

    boolean cursorCaptured() {
        //#if MC >= 26.3
        return SDL_GetWindowRelativeMouseMode(handle) || SDL_GetWindowMouseGrab(handle);
        //#else
        int mode = glfwGetInputMode(handle, GLFW_CURSOR);
        return mode == GLFW_CURSOR_DISABLED || mode == CURSOR_CAPTURED;
        //#endif
    }

    boolean resizable() {
        //#if MC >= 26.3
        return hasFlag(SDL_WINDOW_RESIZABLE);
        //#else
        return glfwGetWindowAttrib(handle, GLFW_RESIZABLE) == GLFW_TRUE;
        //#endif
    }

    boolean focused() {
        //#if MC >= 26.3
        return hasFlag(SDL_WINDOW_INPUT_FOCUS);
        //#else
        return glfwGetWindowAttrib(handle, GLFW_FOCUSED) == GLFW_TRUE;
        //#endif
    }

    boolean hovered() {
        //#if MC >= 26.3
        return SDL_GetMouseFocus() == handle;
        //#else
        return glfwGetWindowAttrib(handle, GLFW_HOVERED) == GLFW_TRUE;
        //#endif
    }

    boolean leftPressed() {
        //#if MC >= 26.3
        return (SDL_GetMouseState(null, null) & SDL_BUTTON_LMASK) != 0;
        //#else
        return glfwGetMouseButton(handle, GLFW_MOUSE_BUTTON_LEFT) == GLFW_PRESS;
        //#endif
    }

    boolean maximized() {
        //#if MC >= 26.3
        return hasFlag(SDL_WINDOW_MAXIMIZED);
        //#else
        return glfwGetWindowAttrib(handle, GLFW_MAXIMIZED) == GLFW_TRUE;
        //#endif
    }

    void setDecorated(boolean decorated) {
        //#if MC >= 26.3
        if (!SDL_SetWindowBordered(handle, decorated)) throw new IllegalStateException("Could not set SDL window decorations");
        //#else
        glfwSetWindowAttrib(handle, GLFW_DECORATED, decorated ? GLFW_TRUE : GLFW_FALSE);
        //#endif
    }

    void position(int[] x, int[] y) {
        //#if MC >= 26.3
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer positionX = stack.mallocInt(1);
            IntBuffer positionY = stack.mallocInt(1);
            if (SDL_GetWindowPosition(handle, positionX, positionY)) {
                x[0] = positionX.get(0);
                y[0] = positionY.get(0);
            }
        }
        //#else
        glfwGetWindowPos(handle, x, y);
        //#endif
    }

    void cursor(double[] x, double[] y) {
        //#if MC >= 26.3
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer mouseX = stack.mallocFloat(1);
            FloatBuffer mouseY = stack.mallocFloat(1);
            SDL_GetMouseState(mouseX, mouseY);
            x[0] = mouseX.get(0);
            y[0] = mouseY.get(0);
        }
        //#else
        glfwGetCursorPos(handle, x, y);
        //#endif
    }

    void move(int x, int y) {
        //#if MC >= 26.3
        SDL_SetWindowPosition(handle, x, y);
        //#else
        glfwSetWindowPos(handle, x, y);
        //#endif
    }

    void resize(int width, int height) {
        //#if MC >= 26.3
        SDL_SetWindowSize(handle, width, height);
        //#else
        glfwSetWindowSize(handle, width, height);
        //#endif
    }

    void minimize() {
        //#if MC >= 26.3
        SDL_MinimizeWindow(handle);
        //#else
        glfwIconifyWindow(handle);
        //#endif
    }

    void maximize() {
        //#if MC >= 26.3
        SDL_MaximizeWindow(handle);
        //#else
        glfwMaximizeWindow(handle);
        //#endif
    }

    void restore() {
        //#if MC >= 26.3
        SDL_RestoreWindow(handle);
        //#else
        glfwRestoreWindow(handle);
        //#endif
    }

    void requestClose(Runnable callback) {
        //#if MC >= 26.3
        try (MemoryStack stack = MemoryStack.stackPush()) {
            SDL_Event event = SDL_Event.calloc(stack);
            event.window().type(SDL_EVENT_WINDOW_CLOSE_REQUESTED).windowID(SDL_GetWindowID(handle));
            if (!SDL_PushEvent(event)) callback.run();
        }
        //#else
        glfwSetWindowShouldClose(handle, true);
        callback.run();
        //#endif
    }

    //#if MC >= 26.3
    private boolean hasFlag(long flag) {
        return (SDL_GetWindowFlags(handle) & flag) != 0;
    }
    //#endif
}
