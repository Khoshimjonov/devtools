package uz.khoshimjonov.devtools;

import uz.khoshimjonov.devtools.config.AppConfig;
import uz.khoshimjonov.devtools.hotkey.GlobalHotkeyManager;
import uz.khoshimjonov.devtools.i18n.Messages;
import uz.khoshimjonov.devtools.ui.TrayManager;
import com.formdev.flatlaf.FlatDarkLaf;

import javax.swing.*;
import java.awt.*;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DevToolsApp {

    private static final Logger LOGGER = Logger.getLogger(DevToolsApp.class.getName());
    private static DevToolsApp instance;
    private AppConfig config;
    private TrayManager trayManager;
    private GlobalHotkeyManager hotkeyManager;

    public static void main(String[] args) {
        System.setProperty("file.encoding", "UTF-8");

        try {
            FlatDarkLaf.setup();
            UIManager.put("Button.arc", 8);
            UIManager.put("Component.arc", 8);
            UIManager.put("TextComponent.arc", 8);
            UIManager.put("ScrollBar.width", 10);
            UIManager.put("ScrollBar.thumbArc", 8);
            UIManager.put("ScrollBar.thumbInsets", new Insets(2, 2, 2, 2));
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Failed to set look and feel", e);
        }

        SwingUtilities.invokeLater(() -> {
            instance = new DevToolsApp();
            instance.start();
        });
    }

    public static DevToolsApp getInstance() {
        return instance;
    }

    public void start() {
        config = AppConfig.load();
        Messages.setLocale(config.getLanguage());

        trayManager = new TrayManager();
        trayManager.init();

        hotkeyManager = new GlobalHotkeyManager();
        hotkeyManager.start();
    }

    public void restart() {
        Messages.setLocale(config.getLanguage());

        if (trayManager != null) {
            trayManager.rebuild();
        }

        if (hotkeyManager != null) {
            hotkeyManager.stop();
        }
        hotkeyManager = new GlobalHotkeyManager();
        hotkeyManager.start();
    }

    public void shutdown() {
        if (hotkeyManager != null) {
            hotkeyManager.stop();
        }
        System.exit(0);
    }

    public AppConfig getConfig() {
        return config;
    }

    public TrayManager getTrayManager() {
        return trayManager;
    }
}