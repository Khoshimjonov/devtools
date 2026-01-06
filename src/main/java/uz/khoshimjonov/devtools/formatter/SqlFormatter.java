package uz.khoshimjonov.devtools.formatter;

import java.util.*;
import java.util.regex.*;

public class SqlFormatter implements TextFormatter {

    private static final Set<String> MAJOR_KEYWORDS = Set.of(
            "SELECT", "FROM", "WHERE", "JOIN", "LEFT", "RIGHT", "INNER", "OUTER",
            "FULL", "CROSS", "ON", "AND", "OR", "GROUP", "HAVING", "ORDER",
            "LIMIT", "OFFSET", "UNION", "INTERSECT", "EXCEPT", "INSERT", "INTO",
            "VALUES", "UPDATE", "SET", "DELETE", "CREATE", "ALTER", "DROP",
            "TABLE", "INDEX", "VIEW", "WITH", "AS", "CASE", "WHEN", "THEN",
            "ELSE", "END", "FETCH", "NEXT", "ROWS", "ONLY"
    );

    private static final Set<String> NEWLINE_BEFORE = Set.of(
            "SELECT", "FROM", "WHERE", "JOIN", "LEFT", "RIGHT", "INNER", "OUTER",
            "FULL", "CROSS", "AND", "OR", "GROUP", "HAVING", "ORDER", "LIMIT",
            "OFFSET", "UNION", "INTERSECT", "EXCEPT", "INSERT", "VALUES", "UPDATE",
            "SET", "DELETE", "CREATE", "ALTER", "DROP", "WITH", "FETCH"
    );

    private static final Set<String> ALL_KEYWORDS = Set.of(
            "SELECT", "FROM", "WHERE", "JOIN", "LEFT", "RIGHT", "INNER", "OUTER",
            "FULL", "CROSS", "ON", "AND", "OR", "NOT", "IN", "EXISTS", "BETWEEN",
            "LIKE", "IS", "NULL", "TRUE", "FALSE", "AS", "GROUP", "BY", "HAVING",
            "ORDER", "ASC", "DESC", "LIMIT", "OFFSET", "UNION", "ALL", "DISTINCT",
            "INSERT", "INTO", "VALUES", "UPDATE", "SET", "DELETE", "CREATE", "ALTER",
            "DROP", "TABLE", "INDEX", "VIEW", "PRIMARY", "KEY", "FOREIGN", "REFERENCES",
            "CONSTRAINT", "UNIQUE", "DEFAULT", "CHECK", "CASCADE", "RESTRICT", "WITH",
            "CASE", "WHEN", "THEN", "ELSE", "END", "CAST", "COALESCE", "NULLIF",
            "COUNT", "SUM", "AVG", "MIN", "MAX", "OVER", "PARTITION", "ROW_NUMBER",
            "RANK", "DENSE_RANK", "LAG", "LEAD", "FETCH", "NEXT", "ROWS", "ONLY",
            "EXCEPT", "INTERSECT", "MINUS", "TOP", "RETURNING"
    );

    @Override
    public String format(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }

        List<String> statements = splitStatements(text.trim());
        StringBuilder result = new StringBuilder();

        for (int i = 0; i < statements.size(); i++) {
            if (i > 0) {
                result.append("\n\n");
            }
            result.append(formatStatement(statements.get(i).trim()));
        }

        return result.toString();
    }

    private List<String> splitStatements(String text) {
        List<String> statements = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inString = false;
        char stringChar = 0;

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);

            if (!inString && (c == '\'' || c == '"')) {
                inString = true;
                stringChar = c;
            } else if (inString && c == stringChar) {
                if (i + 1 < text.length() && text.charAt(i + 1) == stringChar) {
                    current.append(c);
                    i++;
                } else {
                    inString = false;
                }
            }

            if (!inString && c == ';') {
                current.append(c);
                String stmt = current.toString().trim();
                if (!stmt.isEmpty()) {
                    statements.add(stmt);
                }
                current.setLength(0);
            } else {
                current.append(c);
            }
        }

        String remaining = current.toString().trim();
        if (!remaining.isEmpty()) {
            statements.add(remaining);
        }

        return statements;
    }

    private String formatStatement(String sql) {
        sql = sql.replaceAll("\\s+", " ").trim();

        List<String> tokens = tokenize(sql);
        StringBuilder result = new StringBuilder();
        int indent = 0;

        for (int i = 0; i < tokens.size(); i++) {
            String token = tokens.get(i);
            String upper = token.toUpperCase();

            if (upper.equals("(")) {
                result.append(token);
                String next = (i + 1 < tokens.size()) ? tokens.get(i + 1).toUpperCase() : "";
                if (next.equals("SELECT")) {
                    indent++;
                    result.append("\n").append("    ".repeat(indent));
                }
            } else if (upper.equals(")")) {
                // Check if we need to decrease indent
                if (indent > 0 && wasSubquery(tokens, i)) {
                    indent--;
                    result.append("\n").append("    ".repeat(indent));
                }
                result.append(token);
            } else if (NEWLINE_BEFORE.contains(upper)) {
                if (result.length() > 0 && !result.toString().endsWith("\n")) {
                    result.append("\n").append("    ".repeat(indent));
                }
                result.append(ALL_KEYWORDS.contains(upper) ? upper : token);
            } else if (upper.equals(",")) {
                result.append(token);
            } else if (upper.equals(";")) {
                result.append(token);
            } else {
                if (result.length() > 0) {
                    char last = result.charAt(result.length() - 1);
                    if (last != ' ' && last != '\n' && last != '(' && last != '.') {
                        result.append(' ');
                    }
                }
                result.append(ALL_KEYWORDS.contains(upper) ? upper : token);
            }
        }

        return result.toString();
    }

    private boolean wasSubquery(List<String> tokens, int closingParenIndex) {
        int depth = 1;
        for (int i = closingParenIndex - 1; i >= 0; i--) {
            String t = tokens.get(i);
            if (t.equals(")")) depth++;
            else if (t.equals("(")) {
                depth--;
                if (depth == 0) {
                    if (i + 1 < tokens.size() && tokens.get(i + 1).equalsIgnoreCase("SELECT")) {
                        return true;
                    }
                    return false;
                }
            }
        }
        return false;
    }

    private List<String> tokenize(String sql) {
        List<String> tokens = new ArrayList<>();
        Pattern pattern = Pattern.compile(
                "'(?:[^'\\\\]|\\\\.)*'|\"(?:[^\"\\\\]|\\\\.)*\"|--[^\\n]*|/\\*.*?\\*/|\\w+|[(),;.]|::\\w+|[<>=!]+|\\S",
                Pattern.DOTALL
        );

        Matcher matcher = pattern.matcher(sql);
        while (matcher.find()) {
            tokens.add(matcher.group());
        }

        return tokens;
    }
}