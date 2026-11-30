package restudio.reframe;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.server.IntegratedServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.image.BufferedImage;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;

import static restudio.reframe.FramePaint.*;

public final class Frame {
    private static final Logger LOGGER = LoggerFactory.getLogger("ReFrame");
    private static final Pattern GAME_TITLE_PREFIX = Pattern.compile("^(Minecraft)( NeoForge)?\\*? (?=[0-9])");
    private static final int SCALE = 2;

    private static final int EDGE = 5;
    private static final int RESIZE_LEFT = 1;
    private static final int RESIZE_TOP = 2;
    private static final int RESIZE_RIGHT = 4;
    private static final int RESIZE_BOTTOM = 8;
    private static final int LEFT_BUTTON = 0;
    private static final int RELEASE = 0;
    private static final int PRESS = 1;
    static final int MIN_WIDTH = 320;
    static final int MIN_HEIGHT = 240;

    public interface Host {
        Frame reframe$getFrame();
    }

    @FunctionalInterface
    public interface Painter {
        void draw(BufferedImage changed, Area area);
    }

    public record Area(int left, int bottom, int right, int top) {
        public int width() {
            return right - left;
        }

        public int height() {
            return top - bottom;
        }

        public int topInset(int framebufferHeight) {
            return framebufferHeight - top;
        }

        public int guiWidth(int guiScale) {
            return Math.max(1, width() / guiScale);
        }

        public int guiHeight(int guiScale) {
            return Math.max(1, height() / guiScale);
        }
    }

    private record Gesture(int edges, int x, int y, int width, int height, double cursorX, double cursorY) {}

    private record Appearance(int width, int height, String title, int hovered, boolean solidTitle) {}

    private final Window window;
    private final WindowAccess access;
    private final BooleanSupplier fullscreen;
    private final Runnable resizeGui;
    private final boolean[] framePress = new boolean[8];
    private final int[] windowX = new int[1];
    private final int[] windowY = new int[1];
    private final double[] mouseX = new double[1];
    private final double[] mouseY = new double[1];
    private String fullTitle;
    private String compactTitle;
    private String contextName;
    private String contextTitle;
    private Runnable closeCallback = () -> {};
    private FramePaint paint;
    private WindowsFrame windowsFrame;
    private Appearance appearance;
    private Gesture gesture;
    private long lastTitleClick;
    private double lastClickX;
    private double lastClickY;
    private int pressed = -1;
    private boolean installed;
    private boolean failed;

    public Frame(Window window, long handle, String title, BooleanSupplier fullscreen, Runnable resizeGui) {
        this.window = window;
        this.access = new WindowAccess(handle);
        this.fullscreen = fullscreen;
        this.resizeGui = resizeGui;
        setTitle(title);
    }

    public static Frame of(Window window) {
        return (Object) window instanceof Host host ? host.reframe$getFrame() : null;
    }

    public static Frame current() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft == null ? null : of(minecraft.getWindow());
    }

    public void setTitle(String title) {
        if (title == null) {
            fullTitle = null;
            compactTitle = null;
            return;
        }
        var prefix = GAME_TITLE_PREFIX.matcher(title);
        fullTitle = prefix.replaceFirst("$1$2 ");
        compactTitle = compactTitle(prefix.replaceFirst("$1 "));
    }

    private static String compactTitle(String title) {
        if (title == null || !title.startsWith("Minecraft ")) return title;
        int divider = title.indexOf(" - ");
        if (divider == -1) return title;
        String suffix = title.substring(divider + 3);
        if (suffix.equals(I18n.get("title.singleplayer"))
                || suffix.equals(I18n.get("title.multiplayer.lan"))
                || suffix.equals(I18n.get("title.multiplayer.realms"))
                || suffix.equals(I18n.get("title.multiplayer.other"))) return title.substring(0, divider);
        return title;
    }

    private String displayTitle(FrameSettings.Options options) {
        return switch (options.titleMode()) {
            case COMPACT -> compactTitle;
            case FULL -> fullTitle;
            case WORLD_OR_SERVER -> worldOrServerTitle();
            case CUSTOM -> options.customTitle().isEmpty() ? compactTitle : options.customTitle();
        };
    }

    private String worldOrServerTitle() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.level == null) return compactTitle;
        IntegratedServer world = minecraft.getSingleplayerServer();
        ServerData server = minecraft.getCurrentServer();
        String name = world != null ? world.getWorldData().getLevelName() : server != null ? server.name : null;
        if (!Objects.equals(contextName, name)) {
            contextName = name;
            contextTitle = name == null ? null : FrameSettings.cleanTitle(name).strip();
        }
        return contextTitle == null || contextTitle.isEmpty() ? compactTitle : contextTitle;
    }

    public void setCloseCallback(Runnable callback) {
        closeCallback = callback;
    }

    private void install() {
        if (paint == null) paint = new FramePaint();
        if (access.isWindows()) {
            windowsFrame = WindowsFrame.install(access, new WindowsFrame.Geometry(this::topInset, this::leftInset, this::bottomInset, this::buttonAt, this::logoAt));
        } else {
            access.setDecorated(false);
        }
        installed = true;
    }

    public void begin() {
        if (installed || !eligible()) return;
        try {
            install();
        } catch (RuntimeException | LinkageError error) {
            disable(error);
        }
    }

    public boolean draw(int framebufferWidth, int framebufferHeight, Painter painter) {
        if (!installed) return false;
        Area area = guiArea(framebufferWidth, framebufferHeight);
        if (area == null) return false;
        try {
            int logicalWidth = window.getScreenWidth() / SCALE;
            int logicalHeight = window.getScreenHeight() / SCALE;
            int hovered = -1;
            if (windowsFrame != null) {
                if (windowsFrame.cursorPosition(mouseX, mouseY)) hovered = hoveredButton(mouseX[0], mouseY[0]);
            } else if (access.hovered()) {
                access.cursor(mouseX, mouseY);
                hovered = hoveredButton(mouseX[0], mouseY[0]);
            }
            FrameSettings.Options options = FrameSettings.options();
            Appearance next = new Appearance(logicalWidth, logicalHeight, displayTitle(options), hovered, options.solidTitle());
            paint.tick();
            BufferedImage changed = !next.equals(appearance) || paint.animating()
                    ? paint.draw(logicalWidth, logicalHeight, next.title(), hovered, next.solidTitle()) : null;
            painter.draw(changed, area);
            if (appearance == null) LOGGER.info("ReFrame window decorations enabled");
            appearance = next;
            return true;
        } catch (RuntimeException | LinkageError error) {
            disable(error);
            return false;
        }
    }

    private void disable(Throwable error) {
        failed = true;
        LOGGER.warn("Could not draw ReFrame window decorations", error);
        detach();
        releaseGraphics();
        resizeGui.run();
    }

    private boolean eligible() {
        return !failed && !fullscreen.getAsBoolean() && WindowAccess.supported()
                && window.getScreenWidth() / SCALE > 3 * BUTTON_SLOT + 8
                && window.getScreenHeight() / SCALE > TITLE_HEIGHT + BOTTOM_HEIGHT;
    }

    public Area guiArea(int width, int height) {
        return guiViewport(width, height, 1);
    }

    public Area guiViewport(int width, int height, int guiScale) {
        if (!eligible() || width <= 0 || height <= 0 || guiScale <= 0) return null;
        int logicalWidth = window.getScreenWidth() / SCALE;
        int logicalHeight = window.getScreenHeight() / SCALE;
        int left = scale(SIDE_WIDTH, width, logicalWidth);
        int top = height - scale(TITLE_HEIGHT, height, logicalHeight);
        int usableWidth = width - 2 * left;
        int usableHeight = top - scale(BOTTOM_HEIGHT, height, logicalHeight);
        if (usableWidth <= 0 || usableHeight <= 0) return null;
        return new Area(left, top - fitGuiPixels(usableHeight, guiScale), left + fitGuiPixels(usableWidth, guiScale), top);
    }

    private static int fitGuiPixels(int pixels, int guiScale) {
        return pixels < guiScale ? pixels : pixels - pixels % guiScale;
    }

    private static int scale(int value, int to, int from) {
        return (int) Math.round((double) value * to / from);
    }

    public void detach() {
        if (!installed) return;
        installed = false;
        gesture = null;
        pressed = -1;
        lastTitleClick = 0;
        if (windowsFrame != null) {
            windowsFrame.close();
            windowsFrame = null;
        } else {
            access.setDecorated(true);
        }
    }

    public void releaseGraphics() {
        paint = null;
        appearance = null;
    }

    private boolean acceptsInput() {
        return installed && eligible();
    }

    private int leftInset() {
        return scale(SIDE_WIDTH, window.getScreenWidth(), Math.max(1, window.getScreenWidth() / SCALE));
    }

    private int topInset() {
        return scale(TITLE_HEIGHT, window.getScreenHeight(), Math.max(1, window.getScreenHeight() / SCALE));
    }

    private int bottomInset() {
        return scale(BOTTOM_HEIGHT, window.getScreenHeight(), Math.max(1, window.getScreenHeight() / SCALE));
    }

    public double scaledX(double x) {
        int width = window.getWidth();
        int guiScale = (int) window.getGuiScale();
        Area area = guiArea(width, window.getHeight());
        if (area == null || guiScale <= 0) return x * window.getGuiScaledWidth() / Math.max(1, window.getScreenWidth());
        double pixels = x * width / Math.max(1, window.getScreenWidth());
        return (pixels - area.left()) / guiScale;
    }

    public double scaledY(double y) {
        int height = window.getHeight();
        int guiScale = (int) window.getGuiScale();
        Area area = guiArea(window.getWidth(), height);
        if (area == null || guiScale <= 0) return y * window.getGuiScaledHeight() / Math.max(1, window.getScreenHeight());
        double pixels = y * height / Math.max(1, window.getScreenHeight());
        return (pixels - area.topInset(height)) / guiScale;
    }

    public boolean onFrame(double x, double y) {
        if (!acceptsInput()) return false;
        int side = leftInset();
        return x < side || x >= window.getScreenWidth() - side
                || y < topInset() || y >= window.getScreenHeight() - bottomInset();
    }

    private int buttonAt(double x, double y) {
        int width = window.getScreenWidth();
        if (x < 0 || x >= width || y < 0 || y >= topInset()) return -1;
        int logicalWidth = width / SCALE;
        int logicalX = (int) (x * logicalWidth / width);
        int offset = logicalX - buttonX(logicalWidth, 0);
        return offset < 0 ? -1 : Math.min(2, offset / BUTTON_SLOT);
    }

    private boolean logoAt(int x, int y) {
        if (paint == null || !paint.hasIcon()) return false;
        int width = window.getScreenWidth();
        int height = window.getScreenHeight();
        if (width <= 0 || height <= 0) return false;
        int logicalX = x * (width / SCALE) / width;
        int logicalY = y * (height / SCALE) / height;
        return logicalX >= ICON_LEFT && logicalX < ICON_LEFT + ICON_SIZE
                && logicalY >= ICON_TOP && logicalY < ICON_TOP + ICON_SIZE;
    }

    private int hoveredButton(double x, double y) {
        int button = buttonAt(x, y);
        if (button < 0) return -1;
        int width = window.getScreenWidth();
        int height = window.getScreenHeight();
        int logicalWidth = width / SCALE;
        int logicalX = (int) (x * logicalWidth / width);
        int logicalY = (int) (y * (height / SCALE) / height);
        return logicalX < buttonX(logicalWidth, button) + BUTTON_WIDTH
                && logicalY >= BUTTON_TOP && logicalY < BUTTON_TOP + BUTTON_HEIGHT ? button : -1;
    }

    public boolean handleButton(double x, double y, int button, int action, boolean grabbed) {
        if (button < 0 || button >= framePress.length) return false;
        if (action == PRESS) {
            boolean owns = !grabbed && onFrame(x, y);
            framePress[button] = owns;
            if (owns && windowsFrame == null && button == LEFT_BUTTON) press(x, y);
            return owns;
        }

        if (action != RELEASE || !framePress[button]) return false;
        framePress[button] = false;
        if (button == LEFT_BUTTON) {
            int target = pressed;
            pressed = -1;
            gesture = null;
            if (acceptsInput() && target >= 0 && buttonAt(x, y) == target) activate(target);
        }
        return true;
    }

    private void press(double x, double y) {
        pressed = buttonAt(x, y);
        if (pressed >= 0) {
            lastTitleClick = 0;
            return;
        }

        int width = window.getScreenWidth();
        int height = window.getScreenHeight();
        boolean title = y < topInset();
        int edges = 0;
        if (!isMaximized() && access.resizable()) {
            if (x < EDGE) edges |= RESIZE_LEFT;
            if (x >= width - EDGE) edges |= RESIZE_RIGHT;
            if (y < EDGE) edges |= RESIZE_TOP;
            if (y >= height - EDGE) edges |= RESIZE_BOTTOM;
        }
        if (edges == 0 && !title) return;

        if (edges == 0) {
            long now = System.nanoTime();
            boolean doubleClick = lastTitleClick != 0 && now - lastTitleClick <= 400_000_000L
                    && Math.abs(x - lastClickX) <= 4 * SCALE && Math.abs(y - lastClickY) <= 4 * SCALE;
            lastTitleClick = doubleClick ? 0 : now;
            lastClickX = x;
            lastClickY = y;
            if (doubleClick) {
                toggleMaximize();
                return;
            }
            if (isMaximized()) return;
        } else {
            lastTitleClick = 0;
        }

        access.position(windowX, windowY);
        gesture = new Gesture(edges, windowX[0], windowY[0], width, height, windowX[0] + x, windowY[0] + y);
    }

    public void move() {
        Gesture moving = gesture;
        if (moving == null || !acceptsInput()) return;
        if (!access.focused() || !access.leftPressed()) {
            gesture = null;
            pressed = -1;
            return;
        }
        access.position(windowX, windowY);
        access.cursor(mouseX, mouseY);
        int dx = (int) Math.round(windowX[0] + mouseX[0] - moving.cursorX());
        int dy = (int) Math.round(windowY[0] + mouseY[0] - moving.cursorY());

        if (moving.edges() == 0) {
            position(moving.x() + dx, moving.y() + dy);
            return;
        }
        int x = moving.x();
        int y = moving.y();
        int width = moving.width();
        int height = moving.height();
        if ((moving.edges() & RESIZE_LEFT) != 0) {
            width = Math.max(MIN_WIDTH, width - dx);
            x += moving.width() - width;
        }
        if ((moving.edges() & RESIZE_RIGHT) != 0) width = Math.max(MIN_WIDTH, width + dx);
        if ((moving.edges() & RESIZE_TOP) != 0) {
            height = Math.max(MIN_HEIGHT, height - dy);
            y += moving.height() - height;
        }
        if ((moving.edges() & RESIZE_BOTTOM) != 0) height = Math.max(MIN_HEIGHT, height + dy);
        if (width != window.getScreenWidth() || height != window.getScreenHeight()) access.resize(width, height);
        position(x, y);
    }

    private void position(int x, int y) {
        if (x != windowX[0] || y != windowY[0]) access.move(x, y);
    }

    private void activate(int target) {
        switch (target) {
            case 0 -> access.minimize();
            case 1 -> toggleMaximize();
            case 2 -> access.requestClose(closeCallback);
            default -> throw new IllegalArgumentException("Invalid window button");
        }
    }

    private boolean isMaximized() {
        return access.maximized();
    }

    private void toggleMaximize() {
        if (!access.resizable()) return;
        if (isMaximized()) access.restore();
        else access.maximize();
    }
}
