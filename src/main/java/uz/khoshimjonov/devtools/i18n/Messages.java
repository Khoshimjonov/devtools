package uz.khoshimjonov.devtools.i18n;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.MessageFormat;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

public class Messages {

    private static Map<String, String> messages = new HashMap<>();
    private static String currentLanguage = "en";

    static {
        setLocale("en");
    }

    public static void setLocale(String language) {
        currentLanguage = language;
        messages.clear();

        try {
            String resourceName = "/messages_" + language + ".properties";
            InputStream stream = Messages.class.getResourceAsStream(resourceName);

            if (stream == null) {
                stream = Messages.class.getResourceAsStream("/messages_en.properties");
            }

            if (stream != null) {
                Properties props = new Properties();
                props.load(new InputStreamReader(stream, StandardCharsets.UTF_8));

                for (String key : props.stringPropertyNames()) {
                    messages.put(key, props.getProperty(key));
                }

                stream.close();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static String get(String key) {
        return messages.getOrDefault(key, key);
    }

    public static String get(String key, Object... args) {
        String pattern = messages.getOrDefault(key, key);
        try {
            return MessageFormat.format(pattern, args);
        } catch (Exception e) {
            return pattern;
        }
    }

    public static String getCurrentLanguage() {
        return currentLanguage;
    }
}