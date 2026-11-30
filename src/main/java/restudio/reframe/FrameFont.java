package restudio.reframe;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
//#if MC >= 1.21.11
import net.minecraft.resources.Identifier;
//#else
import net.minecraft.resources.ResourceLocation;
//#endif
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.VanillaPackResources;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

final class FrameFont {
    private static final Font FALLBACK = new Font(Font.DIALOG, Font.PLAIN, 9);
    private static final FontRenderContext METRICS = new FontRenderContext(null, false, false);
    private static final Color SHADOW = new Color(0x3F3F3F);

    private record Atlas(BufferedImage light, BufferedImage dark) {}

    private record Glyph(Atlas atlas, int sourceX, int sourceY, int sourceWidth, int sourceHeight, int width, int height, int offsetY) {
        void draw(Graphics2D graphics, int x, int y) {
            draw(graphics, atlas.dark(), x + 1, y + 1);
            draw(graphics, atlas.light(), x, y);
        }

        private void draw(Graphics2D graphics, BufferedImage image, int x, int y) {
            int top = y + offsetY;
            graphics.drawImage(image, x, top, x + width, top + height, sourceX, sourceY,
                sourceX + sourceWidth, sourceY + sourceHeight, null);
        }
    }

    private static Map<Integer, Glyph> vanillaGlyphs;

    private final Map<Integer, Glyph> glyphs = loadVanillaGlyphs();
    private final Map<Integer, Integer> fallbackWidths = new HashMap<>();

    private static Map<Integer, Glyph> loadVanillaGlyphs() {
        if (vanillaGlyphs != null) return vanillaGlyphs;
        Minecraft minecraft = Minecraft.getInstance();
        VanillaPackResources pack = minecraft == null ? null : minecraft.getVanillaPackResources();
        if (pack == null) return Map.of();

        Map<Integer, Glyph> glyphs = new HashMap<>();
        try (InputStream input = open(pack, "minecraft", "font/include/default.json")) {
            if (input != null) {
                JsonArray providers = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8))
                    .getAsJsonObject().getAsJsonArray("providers");
                for (JsonElement provider : providers) {
                    JsonObject data = provider.getAsJsonObject();
                    if ("bitmap".equals(data.get("type").getAsString())) load(pack, glyphs, data);
                }
            }
        } catch (IOException ignored) {
        }
        vanillaGlyphs = Map.copyOf(glyphs);
        return vanillaGlyphs;
    }

    private static void load(VanillaPackResources pack, Map<Integer, Glyph> glyphs, JsonObject data) throws IOException {
        String file = data.get("file").getAsString();
        int separator = file.indexOf(':');
        String namespace = separator == -1 ? "minecraft" : file.substring(0, separator);
        String path = "textures/" + file.substring(separator + 1);
        try (InputStream input = open(pack, namespace, path)) {
            if (input == null) return;
            BufferedImage source = ImageIO.read(input);
            if (source == null) return;
            Atlas atlas = new Atlas(tint(source, Color.WHITE), tint(source, SHADOW));
            JsonArray rows = data.getAsJsonArray("chars");
            int columns = 0;
            for (JsonElement row : rows) {
                String text = row.getAsString();
                columns = Math.max(columns, text.codePointCount(0, text.length()));
            }
            int cellWidth = source.getWidth() / columns;
            int cellHeight = source.getHeight() / rows.size();
            int height = data.has("height") ? data.get("height").getAsInt() : 8;
            int offsetY = 7 - data.get("ascent").getAsInt();
            for (int row = 0; row < rows.size(); row++) {
                int[] codePoints = rows.get(row).getAsString().codePoints().toArray();
                for (int column = 0; column < codePoints.length; column++) {
                    int codePoint = codePoints[column];
                    if (codePoint == 0 || glyphs.containsKey(codePoint)) continue;
                    int x = column * cellWidth, y = row * cellHeight;
                    int ink = inkWidth(source, x, y, cellWidth, cellHeight);
                    if (ink != 0) {
                        int width = Math.round(ink * height / (float) cellHeight);
                        glyphs.put(codePoint, new Glyph(atlas, x, y, ink, cellHeight, width, height, offsetY));
                    }
                }
            }
        }
    }

    private static InputStream open(VanillaPackResources pack, String namespace, String path) throws IOException {
        //#if MC >= 26.3
        var resource = pack.fullResources().getResource(PackType.CLIENT_RESOURCES, Identifier.fromNamespaceAndPath(namespace, path));
        //#elseif MC >= 1.21.11
        var resource = pack.getResource(PackType.CLIENT_RESOURCES, Identifier.fromNamespaceAndPath(namespace, path));
        //#else
        var resource = pack.getResource(PackType.CLIENT_RESOURCES, ResourceLocation.fromNamespaceAndPath(namespace, path));
        //#endif
        return resource == null ? null : resource.get();
    }

    private static int inkWidth(BufferedImage image, int x, int y, int width, int height) {
        for (int column = width - 1; column >= 0; column--) {
            for (int row = 0; row < height; row++) {
                if ((image.getRGB(x + column, y + row) >>> 24) != 0) return column + 1;
            }
        }
        return 0;
    }

    private static BufferedImage tint(BufferedImage source, Color color) {
        BufferedImage image = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.drawImage(source, 0, 0, null);
            graphics.setComposite(AlphaComposite.SrcIn);
            graphics.setColor(color);
            graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
        } finally {
            graphics.dispose();
        }
        return image;
    }

    int width(String text) {
        int width = 0;
        for (int index = 0; index < text.length();) {
            int codePoint = text.codePointAt(index);
            width += advance(codePoint, glyphs.get(codePoint));
            index += Character.charCount(codePoint);
        }
        return width;
    }

    private int advance(int codePoint, Glyph glyph) {
        if (codePoint == ' ') return 4;
        if (Character.getType(codePoint) == Character.FORMAT || codePoint == 0xFE0E || codePoint == 0xFE0F) return 0;
        if (glyph != null) return glyph.width() + 1;
        return fallbackWidths.computeIfAbsent(codePoint, value ->
            Math.round((float) FALLBACK.getStringBounds(Character.toString(value), METRICS).getWidth()));
    }

    void draw(Graphics2D graphics, String text, int x, int y, int right) {
        graphics.setFont(FALLBACK);
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        for (int index = 0; index < text.length() && x < right;) {
            int codePoint = text.codePointAt(index);
            Glyph glyph = glyphs.get(codePoint);
            int advance = advance(codePoint, glyph);
            if (glyph != null) glyph.draw(graphics, x, y);
            else if (advance > 0 && !Character.isWhitespace(codePoint)) {
                String value = Character.toString(codePoint);
                graphics.setColor(SHADOW);
                graphics.drawString(value, x + 1, y + 8);
                graphics.setColor(Color.WHITE);
                graphics.drawString(value, x, y + 7);
            }
            x += advance;
            index += Character.charCount(codePoint);
        }
    }
}
