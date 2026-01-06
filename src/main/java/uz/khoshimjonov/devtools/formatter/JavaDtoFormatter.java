package uz.khoshimjonov.devtools.formatter;

import java.util.*;
import java.util.regex.*;

public class JavaDtoFormatter implements TextFormatter {

    private static final Pattern TO_STRING_PATTERN = Pattern.compile("(\\w+)\\s*([{(])(.*)([})])\\s*$", Pattern.DOTALL);
    private static final Pattern NESTED_OBJECT_PATTERN = Pattern.compile("^\\w+\\s*[{(].*[})]$", Pattern.DOTALL);

    @Override
    public String format(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }

        String trimmed = text.trim();

        int objectStart = findObjectStart(trimmed);
        if (objectStart > 0) {
            String prefix = trimmed.substring(0, objectStart).trim();
            String objectPart = trimmed.substring(objectStart).trim();

            if (isToStringOutput(objectPart)) {
                StringBuilder result = new StringBuilder();
                if (!prefix.isEmpty()) {
                    result.append(prefix).append("\n\n");
                }
                result.append(formatToString(objectPart, 0));
                return result.toString();
            }
        }

        if (isToStringOutput(trimmed)) {
            return formatToString(trimmed, 0);
        }

        if (isClassDefinition(trimmed)) {
            return formatClassDefinition(trimmed);
        }

        if (trimmed.contains("=") && !trimmed.contains("{") && !trimmed.contains("(")) {
            return formatKeyValuePairs(trimmed);
        }

        return formatGenericCode(trimmed);
    }

    private int findObjectStart(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '{' || c == '(') {
                int nameStart = i - 1;
                while (nameStart >= 0 && Character.isLetterOrDigit(text.charAt(nameStart))) {
                    nameStart--;
                }
                nameStart++;
                if (nameStart < i && Character.isLetter(text.charAt(nameStart))) {
                    return nameStart;
                }
            }
        }
        return -1;
    }

    private boolean isToStringOutput(String text) {
        return NESTED_OBJECT_PATTERN.matcher(text.trim()).matches();
    }

    private boolean isClassDefinition(String text) {
        return text.contains("class ") || text.contains("interface ") ||
                text.contains("public ") || text.contains("private ") ||
                text.contains("protected ") || text.startsWith("@");
    }

    private String formatToString(String text, int baseIndent) {
        StringBuilder result = new StringBuilder();
        String indent = "    ".repeat(baseIndent);
        String fieldIndent = "    ".repeat(baseIndent + 1);

        Matcher matcher = TO_STRING_PATTERN.matcher(text.trim());
        if (!matcher.matches()) {
            return text;
        }

        String className = matcher.group(1);
        String content = matcher.group(3).trim();

        result.append(indent).append(className).append(" {\n");

        List<FieldEntry> fields = parseFields(content);

        for (FieldEntry field : fields) {
            result.append(fieldIndent);
            if (field.value.isEmpty()) {
                result.append(formatValue(field.name, baseIndent + 1));
            } else {
                result.append(field.name).append(" = ");
                result.append(formatValue(field.value, baseIndent + 1));
            }
            result.append("\n");
        }

        result.append(indent).append("}");

        return result.toString();
    }

    private record FieldEntry(String name, String value) {}

    private List<FieldEntry> parseFields(String content) {
        List<FieldEntry> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int depth = 0;
        boolean inString = false;
        char stringChar = 0;

        for (int i = 0; i < content.length(); i++) {
            char c = content.charAt(i);
            char prev = i > 0 ? content.charAt(i - 1) : 0;

            if (!inString && (c == '"' || c == '\'')) {
                inString = true;
                stringChar = c;
                current.append(c);
            } else if (inString) {
                current.append(c);
                if (c == stringChar && prev != '\\') {
                    inString = false;
                }
            } else if (c == '(' || c == '{' || c == '[') {
                depth++;
                current.append(c);
            } else if (c == ')' || c == '}' || c == ']') {
                depth--;
                current.append(c);
            } else if (c == ',' && depth == 0) {
                addField(fields, current.toString().trim());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }

        String remaining = current.toString().trim();
        if (!remaining.isEmpty()) {
            addField(fields, remaining);
        }

        return fields;
    }

    private void addField(List<FieldEntry> fields, String fieldStr) {
        if (fieldStr.isEmpty()) {
            return;
        }

        int eqIndex = findEqualsSign(fieldStr);
        if (eqIndex > 0) {
            String name = fieldStr.substring(0, eqIndex).trim();
            String value = fieldStr.substring(eqIndex + 1).trim();
            fields.add(new FieldEntry(name, value));
        } else {
            fields.add(new FieldEntry(fieldStr, ""));
        }
    }

    private int findEqualsSign(String text) {
        int depth = 0;
        boolean inString = false;
        char stringChar = 0;

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            char prev = i > 0 ? text.charAt(i - 1) : 0;

            if (!inString && (c == '"' || c == '\'')) {
                inString = true;
                stringChar = c;
            } else if (inString && c == stringChar && prev != '\\') {
                inString = false;
            } else if (!inString) {
                if (c == '(' || c == '{' || c == '[') {
                    depth++;
                } else if (c == ')' || c == '}' || c == ']') {
                    depth--;
                } else if (c == '=' && depth == 0) {
                    if (i > 0 && (prev == '!' || prev == '=' || prev == '<' || prev == '>')) {
                        continue;
                    }
                    if (i + 1 < text.length() && text.charAt(i + 1) == '=') {
                        continue;
                    }
                    return i;
                }
            }
        }
        return -1;
    }

    private String formatValue(String value, int indent) {
        if (value == null || value.isEmpty()) {
            return "null";
        }

        String trimmed = value.trim();

        if (trimmed.equals("null") || trimmed.equals("true") || trimmed.equals("false")) {
            return trimmed;
        }

        if (trimmed.matches("-?\\d+(\\.\\d+)?([eE][+-]?\\d+)?[fFdDlL]?")) {
            return trimmed;
        }

        if ((trimmed.startsWith("\"") && trimmed.endsWith("\"")) ||
                (trimmed.startsWith("'") && trimmed.endsWith("'"))) {
            return trimmed;
        }

        if (isToStringOutput(trimmed)) {
            String formatted = formatToString(trimmed, indent);
            String[] lines = formatted.split("\n", 2);
            if (lines.length > 1) {
                return lines[0].trim() + "\n" + lines[1];
            }
            return formatted.trim();
        }

        if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
            return formatArray(trimmed, indent);
        }

        return trimmed;
    }

    private String formatArray(String array, int indent) {
        String content = array.substring(1, array.length() - 1).trim();
        if (content.isEmpty()) {
            return "[]";
        }

        List<FieldEntry> items = parseFields(content);

        if (items.size() == 1 && items.get(0).value.isEmpty() && !isToStringOutput(items.get(0).name)) {
            String formatted = formatValue(items.get(0).name, indent);
            if (!formatted.contains("\n") && formatted.length() < 40) {
                return "[" + formatted + "]";
            }
        }

        StringBuilder result = new StringBuilder("[\n");
        String itemIndent = "    ".repeat(indent + 1);
        String closeIndent = "    ".repeat(indent);

        for (int i = 0; i < items.size(); i++) {
            FieldEntry item = items.get(i);
            String val = item.value.isEmpty() ? item.name : item.name + "=" + item.value;
            result.append(itemIndent).append(formatValue(val, indent + 1));
            if (i < items.size() - 1) {
                result.append(",");
            }
            result.append("\n");
        }

        result.append(closeIndent).append("]");
        return result.toString();
    }

    private String formatKeyValuePairs(String text) {
        StringBuilder result = new StringBuilder();
        String[] pairs = text.split(",");

        for (int i = 0; i < pairs.length; i++) {
            String pair = pairs[i].trim();
            int eq = pair.indexOf('=');
            if (eq > 0) {
                String key = pair.substring(0, eq).trim();
                String val = pair.substring(eq + 1).trim();
                result.append(key).append(" = ").append(val);
            } else {
                result.append(pair);
            }
            if (i < pairs.length - 1) {
                result.append("\n");
            }
        }

        return result.toString();
    }

    private String formatClassDefinition(String text) {
        StringBuilder result = new StringBuilder();
        String[] lines = text.split("\n");
        int indent = 0;

        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                result.append("\n");
                continue;
            }

            if (trimmed.startsWith("}")) {
                indent = Math.max(0, indent - 1);
            }

            result.append("    ".repeat(indent)).append(trimmed).append("\n");

            if (trimmed.endsWith("{")) {
                indent++;
            }
        }

        return result.toString().trim();
    }

    private String formatGenericCode(String text) {
        return formatClassDefinition(text);
    }
}