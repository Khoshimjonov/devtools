package uz.khoshimjonov.devtools.ui;

import com.github.kwhat.jnativehook.keyboard.NativeKeyEvent;
import uz.khoshimjonov.devtools.DevToolsApp;
import uz.khoshimjonov.devtools.config.AppConfig;
import uz.khoshimjonov.devtools.config.AutoStartManager;
import uz.khoshimjonov.devtools.i18n.Messages;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;

public class SettingsDialog extends JDialog {

    private JComboBox<LanguageItem> languageCombo;
    private JCheckBox autostartCheck;
    private JButton shortcutButton;
    private String currentShortcut;
    private boolean requireAlt;
    private boolean requireShift;
    private boolean requireCtrl;
    private int nativeKeyCode;
    private boolean recordingShortcut = false;

    public SettingsDialog(Frame owner) {
        super(owner, Messages.get("settings.title"), true);
        setSize(380, 260);
        setLocationRelativeTo(null);
        setResizable(false);

        AppConfig config = DevToolsApp.getInstance().getConfig();
        currentShortcut = config.getFormatShortcut();
        requireAlt = config.isRequireAlt();
        requireShift = config.isRequireShift();
        requireCtrl = config.isRequireCtrl();
        nativeKeyCode = config.getNativeKeyCode();

        JPanel mainPanel = new JPanel(new BorderLayout());
        mainPanel.setBackground(new Color(30, 30, 34));
        mainPanel.setBorder(new EmptyBorder(20, 24, 20, 24));

        JPanel contentPanel = createContentPanel(config);
        mainPanel.add(contentPanel, BorderLayout.CENTER);

        JPanel buttonPanel = createButtonPanel();
        mainPanel.add(buttonPanel, BorderLayout.SOUTH);

        setContentPane(mainPanel);
    }

    private JPanel createContentPanel(AppConfig config) {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);

        panel.add(createRow(Messages.get("settings.language"), createLanguageCombo(config)));
        panel.add(Box.createVerticalStrut(14));
        panel.add(createRow(Messages.get("settings.autostart"), createAutostartCheck(config)));
        panel.add(Box.createVerticalStrut(14));
        panel.add(createRow(Messages.get("settings.shortcut.format"), createShortcutButton()));

        return panel;
    }

    private JPanel createRow(String labelText, JComponent component) {
        JPanel row = new JPanel(new BorderLayout(12, 0));
        row.setOpaque(false);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));

        JLabel label = new JLabel(labelText);
        label.setForeground(new Color(210, 210, 215));
        label.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        row.add(label, BorderLayout.WEST);

        row.add(component, BorderLayout.EAST);

        return row;
    }

    private JComboBox<LanguageItem> createLanguageCombo(AppConfig config) {
        LanguageItem[] languages = {
                new LanguageItem("en", "English"),
                new LanguageItem("uz", "O'zbekcha"),
                new LanguageItem("ru", "Russian")
        };

        languageCombo = new JComboBox<>(languages);
        languageCombo.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        languageCombo.setPreferredSize(new Dimension(130, 30));

        for (int i = 0; i < languages.length; i++) {
            if (languages[i].code.equals(config.getLanguage())) {
                languageCombo.setSelectedIndex(i);
                break;
            }
        }

        return languageCombo;
    }

    private JCheckBox createAutostartCheck(AppConfig config) {
        autostartCheck = new JCheckBox();
        autostartCheck.setSelected(config.isAutostart());
        autostartCheck.setOpaque(false);

        if (AutoStartManager.isRunningFromIDE()) {
            autostartCheck.setEnabled(false);
            autostartCheck.setToolTipText("Autostart is only available in packaged application");
        } else if (!AutoStartManager.isSupported()) {
            autostartCheck.setEnabled(false);
            autostartCheck.setToolTipText("Autostart is not supported on this system");
        }

        return autostartCheck;
    }

    private JButton createShortcutButton() {
        shortcutButton = new JButton(currentShortcut);
        shortcutButton.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        shortcutButton.setPreferredSize(new Dimension(130, 30));
        shortcutButton.setFocusable(true);

        shortcutButton.addActionListener(e -> {
            recordingShortcut = true;
            shortcutButton.setText(Messages.get("shortcut.press"));
            shortcutButton.requestFocusInWindow();
        });

        shortcutButton.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (!recordingShortcut) return;

                int keyCode = e.getKeyCode();

                if (keyCode == KeyEvent.VK_ESCAPE) {
                    recordingShortcut = false;
                    shortcutButton.setText(currentShortcut);
                    return;
                }

                if (keyCode == KeyEvent.VK_SHIFT || keyCode == KeyEvent.VK_CONTROL ||
                        keyCode == KeyEvent.VK_ALT || keyCode == KeyEvent.VK_META) {
                    return;
                }

                StringBuilder sb = new StringBuilder();
                requireCtrl = e.isControlDown();
                requireAlt = e.isAltDown();
                requireShift = e.isShiftDown();

                if (requireCtrl) sb.append("Ctrl+");
                if (requireAlt) sb.append("Alt+");
                if (requireShift) sb.append("Shift+");
                sb.append(KeyEvent.getKeyText(keyCode));

                currentShortcut = sb.toString();
                nativeKeyCode = convertToNativeKeyCode(keyCode);

                shortcutButton.setText(currentShortcut);
                recordingShortcut = false;
            }
        });

        return shortcutButton;
    }

    private int convertToNativeKeyCode(int awtKeyCode) {
        return switch (awtKeyCode) {
            case KeyEvent.VK_A -> NativeKeyEvent.VC_A;
            case KeyEvent.VK_B -> NativeKeyEvent.VC_B;
            case KeyEvent.VK_C -> NativeKeyEvent.VC_C;
            case KeyEvent.VK_D -> NativeKeyEvent.VC_D;
            case KeyEvent.VK_E -> NativeKeyEvent.VC_E;
            case KeyEvent.VK_F -> NativeKeyEvent.VC_F;
            case KeyEvent.VK_G -> NativeKeyEvent.VC_G;
            case KeyEvent.VK_H -> NativeKeyEvent.VC_H;
            case KeyEvent.VK_I -> NativeKeyEvent.VC_I;
            case KeyEvent.VK_J -> NativeKeyEvent.VC_J;
            case KeyEvent.VK_K -> NativeKeyEvent.VC_K;
            case KeyEvent.VK_L -> NativeKeyEvent.VC_L;
            case KeyEvent.VK_M -> NativeKeyEvent.VC_M;
            case KeyEvent.VK_N -> NativeKeyEvent.VC_N;
            case KeyEvent.VK_O -> NativeKeyEvent.VC_O;
            case KeyEvent.VK_P -> NativeKeyEvent.VC_P;
            case KeyEvent.VK_Q -> NativeKeyEvent.VC_Q;
            case KeyEvent.VK_R -> NativeKeyEvent.VC_R;
            case KeyEvent.VK_S -> NativeKeyEvent.VC_S;
            case KeyEvent.VK_T -> NativeKeyEvent.VC_T;
            case KeyEvent.VK_U -> NativeKeyEvent.VC_U;
            case KeyEvent.VK_V -> NativeKeyEvent.VC_V;
            case KeyEvent.VK_W -> NativeKeyEvent.VC_W;
            case KeyEvent.VK_X -> NativeKeyEvent.VC_X;
            case KeyEvent.VK_Y -> NativeKeyEvent.VC_Y;
            case KeyEvent.VK_Z -> NativeKeyEvent.VC_Z;
            case KeyEvent.VK_0 -> NativeKeyEvent.VC_0;
            case KeyEvent.VK_1 -> NativeKeyEvent.VC_1;
            case KeyEvent.VK_2 -> NativeKeyEvent.VC_2;
            case KeyEvent.VK_3 -> NativeKeyEvent.VC_3;
            case KeyEvent.VK_4 -> NativeKeyEvent.VC_4;
            case KeyEvent.VK_5 -> NativeKeyEvent.VC_5;
            case KeyEvent.VK_6 -> NativeKeyEvent.VC_6;
            case KeyEvent.VK_7 -> NativeKeyEvent.VC_7;
            case KeyEvent.VK_8 -> NativeKeyEvent.VC_8;
            case KeyEvent.VK_9 -> NativeKeyEvent.VC_9;
            case KeyEvent.VK_F1 -> NativeKeyEvent.VC_F1;
            case KeyEvent.VK_F2 -> NativeKeyEvent.VC_F2;
            case KeyEvent.VK_F3 -> NativeKeyEvent.VC_F3;
            case KeyEvent.VK_F4 -> NativeKeyEvent.VC_F4;
            case KeyEvent.VK_F5 -> NativeKeyEvent.VC_F5;
            case KeyEvent.VK_F6 -> NativeKeyEvent.VC_F6;
            case KeyEvent.VK_F7 -> NativeKeyEvent.VC_F7;
            case KeyEvent.VK_F8 -> NativeKeyEvent.VC_F8;
            case KeyEvent.VK_F9 -> NativeKeyEvent.VC_F9;
            case KeyEvent.VK_F10 -> NativeKeyEvent.VC_F10;
            case KeyEvent.VK_F11 -> NativeKeyEvent.VC_F11;
            case KeyEvent.VK_F12 -> NativeKeyEvent.VC_F12;
            default -> NativeKeyEvent.VC_F;
        };
    }

    private JPanel createButtonPanel() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        panel.setOpaque(false);
        panel.setBorder(new EmptyBorder(16, 0, 0, 0));

        JButton cancelBtn = new JButton(Messages.get("settings.cancel"));
        cancelBtn.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        cancelBtn.setPreferredSize(new Dimension(80, 32));
        cancelBtn.addActionListener(e -> dispose());
        panel.add(cancelBtn);

        JButton saveBtn = new JButton(Messages.get("settings.save"));
        saveBtn.setFont(new Font("Segoe UI", Font.BOLD, 12));
        saveBtn.setPreferredSize(new Dimension(80, 32));
        saveBtn.setBackground(new Color(99, 102, 241));
        saveBtn.setForeground(Color.WHITE);
        saveBtn.addActionListener(e -> saveSettings());
        panel.add(saveBtn);

        return panel;
    }

    private void saveSettings() {
        AppConfig config = DevToolsApp.getInstance().getConfig();

        LanguageItem selectedLang = (LanguageItem) languageCombo.getSelectedItem();
        if (selectedLang != null) {
            config.setLanguage(selectedLang.code);
        }
        config.setAutostart(autostartCheck.isSelected());
        config.setFormatShortcut(currentShortcut);
        config.setRequireAlt(requireAlt);
        config.setRequireShift(requireShift);
        config.setRequireCtrl(requireCtrl);
        config.setNativeKeyCode(nativeKeyCode);

        config.save();
        DevToolsApp.getInstance().restart();
        dispose();
    }

    private static class LanguageItem {
        final String code;
        final String name;

        LanguageItem(String code, String name) {
            this.code = code;
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }
}