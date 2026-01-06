package uz.khoshimjonov.devtools.ui;

import uz.khoshimjonov.devtools.formatter.*;
import uz.khoshimjonov.devtools.i18n.Messages;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;
import org.fife.ui.rsyntaxtextarea.Theme;
import org.fife.ui.rtextarea.RTextScrollPane;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.*;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

public class FormatterWindow extends JFrame {

    private static final Pattern XML_CONTAINS = Pattern.compile("</[a-zA-Z]|/>");
    private static final Pattern JAVA_TO_STRING = Pattern.compile("\\w+\\s*[{(][^{}()]*=.*[})]");
    private static final Pattern JAVA_CLASS_DEF = Pattern.compile("\\b(class|interface|enum|record)\\s+\\w+");
    private static final Pattern JAVA_ANNOTATION = Pattern.compile("@\\w+\\s*(\\(|$|\\s)");
    private static final Pattern JAVA_MODIFIERS = Pattern.compile("\\b(public|private|protected)\\s+(static\\s+)?(final\\s+)?(class|interface|enum|record|void|int|long|String|boolean|double|float|byte|short|char|\\w+)\\s");

    private static final Set<String> SQL_START_KEYWORDS = Set.of(
            "SELECT", "INSERT", "UPDATE", "DELETE", "CREATE", "ALTER", "DROP",
            "WITH", "MERGE", "TRUNCATE", "GRANT", "REVOKE", "EXPLAIN", "ANALYZE",
            "BEGIN", "COMMIT", "ROLLBACK", "SAVEPOINT", "SET", "SHOW", "DESCRIBE",
            "USE", "CALL", "EXECUTE", "PREPARE", "DEALLOCATE"
    );

    private static final Set<String> SQL_BODY_KEYWORDS = Set.of(
            "FROM", "WHERE", "JOIN", "INNER", "OUTER", "LEFT", "RIGHT", "CROSS",
            "GROUP BY", "ORDER BY", "HAVING", "LIMIT", "OFFSET", "UNION", "INTERSECT",
            "EXCEPT", "INTO", "VALUES", "SET", "RETURNING", "ON CONFLICT"
    );

    private static final Map<String, TextFormatter> FORMATTERS = new ConcurrentHashMap<>();
    private static Theme darkTheme;

    static {
        FORMATTERS.put("json", new JsonFormatter());
        FORMATTERS.put("xml", new XmlFormatter());
        FORMATTERS.put("sql", new SqlFormatter());
        FORMATTERS.put("java", new JavaDtoFormatter());

        try {
            darkTheme = Theme.load(FormatterWindow.class.getResourceAsStream(
                    "/org/fife/ui/rsyntaxtextarea/themes/dark.xml"));
        } catch (Exception ignored) {
        }
    }

    private static final Map<String, String> SYNTAX_STYLES = Map.of(
            "json", SyntaxConstants.SYNTAX_STYLE_JSON,
            "xml", SyntaxConstants.SYNTAX_STYLE_XML,
            "sql", SyntaxConstants.SYNTAX_STYLE_SQL,
            "java", SyntaxConstants.SYNTAX_STYLE_JAVA
    );

    private static final Color BG_DARK = new Color(30, 30, 34);
    private static final Color BG_HEADER = new Color(38, 38, 42);
    private static final Color BG_BUTTON = new Color(50, 50, 55);
    private static final Color BG_BUTTON_HOVER = new Color(60, 60, 65);
    private static final Color BG_BUTTON_ACTIVE = new Color(99, 102, 241);
    private static final Color BG_BUTTON_CLOSE = new Color(65, 65, 70);
    private static final Color BG_BUTTON_CLOSE_HOVER = new Color(200, 60, 60);
    private static final Color FG_TEXT = new Color(240, 240, 240);
    private static final Color FG_INACTIVE = new Color(155, 155, 160);

    private RSyntaxTextArea textArea;
    private String formattedText;
    private String formatType;
    private final String originalText;
    private JPanel formatButtonsPanel;
    private JButton[] formatButtons;
    private Timer copyFeedbackTimer;

    public FormatterWindow(String text) {
        this.originalText = text;
        this.formatType = detectFormatType(text);
        this.formattedText = format(text, formatType);

        initializeWindow();
        createUI();
        positionOnCurrentScreen();
        setupCloseListeners();
    }

    private void initializeWindow() {
        setUndecorated(true);
        setSize(700, 500);
        setAlwaysOnTop(true);
        getRootPane().setBorder(BorderFactory.createLineBorder(new Color(55, 55, 60), 1));
    }

    private void createUI() {
        JPanel mainPanel = new JPanel(new BorderLayout(0, 0));
        mainPanel.setBackground(BG_DARK);

        mainPanel.add(createTitleBar(), BorderLayout.NORTH);
        mainPanel.add(createEditor(), BorderLayout.CENTER);
        mainPanel.add(createBottomPanel(), BorderLayout.SOUTH);

        add(mainPanel);
    }

    private JPanel createTitleBar() {
        JPanel titleBar = new JPanel(new BorderLayout());
        titleBar.setBackground(BG_HEADER);
        titleBar.setBorder(new EmptyBorder(10, 14, 10, 14));

        JLabel titleLabel = new JLabel(Messages.get("formatter.title"));
        titleLabel.setForeground(FG_TEXT);
        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        titleBar.add(titleLabel, BorderLayout.WEST);

        formatButtonsPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        formatButtonsPanel.setOpaque(false);
        createFormatButtons();
        titleBar.add(formatButtonsPanel, BorderLayout.EAST);

        return titleBar;
    }

    private void createFormatButtons() {
        formatButtonsPanel.removeAll();

        String[] formats = {"JSON", "XML", "SQL", "JAVA"};
        formatButtons = new JButton[formats.length];

        for (int i = 0; i < formats.length; i++) {
            String format = formats[i];
            boolean isActive = format.equalsIgnoreCase(formatType);

            JButton btn = new JButton(format);
            btn.setFont(new Font("Segoe UI", Font.PLAIN, 11));
            btn.setForeground(isActive ? Color.WHITE : FG_INACTIVE);
            btn.setBackground(isActive ? BG_BUTTON_ACTIVE : BG_BUTTON);
            btn.setPreferredSize(new Dimension(50, 26));
            btn.setBorder(BorderFactory.createEmptyBorder());
            btn.setFocusPainted(false);
            btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            final int index = i;
            btn.addActionListener(e -> switchFormat(format.toLowerCase(), index));

            if (!isActive) {
                btn.addMouseListener(new MouseAdapter() {
                    public void mouseEntered(MouseEvent e) {
                        if (!format.equalsIgnoreCase(formatType)) {
                            btn.setBackground(BG_BUTTON_HOVER);
                        }
                    }
                    public void mouseExited(MouseEvent e) {
                        if (!format.equalsIgnoreCase(formatType)) {
                            btn.setBackground(BG_BUTTON);
                        }
                    }
                });
            }

            formatButtons[i] = btn;
            formatButtonsPanel.add(btn);
        }

        formatButtonsPanel.add(Box.createHorizontalStrut(8));

        JButton closeBtn = new JButton("X");
        closeBtn.setFont(new Font("Segoe UI", Font.BOLD, 11));
        closeBtn.setForeground(Color.WHITE);
        closeBtn.setBackground(BG_BUTTON_CLOSE);
        closeBtn.setPreferredSize(new Dimension(28, 26));
        closeBtn.setBorder(BorderFactory.createEmptyBorder());
        closeBtn.setFocusPainted(false);
        closeBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        closeBtn.addActionListener(e -> dispose());
        closeBtn.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) { closeBtn.setBackground(BG_BUTTON_CLOSE_HOVER); }
            public void mouseExited(MouseEvent e) { closeBtn.setBackground(BG_BUTTON_CLOSE); }
        });
        formatButtonsPanel.add(closeBtn);

        formatButtonsPanel.revalidate();
        formatButtonsPanel.repaint();
    }

    private void switchFormat(String newFormat, int buttonIndex) {
        if (newFormat.equals(formatType)) {
            return;
        }

        formatType = newFormat;
        formattedText = format(originalText, formatType);
        textArea.setText(formattedText);
        textArea.setCaretPosition(0);
        textArea.setSyntaxEditingStyle(SYNTAX_STYLES.getOrDefault(formatType, SyntaxConstants.SYNTAX_STYLE_NONE));

        String[] formats = {"json", "xml", "sql", "java"};
        for (int i = 0; i < formatButtons.length; i++) {
            boolean isActive = formats[i].equals(formatType);
            formatButtons[i].setBackground(isActive ? BG_BUTTON_ACTIVE : BG_BUTTON);
            formatButtons[i].setForeground(isActive ? Color.WHITE : FG_INACTIVE);
        }
    }

    private JScrollPane createEditor() {
        textArea = new RSyntaxTextArea();
        textArea.setText(formattedText);
        textArea.setEditable(false);
        textArea.setCodeFoldingEnabled(true);
        textArea.setAntiAliasingEnabled(true);
        textArea.setFont(new Font("Consolas", Font.PLAIN, 13));
        textArea.setCaretPosition(0);
        textArea.setSyntaxEditingStyle(SYNTAX_STYLES.getOrDefault(formatType, SyntaxConstants.SYNTAX_STYLE_NONE));

        applyTheme();

        RTextScrollPane scrollPane = new RTextScrollPane(textArea);
        scrollPane.setBorder(null);
        scrollPane.setLineNumbersEnabled(true);

        return scrollPane;
    }

    private void applyTheme() {
        if (darkTheme != null) {
            darkTheme.apply(textArea);
        } else {
            textArea.setBackground(BG_DARK);
            textArea.setForeground(new Color(220, 220, 225));
            textArea.setCaretColor(Color.WHITE);
        }
    }

    private JPanel createBottomPanel() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        panel.setBackground(BG_HEADER);
        panel.setBorder(new EmptyBorder(10, 14, 10, 14));

        JButton copyBtn = createButton(Messages.get("formatter.copy"), BG_BUTTON_ACTIVE, Color.WHITE, true);
        copyBtn.addActionListener(e -> copyToClipboard(copyBtn));
        panel.add(copyBtn);

        JButton closeBtn = createButton(Messages.get("formatter.close"), new Color(55, 55, 60), new Color(200, 200, 205), false);
        closeBtn.addActionListener(e -> dispose());
        panel.add(closeBtn);

        return panel;
    }

    private JButton createButton(String text, Color bg, Color fg, boolean bold) {
        JButton btn = new JButton(text);
        btn.setBackground(bg);
        btn.setForeground(fg);
        btn.setFont(new Font("Segoe UI", bold ? Font.BOLD : Font.PLAIN, 12));
        btn.setPreferredSize(new Dimension(80, 30));
        btn.setBorder(BorderFactory.createEmptyBorder());
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private void copyToClipboard(JButton button) {
        Toolkit.getDefaultToolkit().getSystemClipboard()
                .setContents(new StringSelection(formattedText), null);

        String originalText = button.getText();
        button.setText(Messages.get("formatter.copied"));

        if (copyFeedbackTimer != null && copyFeedbackTimer.isRunning()) {
            copyFeedbackTimer.stop();
        }

        copyFeedbackTimer = new Timer(1200, e -> button.setText(originalText));
        copyFeedbackTimer.setRepeats(false);
        copyFeedbackTimer.start();
    }

    private void setupCloseListeners() {
        addWindowFocusListener(new WindowFocusListener() {
            public void windowGainedFocus(WindowEvent e) {}
            public void windowLostFocus(WindowEvent e) { dispose(); }
        });

        KeyAdapter escListener = new KeyAdapter() {
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    dispose();
                }
            }
        };

        addKeyListener(escListener);
        textArea.addKeyListener(escListener);
    }

    private void positionOnCurrentScreen() {
        Point mouse = MouseInfo.getPointerInfo().getLocation();
        GraphicsConfiguration gc = getGraphicsConfigurationForPoint(mouse.x, mouse.y);
        Rectangle bounds = gc.getBounds();
        Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(gc);

        int availableWidth = bounds.width - insets.left - insets.right;
        int availableHeight = bounds.height - insets.top - insets.bottom;

        int x = bounds.x + insets.left + (availableWidth - getWidth()) / 2;
        int y = bounds.y + insets.top + (availableHeight - getHeight()) / 2;

        setLocation(x, y);
    }

    private GraphicsConfiguration getGraphicsConfigurationForPoint(int x, int y) {
        for (GraphicsDevice device : GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices()) {
            GraphicsConfiguration gc = device.getDefaultConfiguration();
            if (gc.getBounds().contains(x, y)) {
                return gc;
            }
        }
        return GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration();
    }

    private String detectFormatType(String text) {
        if (text == null || text.isBlank()) {
            return "json";
        }

        String trimmed = text.trim();
        int len = trimmed.length();

        if (len == 0) {
            return "json";
        }

        char firstChar = trimmed.charAt(0);
        char lastChar = trimmed.charAt(len - 1);

        if (firstChar == '{' || firstChar == '[') {
            if ((firstChar == '{' && lastChar == '}') || (firstChar == '[' && lastChar == ']')) {
                return "json";
            }
            if (countChar(trimmed, '{') > 0 || countChar(trimmed, '[') > 0) {
                return "json";
            }
        }

        if (firstChar == '<') {
            if (len > 1) {
                char second = trimmed.charAt(1);
                if (Character.isLetter(second) || second == '?' || second == '!') {
                    return "xml";
                }
            }
        }

        if (XML_CONTAINS.matcher(trimmed).find()) {
            return "xml";
        }

        String firstLine = getFirstLine(trimmed);
        String firstWord = getFirstWord(firstLine).toUpperCase();

        if (SQL_START_KEYWORDS.contains(firstWord)) {
            return "sql";
        }

        String upperText = trimmed.toUpperCase();
        for (String keyword : SQL_BODY_KEYWORDS) {
            if (upperText.contains(" " + keyword + " ") || upperText.contains(" " + keyword + "\n")) {
                for (String k : SQL_START_KEYWORDS) {
                    if (upperText.contains(k)) {
                        return "sql";
                    }
                }
            }
        }

        if (JAVA_TO_STRING.matcher(trimmed).find()) {
            return "java";
        }

        if (JAVA_CLASS_DEF.matcher(trimmed).find()) {
            return "java";
        }

        if (JAVA_ANNOTATION.matcher(trimmed).find()) {
            return "java";
        }

        if (JAVA_MODIFIERS.matcher(trimmed).find()) {
            return "java";
        }

        if (trimmed.contains("= new ") || trimmed.contains(".get(") ||
                trimmed.contains(".set(") || trimmed.contains("::") ||
                trimmed.contains("-> {") || trimmed.contains("-> ")) {
            return "java";
        }

        if (looksLikeJson(trimmed)) {
            return "json";
        }

        if (looksLikeKeyValue(trimmed)) {
            return "java";
        }

        return "json";
    }

    private String getFirstLine(String text) {
        int newline = text.indexOf('\n');
        return newline > 0 ? text.substring(0, newline).trim() : text.trim();
    }

    private String getFirstWord(String line) {
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (Character.isWhitespace(c) || c == '(' || c == ';') {
                return line.substring(0, i);
            }
        }
        return line;
    }

    private int countChar(String text, char target) {
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == target) {
                count++;
            }
        }
        return count;
    }

    private boolean looksLikeJson(String text) {
        int braces = 0;
        int brackets = 0;
        int colons = 0;
        int quotes = 0;
        boolean inString = false;
        int limit = Math.min(text.length(), 500);

        for (int i = 0; i < limit; i++) {
            char c = text.charAt(i);

            if (c == '"' && (i == 0 || text.charAt(i - 1) != '\\')) {
                inString = !inString;
                quotes++;
            }

            if (!inString) {
                switch (c) {
                    case '{' -> braces++;
                    case '}' -> braces--;
                    case '[' -> brackets++;
                    case ']' -> brackets--;
                    case ':' -> colons++;
                }
            }
        }

        return (braces >= 0 && brackets >= 0) && (colons > 0 || quotes > 0) && (braces > 0 || brackets > 0);
    }

    private boolean looksLikeKeyValue(String text) {
        int equalsCount = 0;
        int commaCount = 0;
        boolean hasParenOrBrace = false;

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '=' -> {
                    if (i + 1 < text.length() && text.charAt(i + 1) != '=') {
                        if (i > 0 && text.charAt(i - 1) != '!' && text.charAt(i - 1) != '<' && text.charAt(i - 1) != '>') {
                            equalsCount++;
                        }
                    }
                }
                case ',' -> commaCount++;
                case '(', ')', '{', '}' -> hasParenOrBrace = true;
            }
        }

        return equalsCount > 0 && (commaCount > 0 || hasParenOrBrace);
    }

    private String format(String text, String type) {
        TextFormatter formatter = FORMATTERS.get(type);
        if (formatter == null) {
            formatter = FORMATTERS.get("json");
        }

        try {
            return formatter.format(text);
        } catch (Exception e) {
            return text;
        }
    }

    @Override
    public void dispose() {
        if (copyFeedbackTimer != null && copyFeedbackTimer.isRunning()) {
            copyFeedbackTimer.stop();
        }
        super.dispose();
    }
}