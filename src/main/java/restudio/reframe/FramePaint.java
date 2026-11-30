package restudio.reframe;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;

final class FramePaint {
    static final int TITLE_HEIGHT = 17;
    static final int SIDE_WIDTH = 2;
    static final int BOTTOM_HEIGHT = 4;
    static final int BUTTON_WIDTH = 12;
    static final int BUTTON_HEIGHT = 8;
    static final int BUTTON_TOP = 4;
    static final int BUTTON_SLOT = 18;

    private static final int BUTTON_PADDING = BUTTON_SLOT - BUTTON_WIDTH;
    private static final int OUTER = 0xFF101010;
    private static final int INNER = 0xFF333333;
    private static final int BACKGROUND = 0xFF202020;
    private static final int BODY = 0xFF2C2C2C;
    private static final int TOP_SHADOW = 0x30000000;
    private static final int BOTTOM_SHADOW = 0x40000000;
    private static final int TEXT_TOP = 5;
    private static final int TEXT_HEIGHT = 11;
    private static final int TEXT_FADE_WIDTH = 10;
    static final int ICON_LEFT = 5;
    static final int ICON_TOP = 5;
    static final int ICON_SIZE = 8;

    private final FrameFont font = new FrameFont();
    private final BufferedImage icon = loadIcon();
    private final Caption[] buttons = {
        new Caption(0xFF000000, 0xFF6CC4F1, 0xFF6CC4F1, 0xFF17253B, 0xFF1D3B58, 0xFF0F1C30, 0xFF172C42),
        new Caption(0xFF022216, 0xFFD6F264, 0xFFE4FF78, 0xFF0B371C, 0xFF0B5226, 0xFF063016, 0xFF0B371C),
        new Caption(0xFF220305, 0xFFDF3E23, 0xFFF14B2F, 0xFF44070B, 0xFF660B11, 0xFF300507, 0xFF44070B)
    };

    private BufferedImage surface;
    private BufferedImage titleLayer;
    private long lastFrame;
    private float delta;
    private boolean animating;

    static int buttonX(int width, int button) {
        return width - 1 - BUTTON_PADDING - BUTTON_WIDTH - (2 - button) * BUTTON_SLOT;
    }

    void tick() {
        long now = System.nanoTime();
        delta = lastFrame == 0 ? 0.1f : Math.min((now - lastFrame) / 1_000_000_000f, 0.1f);
        lastFrame = now;
    }

    boolean animating() {
        return animating;
    }

    boolean hasIcon() {
        return icon != null;
    }

    BufferedImage draw(int width, int height, String title, int hovered, boolean solidTitle) {
        if (surface == null || surface.getWidth() != width || surface.getHeight() != height) {
            surface = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        }
        Graphics2D graphics = surface.createGraphics();
        try {
            graphics.setComposite(AlphaComposite.Clear);
            graphics.fillRect(0, 0, width, TITLE_HEIGHT);
            graphics.setComposite(AlphaComposite.SrcOver);
            drawBorder(graphics, width, height);
            graphics.clipRect(1, 1, width - 2, TITLE_HEIGHT - 1);
            if (solidTitle) fill(graphics, 1, 1, width - 2, TITLE_HEIGHT - 1, BACKGROUND);
            fill(graphics, 1, 1, width - 2, 1, INNER);
            fill(graphics, 1, 1, 1, TITLE_HEIGHT - 1, INNER);
            fill(graphics, width - 2, 1, 1, TITLE_HEIGHT - 1, INNER);
            fill(graphics, 2, 2, width - 4, 1, TOP_SHADOW);
            if (icon != null) graphics.drawImage(icon, ICON_LEFT, ICON_TOP, ICON_SIZE, ICON_SIZE, null);
            drawTitle(graphics, title, icon == null ? 5 : 17, buttonX(width, 0));

            animating = false;
            for (int button = buttons.length - 1; button >= 0; button--) {
                Caption caption = buttons[button];
                animating |= caption.update(button == hovered, delta);
                caption.draw(graphics, buttonX(width, button));
            }
        } finally {
            graphics.dispose();
        }
        return surface;
    }

    private static void drawBorder(Graphics2D graphics, int width, int height) {
        int bottom = height - BOTTOM_HEIGHT;
        fill(graphics, 0, 0, 1, height, OUTER);
        fill(graphics, 0, 0, width, 1, OUTER);
        fill(graphics, width - 1, 0, 1, height, OUTER);
        fill(graphics, 1, TITLE_HEIGHT, 1, bottom - TITLE_HEIGHT, INNER);
        fill(graphics, width - 2, TITLE_HEIGHT, 1, bottom - TITLE_HEIGHT, INNER);
        fill(graphics, 1, bottom, width - 2, 1, INNER);
        fill(graphics, 1, bottom + 1, width - 2, 2, BODY);
        fill(graphics, 1, bottom + 1, width - 2, 2, BOTTOM_SHADOW);
        fill(graphics, 0, height - 1, width, 1, OUTER);
    }

    private void drawTitle(Graphics2D graphics, String title, int x, int right) {
        int width = right - x;
        if (title == null || title.isEmpty() || width <= 0) return;
        int textWidth = font.width(title);
        if (textWidth <= width) {
            Graphics2D clip = (Graphics2D) graphics.create();
            try {
                clip.clipRect(x, TEXT_TOP - 2, width, TEXT_HEIGHT);
                font.draw(clip, title, x, TEXT_TOP, right);
            } finally {
                clip.dispose();
            }
            return;
        }

        if (titleLayer == null || titleLayer.getWidth() != width) {
            titleLayer = new BufferedImage(width, TEXT_HEIGHT, BufferedImage.TYPE_INT_ARGB);
        }
        Graphics2D layer = titleLayer.createGraphics();
        try {
            layer.setComposite(AlphaComposite.Clear);
            layer.fillRect(0, 0, width, TEXT_HEIGHT);
            layer.setComposite(AlphaComposite.SrcOver);
            font.draw(layer, title, 0, 2, width);

            int edge = Math.min(TEXT_FADE_WIDTH, width);
            float strength = Math.min(1f, (textWidth - width) / (float) edge);
            Color opacity = new Color(0, 0, 0, Math.round((1 - strength) * 255));
            layer.setComposite(AlphaComposite.DstIn);
            layer.setPaint(new GradientPaint(width - edge - 0.5f, 0, Color.BLACK, width - 0.5f, 0, opacity));
            layer.fillRect(width - edge, 0, edge, TEXT_HEIGHT);
        } finally {
            layer.dispose();
        }
        graphics.drawImage(titleLayer, x, TEXT_TOP - 2, null);
    }

    private static void fill(Graphics2D graphics, int x, int y, int width, int height, int argb) {
        graphics.setColor(new Color(argb, true));
        graphics.fillRect(x, y, width, height);
    }

    private static BufferedImage loadIcon() {
        try (InputStream input = FramePaint.class.getResourceAsStream("/assets/reframe/minecraft.png")) {
            return input == null ? null : ImageIO.read(input);
        } catch (IOException error) {
            return null;
        }
    }

    private static final class Caption {
        private final int outer;
        private final Tone border;
        private final Tone background;
        private final Tone bottom;

        private Caption(int outer, int border, int hoverBorder, int background, int hoverBackground, int bottom, int hoverBottom) {
            this.outer = outer;
            this.border = new Tone(border, hoverBorder);
            this.background = new Tone(background, hoverBackground);
            this.bottom = new Tone(bottom, hoverBottom);
        }

        private boolean update(boolean hovered, float delta) {
            return border.update(hovered, Math.min(8f * delta, 1f))
                | background.update(hovered, Math.min(10f * delta, 1f))
                | bottom.update(hovered, Math.min(10f * delta, 1f));
        }

        private void draw(Graphics2D graphics, int x) {
            fill(graphics, x - 1, BUTTON_TOP - 1, BUTTON_WIDTH + 2, BUTTON_HEIGHT + 4, outer);
            fill(graphics, x, BUTTON_TOP, BUTTON_WIDTH, BUTTON_HEIGHT, border.color);
            fill(graphics, x + 1, BUTTON_TOP + 1, BUTTON_WIDTH - 2, BUTTON_HEIGHT - 2, background.color);
            fill(graphics, x, BUTTON_TOP + BUTTON_HEIGHT + 3, BUTTON_WIDTH, 1, BOTTOM_SHADOW);
            fill(graphics, x, BUTTON_TOP + BUTTON_HEIGHT, BUTTON_WIDTH, 2, bottom.color);
            fill(graphics, x + 1, BUTTON_TOP + 1, BUTTON_WIDTH - 2, 1, TOP_SHADOW);
        }
    }

    private static final class Tone {
        private final int normal, hover;
        private final float[] channels = new float[3];
        private int color;

        private Tone(int normal, int hover) {
            this.normal = normal;
            this.hover = hover;
            color = normal;
            for (int index = 0; index < channels.length; index++) {
                channels[index] = ((normal >>> (index * 8)) & 255) / 255f;
            }
        }

        private boolean update(boolean hovered, float step) {
            int target = hovered ? hover : normal;
            boolean changing = false;
            color = 0xFF000000;
            for (int index = 0; index < channels.length; index++) {
                int shift = index * 8;
                float next = ((target >>> shift) & 255) / 255f;
                float value = channels[index] + (next - channels[index]) * step;
                channels[index] = Math.abs(next - value) < 0.01f ? next : value;
                changing |= channels[index] != next;
                color |= Math.round(channels[index] * 255f) << shift;
            }
            return changing;
        }
    }
}
