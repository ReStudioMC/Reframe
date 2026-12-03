package restudio.reframe;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;

import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;

public final class FrameSettings {
    private static final Logger LOGGER = LoggerFactory.getLogger("ReFrame");
    private static Path file;
    private static final String TITLE_BACKGROUND = "titleBackground";
    private static final String TITLE_MODE = "titleMode";
    private static final String CUSTOM_TITLE = "customTitle";
    private static final String MINECRAFT_SCENE = "minecraft_scene";
    private static final String SOLID = "solid";
    private static final Pattern INVALID_TITLE_CHARACTERS = Pattern.compile("[\\p{Cc}\\p{Cs}\\p{Zl}\\p{Zp}]");
    public static final int MAX_TITLE_LENGTH = 120;

    public enum TitleMode {
        COMPACT("compact"),
        FULL("full"),
        WORLD_OR_SERVER("world_or_server"),
        CUSTOM("custom");

        private final String id;

        TitleMode(String id) {
            this.id = id;
        }

        public String id() {
            return id;
        }

        static TitleMode fromId(String id) {
            for (TitleMode mode : values()) {
                if (mode.id.equals(id)) return mode;
            }
            return COMPACT;
        }
    }

    public record Options(boolean solidTitle, TitleMode titleMode, String customTitle) {
        public Options {
            customTitle = cleanTitle(customTitle);
        }
    }

    private static volatile Options options = new Options(false, TitleMode.COMPACT, "");
    private static CompletableFuture<Boolean> write = CompletableFuture.completedFuture(true);

    public static void initialize(Path configDir) {
        file = configDir.resolve("reframe.properties");
        try (var reader = Files.newBufferedReader(file)) {
            Properties settings = new Properties();
            settings.load(reader);
            options = new Options(
                    SOLID.equals(settings.getProperty(TITLE_BACKGROUND)),
                    TitleMode.fromId(settings.getProperty(TITLE_MODE)),
                    settings.getProperty(CUSTOM_TITLE, "")
            );
        } catch (NoSuchFileException ignored) {
        } catch (IOException | IllegalArgumentException exception) {
            LOGGER.warn("Could not load ReFrame options from {}", file, exception);
        }
    }

    public static Options options() {
        return options;
    }

    public static boolean saving() {
        return !write.isDone();
    }

    public static CompletableFuture<Boolean> save(Options next) {
        if (saving()) {
            return CompletableFuture.completedFuture(false);
        }
        if (next.equals(options)) {
            return CompletableFuture.completedFuture(true);
        }
        Path target = file;
        write = CompletableFuture.supplyAsync(() -> writeOptions(target, next), task -> Thread.ofPlatform().name("ReFrame settings").start(task));
        return write;
    }

    private static boolean writeOptions(Path target, Options next) {
        try {
            Files.createDirectories(target.getParent());
            Path temporary = Files.createTempFile(target.getParent(), "reframe-", ".tmp");
            try {
                Properties settings = new Properties();
                settings.setProperty(TITLE_BACKGROUND, next.solidTitle() ? SOLID : MINECRAFT_SCENE);
                settings.setProperty(TITLE_MODE, next.titleMode().id);
                settings.setProperty(CUSTOM_TITLE, next.customTitle());
                try (var writer = Files.newBufferedWriter(temporary)) {
                    settings.store(writer, null);
                }
                try {
                    Files.move(temporary, target, ATOMIC_MOVE, REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException ignored) {
                    Files.move(temporary, target, REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temporary);
            }
            options = next;
            return true;
        } catch (IOException exception) {
            LOGGER.warn("Could not save ReFrame options to {}", target, exception);
            return false;
        }
    }

    public static String cleanTitle(String title) {
        String cleaned = INVALID_TITLE_CHARACTERS.matcher(title).replaceAll("");
        if (cleaned.length() > MAX_TITLE_LENGTH) {
            int limit = Character.isHighSurrogate(cleaned.charAt(MAX_TITLE_LENGTH - 1)) ? MAX_TITLE_LENGTH - 1 : MAX_TITLE_LENGTH;
            cleaned = cleaned.substring(0, limit);
        }
        return cleaned.isBlank() ? "" : cleaned;
    }
}
