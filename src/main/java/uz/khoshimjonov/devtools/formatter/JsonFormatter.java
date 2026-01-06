package uz.khoshimjonov.devtools.formatter;

import com.google.gson.*;

public class JsonFormatter implements TextFormatter {

    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .serializeNulls()
            .disableHtmlEscaping()
            .create();

    @Override
    public String format(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }

        String trimmed = text.trim();

        try {
            JsonElement element = JsonParser.parseString(trimmed);
            return GSON.toJson(element);
        } catch (JsonSyntaxException ignored) {
        }

        return formatPartial(trimmed);
    }

    private String formatPartial(String text) {
        StringBuilder result = new StringBuilder();
        int indent = 0;
        boolean inString = false;
        boolean escaped = false;

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);

            if (escaped) {
                result.append(c);
                escaped = false;
                continue;
            }

            if (c == '\\' && inString) {
                result.append(c);
                escaped = true;
                continue;
            }

            if (c == '"') {
                inString = !inString;
                result.append(c);
                continue;
            }

            if (inString) {
                result.append(c);
                continue;
            }

            switch (c) {
                case '{', '[' -> {
                    result.append(c);
                    indent++;
                    result.append('\n').append("    ".repeat(indent));
                }
                case '}', ']' -> {
                    indent = Math.max(0, indent - 1);
                    result.append('\n').append("    ".repeat(indent)).append(c);
                }
                case ',' -> result.append(c).append('\n').append("    ".repeat(indent));
                case ':' -> result.append(": ");
                default -> {
                    if (!Character.isWhitespace(c)) {
                        result.append(c);
                    }
                }
            }
        }

        return result.toString();
    }
}