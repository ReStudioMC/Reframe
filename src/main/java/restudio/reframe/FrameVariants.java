package restudio.reframe;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;

public final class FrameVariants {
    private static final Properties INDEX = load();

    private FrameVariants() {
    }

    public static String variant(String loader, String minecraft) {
        if (INDEX == null) return null;
        return required(loader + "." + minecraft);
    }

    public static String implementation(String loader, String minecraft, String simpleName) {
        String selection = variant(loader, minecraft);
        return selection == null ? "restudio.reframe." + simpleName : "restudio.reframe.variant." + selection + "." + simpleName;
    }

    static List<String> mixins(String loader, String minecraft) {
        String selection = variant(loader, minecraft);
        if (selection == null) throw new IllegalStateException("ReFrame version index is missing");
        return Arrays.stream(required(selection + ".mixins").split(","))
                .map(name -> selection + "." + name)
                .toList();
    }

    static String loaderVersion(String loader, String minecraft) {
        return required(loader + "." + minecraft + ".loaderVersion");
    }

    private static String required(String key) {
        String value = INDEX.getProperty(key);
        if (value == null || value.isBlank()) throw new IllegalStateException("ReFrame version entry is missing for " + key);
        return value;
    }

    private static Properties load() {
        try (InputStream input = FrameVariants.class.getResourceAsStream("/reframe-variants.properties")) {
            if (input == null) return null;
            Properties index = new Properties();
            index.load(input);
            return index;
        } catch (IOException error) {
            throw new IllegalStateException("Could not read the ReFrame version index", error);
        }
    }
}
