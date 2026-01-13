package uz.khoshimjonov.devtools.config;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class AutoStartManager {

    private static final String APP_NAME = "DevTools";
    private static final String APP_ID = "devtools";

    private static final String WINDOWS_REG_PATH = "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run";
    private static final String WINDOWS_EXE_NAME = "DevTools.exe";

    private static final String LINUX_AUTOSTART_DIR = System.getProperty("user.home") + "/.config/autostart";
    private static final String LINUX_DESKTOP_FILE = LINUX_AUTOSTART_DIR + "/" + APP_ID + ".desktop";

    private static final String MAC_LAUNCH_AGENTS_DIR = System.getProperty("user.home") + "/Library/LaunchAgents";
    private static final String MAC_PLIST_FILE = MAC_LAUNCH_AGENTS_DIR + "/com." + APP_ID + ".plist";

    private static final OS CURRENT_OS = detectOS();

    private enum OS {
        WINDOWS, LINUX, MAC, UNKNOWN
    }

    private static OS detectOS() {
        String os = System.getProperty("os.name").toLowerCase();
        if (os.contains("win")) return OS.WINDOWS;
        if (os.contains("mac") || os.contains("darwin")) return OS.MAC;
        if (os.contains("nix") || os.contains("nux") || os.contains("aix")) return OS.LINUX;
        return OS.UNKNOWN;
    }

    public static boolean isSupported() {
        if (CURRENT_OS == OS.UNKNOWN) {
            return false;
        }
        return getExecutablePath() != null;
    }

    public static boolean isRunningFromIDE() {
        String classPath = System.getProperty("java.class.path", "");

        if (classPath.contains("idea_rt.jar") ||
                classPath.contains("intellij") ||
                classPath.contains("eclipse") ||
                classPath.contains("netbeans")) {
            return true;
        }

        if (!classPath.contains(".jar") || classPath.contains(".m2" + File.separator + "repository")) {
            String appPath = System.getProperty("jpackage.app-path");
            if (appPath == null || appPath.isEmpty()) {
                return true;
            }
        }

        return false;
    }

    public static boolean isEnabled() {
        return switch (CURRENT_OS) {
            case WINDOWS -> isEnabledWindows();
            case LINUX -> isEnabledLinux();
            case MAC -> isEnabledMac();
            default -> false;
        };
    }

    public static boolean enable() {
        if (isRunningFromIDE()) {
            System.out.println("AutoStartManager: Cannot enable autostart when running from IDE");
            return false;
        }

        return switch (CURRENT_OS) {
            case WINDOWS -> enableWindows();
            case LINUX -> enableLinux();
            case MAC -> enableMac();
            default -> false;
        };
    }

    public static boolean disable() {
        return switch (CURRENT_OS) {
            case WINDOWS -> disableWindows();
            case LINUX -> disableLinux();
            case MAC -> disableMac();
            default -> false;
        };
    }

    private static String getExecutablePath() {
        return switch (CURRENT_OS) {
            case WINDOWS -> getRegistryValueWindows();
            case LINUX -> getExecutablePathLinux();
            case MAC -> getExecutablePathMac();
            default -> null;
        };
    }

    // ==================== WINDOWS ====================

    private static boolean isEnabledWindows() {
        try {
            Process process = new ProcessBuilder(
                    "reg", "query", WINDOWS_REG_PATH, "/v", APP_NAME
            ).redirectErrorStream(true).start();

            String output = readProcessOutput(process);
            int exitCode = process.waitFor();

            return exitCode == 0 && output.contains(APP_NAME);
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean enableWindows() {
        String regValue = getRegistryValueWindows();
        if (regValue == null) {
            System.err.println("AutoStartManager: Could not determine startup command");
            printDebugInfo();
            return false;
        }

        try {
            Process process = new ProcessBuilder(
                    "reg", "add", WINDOWS_REG_PATH,
                    "/v", APP_NAME,
                    "/t", "REG_SZ",
                    "/d", regValue,
                    "/f"
            ).redirectErrorStream(true).start();

            String output = readProcessOutput(process);
            int exitCode = process.waitFor();

            if (exitCode == 0) {
                System.out.println("AutoStartManager: Enabled with value: " + regValue);
                return true;
            } else {
                System.err.println("AutoStartManager: reg add failed with exit code " + exitCode);
                System.err.println("Output: " + output);
                return false;
            }
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    private static boolean disableWindows() {
        try {
            Process process = new ProcessBuilder(
                    "reg", "delete", WINDOWS_REG_PATH,
                    "/v", APP_NAME,
                    "/f"
            ).redirectErrorStream(true).start();

            readProcessOutput(process);
            process.waitFor();

            System.out.println("AutoStartManager: Disabled");
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    private static String getRegistryValueWindows() {
        String packaged = getPackagedExePathWindows();
        if (packaged != null) {
            return packaged;
        }
        return getJarCommandWindows();
    }

    private static String getPackagedExePathWindows() {
        String appPath = System.getProperty("jpackage.app-path");
        if (appPath != null && !appPath.isEmpty()) {
            Path path = Path.of(appPath);
            if (Files.exists(path)) {
                return path.toAbsolutePath().toString();
            }
        }

        String javaHome = System.getProperty("java.home");
        if (javaHome != null) {
            Path javaHomePath = Path.of(javaHome);
            Path appDir = javaHomePath.getParent();

            if (appDir != null) {
                Path exePath = appDir.resolve(WINDOWS_EXE_NAME);
                if (Files.exists(exePath)) {
                    return exePath.toAbsolutePath().toString();
                }
            }
        }

        String userDir = System.getProperty("user.dir");
        if (userDir != null) {
            Path exePath = Path.of(userDir).resolve(WINDOWS_EXE_NAME);
            if (Files.exists(exePath)) {
                return exePath.toAbsolutePath().toString();
            }

            Path parentDir = Path.of(userDir).getParent();
            if (parentDir != null) {
                exePath = parentDir.resolve(WINDOWS_EXE_NAME);
                if (Files.exists(exePath)) {
                    return exePath.toAbsolutePath().toString();
                }
            }
        }

        return null;
    }

    private static String getJarCommandWindows() {
        try {
            String javaHome = System.getProperty("java.home");
            if (javaHome == null) return null;

            Path javawPath = Path.of(javaHome, "bin", "javaw.exe");
            if (!Files.exists(javawPath)) {
                javawPath = Path.of(javaHome, "bin", "java.exe");
                if (!Files.exists(javawPath)) {
                    return null;
                }
            }

            String jarPath = findApplicationJar();
            if (jarPath == null) {
                return null;
            }

            return "\"" + javawPath.toAbsolutePath() + "\" -jar \"" + jarPath + "\"";
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    private static String findApplicationJar() {
        String classPath = System.getProperty("java.class.path");
        if (classPath == null || classPath.isEmpty()) {
            return null;
        }

        String[] paths = classPath.split(File.pathSeparator);

        for (String path : paths) {
            String lower = path.toLowerCase();
            if (lower.endsWith(".jar")) {
                String fileName = new File(path).getName().toLowerCase();
                if (fileName.equals("devtools.jar") || fileName.startsWith("devtools-")) {
                    File jarFile = new File(path);
                    if (jarFile.exists() && jarFile.isFile()) {
                        return jarFile.getAbsolutePath();
                    }
                }
            }
        }

        String userDir = System.getProperty("user.dir");
        if (userDir != null) {
            Path targetJar = Path.of(userDir, "target", "DevTools.jar");
            if (Files.exists(targetJar)) {
                return targetJar.toAbsolutePath().toString();
            }

            try {
                Path targetDir = Path.of(userDir, "target");
                if (Files.exists(targetDir)) {
                    var jars = Files.list(targetDir)
                            .filter(p -> {
                                String name = p.getFileName().toString().toLowerCase();
                                return name.endsWith(".jar") &&
                                        name.contains("devtools") &&
                                        !name.contains("original");
                            })
                            .toList();

                    if (!jars.isEmpty()) {
                        return jars.get(0).toAbsolutePath().toString();
                    }
                }
            } catch (Exception ignored) {}
        }

        return null;
    }

    // ==================== LINUX ====================

    private static boolean isEnabledLinux() {
        return Files.exists(Path.of(LINUX_DESKTOP_FILE));
    }

    private static boolean enableLinux() {
        String execCommand = getExecutablePathLinux();
        if (execCommand == null) {
            System.err.println("AutoStartManager: Could not determine executable path");
            printDebugInfo();
            return false;
        }

        try {
            Path autostartDir = Path.of(LINUX_AUTOSTART_DIR);
            if (!Files.exists(autostartDir)) {
                Files.createDirectories(autostartDir);
            }

            String desktopEntry = "[Desktop Entry]\n" +
                    "Type=Application\n" +
                    "Name=" + APP_NAME + "\n" +
                    "Exec=" + execCommand + "\n" +
                    "Hidden=false\n" +
                    "NoDisplay=false\n" +
                    "X-GNOME-Autostart-enabled=true\n" +
                    "Comment=Developer Tools\n";

            Files.writeString(Path.of(LINUX_DESKTOP_FILE), desktopEntry, StandardCharsets.UTF_8);
            new File(LINUX_DESKTOP_FILE).setExecutable(true);

            System.out.println("AutoStartManager: Enabled with command: " + execCommand);
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    private static boolean disableLinux() {
        try {
            Path desktopFile = Path.of(LINUX_DESKTOP_FILE);
            if (Files.exists(desktopFile)) {
                Files.delete(desktopFile);
            }
            System.out.println("AutoStartManager: Disabled");
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    private static String getExecutablePathLinux() {
        String packaged = getPackagedAppPathLinux();
        if (packaged != null) {
            return packaged;
        }
        return getJarCommandUnix();
    }

    private static String getPackagedAppPathLinux() {
        String appPath = System.getProperty("jpackage.app-path");
        if (appPath != null && Files.exists(Path.of(appPath))) {
            return appPath;
        }

        String javaHome = System.getProperty("java.home");
        if (javaHome != null) {
            Path javaHomePath = Path.of(javaHome);
            Path appDir = javaHomePath.getParent();

            if (appDir != null) {
                Path binPath = appDir.resolve("bin").resolve(APP_NAME);
                if (Files.exists(binPath)) {
                    return binPath.toAbsolutePath().toString();
                }

                Path directPath = appDir.resolve(APP_NAME);
                if (Files.exists(directPath)) {
                    return directPath.toAbsolutePath().toString();
                }
            }
        }

        return null;
    }

    // ==================== MAC ====================

    private static boolean isEnabledMac() {
        return Files.exists(Path.of(MAC_PLIST_FILE));
    }

    private static boolean enableMac() {
        String execPath = getExecutablePathMac();
        if (execPath == null) {
            System.err.println("AutoStartManager: Could not determine executable path");
            printDebugInfo();
            return false;
        }

        try {
            Path launchAgentsDir = Path.of(MAC_LAUNCH_AGENTS_DIR);
            if (!Files.exists(launchAgentsDir)) {
                Files.createDirectories(launchAgentsDir);
            }

            String plistContent = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<!DOCTYPE plist PUBLIC \"-//Apple//DTD PLIST 1.0//EN\" \"http://www.apple.com/DTDs/PropertyList-1.0.dtd\">\n" +
                    "<plist version=\"1.0\">\n" +
                    "<dict>\n" +
                    "    <key>Label</key>\n" +
                    "    <string>com." + APP_ID + "</string>\n" +
                    "    <key>ProgramArguments</key>\n" +
                    "    <array>\n" +
                    "        <string>" + escapeXml(execPath) + "</string>\n" +
                    "    </array>\n" +
                    "    <key>RunAtLoad</key>\n" +
                    "    <true/>\n" +
                    "</dict>\n" +
                    "</plist>\n";

            Files.writeString(Path.of(MAC_PLIST_FILE), plistContent, StandardCharsets.UTF_8);

            new ProcessBuilder("launchctl", "load", MAC_PLIST_FILE).start().waitFor();

            System.out.println("AutoStartManager: Enabled with path: " + execPath);
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    private static boolean disableMac() {
        try {
            Path plistFile = Path.of(MAC_PLIST_FILE);
            if (Files.exists(plistFile)) {
                new ProcessBuilder("launchctl", "unload", MAC_PLIST_FILE).start().waitFor();
                Files.delete(plistFile);
            }
            System.out.println("AutoStartManager: Disabled");
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    private static String getExecutablePathMac() {
        String packaged = getPackagedAppPathMac();
        if (packaged != null) {
            return packaged;
        }
        return getJarCommandUnix();
    }

    private static String getPackagedAppPathMac() {
        String appPath = System.getProperty("jpackage.app-path");
        if (appPath != null && Files.exists(Path.of(appPath))) {
            return appPath;
        }

        String javaHome = System.getProperty("java.home");
        if (javaHome != null) {
            Path current = Path.of(javaHome);
            while (current != null) {
                String name = current.getFileName() != null ? current.getFileName().toString() : "";
                if (name.endsWith(".app")) {
                    Path macOsExec = current.resolve("Contents").resolve("MacOS").resolve(APP_NAME);
                    if (Files.exists(macOsExec)) {
                        return macOsExec.toAbsolutePath().toString();
                    }
                }
                current = current.getParent();
            }
        }

        return null;
    }

    // ==================== COMMON UNIX ====================

    private static String getJarCommandUnix() {
        try {
            String javaHome = System.getProperty("java.home");
            if (javaHome == null) return null;

            Path javaPath = Path.of(javaHome, "bin", "java");
            if (!Files.exists(javaPath)) {
                return null;
            }

            String jarPath = findApplicationJar();
            if (jarPath == null) {
                return null;
            }

            return "\"" + javaPath.toAbsolutePath() + "\" -jar \"" + jarPath + "\"";
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    // ==================== UTILITIES ====================

    private static String readProcessOutput(Process process) {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream()))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append("\n");
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private static String escapeXml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    public static void printDebugInfo() {
        System.out.println("=== AutoStartManager Debug Info ===");
        System.out.println("OS: " + CURRENT_OS);
        System.out.println("Running from IDE: " + isRunningFromIDE());
        System.out.println("Autostart supported: " + isSupported());
        System.out.println("java.home: " + System.getProperty("java.home"));
        System.out.println("java.class.path: " + System.getProperty("java.class.path"));
        System.out.println("jpackage.app-path: " + System.getProperty("jpackage.app-path"));
        System.out.println("user.dir: " + System.getProperty("user.dir"));
        System.out.println("Application JAR: " + findApplicationJar());
        System.out.println("Currently enabled: " + isEnabled());

        switch (CURRENT_OS) {
            case WINDOWS -> {
                System.out.println("Packaged exe: " + getPackagedExePathWindows());
                System.out.println("Registry value: " + getRegistryValueWindows());
            }
            case LINUX -> {
                System.out.println("Packaged app: " + getPackagedAppPathLinux());
                System.out.println("Exec command: " + getExecutablePathLinux());
            }
            case MAC -> {
                System.out.println("Packaged app: " + getPackagedAppPathMac());
                System.out.println("Exec command: " + getExecutablePathMac());
            }
            default -> System.out.println("Unsupported OS");
        }

        System.out.println("===================================");
    }
}