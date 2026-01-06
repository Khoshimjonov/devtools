package uz.khoshimjonov.devtools.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class AppConfig {

    private static final String CONFIG_DIR = System.getProperty("user.home") + File.separator + ".devtools";
    private static final String CONFIG_FILE = CONFIG_DIR + File.separator + "config.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private String language = "en";
    private boolean autostart = false;
    private String formatShortcut = "Alt+Shift+F";
    private boolean requireAlt = true;
    private boolean requireShift = true;
    private boolean requireCtrl = false;
    private int nativeKeyCode = 33;

    public static AppConfig load() {
        try {
            Path configPath = Paths.get(CONFIG_FILE);
            if (Files.exists(configPath)) {
                String json = Files.readString(configPath, StandardCharsets.UTF_8);
                return GSON.fromJson(json, AppConfig.class);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return new AppConfig();
    }

    public void save() {
        try {
            Path configDir = Paths.get(CONFIG_DIR);
            if (!Files.exists(configDir)) {
                Files.createDirectories(configDir);
            }
            String json = GSON.toJson(this);
            Files.writeString(Paths.get(CONFIG_FILE), json, StandardCharsets.UTF_8);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    public boolean isAutostart() {
        return autostart;
    }

    public void setAutostart(boolean autostart) {
        this.autostart = autostart;
        updateAutostart();
    }

    public String getFormatShortcut() {
        return formatShortcut;
    }

    public void setFormatShortcut(String formatShortcut) {
        this.formatShortcut = formatShortcut;
    }

    public boolean isRequireAlt() {
        return requireAlt;
    }

    public void setRequireAlt(boolean requireAlt) {
        this.requireAlt = requireAlt;
    }

    public boolean isRequireShift() {
        return requireShift;
    }

    public void setRequireShift(boolean requireShift) {
        this.requireShift = requireShift;
    }

    public boolean isRequireCtrl() {
        return requireCtrl;
    }

    public void setRequireCtrl(boolean requireCtrl) {
        this.requireCtrl = requireCtrl;
    }

    public int getNativeKeyCode() {
        return nativeKeyCode;
    }

    public void setNativeKeyCode(int nativeKeyCode) {
        this.nativeKeyCode = nativeKeyCode;
    }

    private void updateAutostart() {
        String os = System.getProperty("os.name").toLowerCase();
        try {
            if (os.contains("win")) {
                String jarPath = new File(AppConfig.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getPath();
                String command = autostart
                        ? "reg add HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run /v DevTools /t REG_SZ /d \"javaw -jar \\\"" + jarPath + "\\\"\" /f"
                        : "reg delete HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run /v DevTools /f";
                Runtime.getRuntime().exec(command);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}