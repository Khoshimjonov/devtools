package uz.khoshimjonov.devtools.port;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PortManager {

    private static final Set<String> SYSTEM_PROCESSES = Set.of(
            "system", "svchost", "services", "lsass", "csrss",
            "wininit", "winlogon", "spoolsv", "searchindexer",
            "msdtc", "dllhost", "taskhostw", "sihost",
            "powertoys", "msedge", "chrome", "firefox", "opera", "brave",
            "onedrive", "dropbox", "spotify", "discord", "slack", "teams",
            "explorer", "dwm", "fontdrvhost", "conhost", "runtimebroker",
            "shellexperiencehost", "searchui", "cortana", "settingsynchost",
            "smartscreen", "securityhealthservice", "audiodg", "ctfmon",
            "vmware", "vmnat", "vmnetdhcp", "virtualbox", "vboxsvc",
            "nvidia", "amd", "intel", "realtek", "nahimicservice",
            "lghub", "logitech", "razer", "corsair", "steelseries",
            "mysqld", "mysql", "postgres", "postgresql", "pgadmin",
            "idea64", "idea", "pycharm64", "pycharm", "webstorm64", "webstorm",
            "goland64", "goland", "rider64", "rider", "clion64", "clion",
            "datagrip64", "datagrip", "phpstorm64", "phpstorm", "rubymine64", "rubymine",
            "studio64", "androidstudio"
    );

    private static final Set<String> IDE_INTERNAL_PATTERNS = Set.of(
            "org.jetbrains.idea.maven.server",
            "org.jetbrains.plugins",
            "org.jetbrains.jps",
            "org.jetbrains.kotlin.daemon",
            "com.intellij",
            "org.gradle.launcher.daemon",
            "org.gradle.wrapper",
            "kotlin-compiler-embeddable",
            "gradle-launcher"
    );

    private static final Set<String> DEVELOPER_KEYWORDS = Set.of(
            "java", "javaw", "node", "nodejs", "python", "python3",
            "ruby", "php", "dotnet", "go", "cargo", "rustc",
            "gradle", "mvn", "maven", "npm", "yarn", "pnpm",
            "tomcat", "jetty", "undertow", "netty", "spring",
            "nginx", "apache", "httpd",
            "redis", "elasticsearch", "kibana", "rabbitmq", "kafka",
            "docker", "podman", "kubectl"
    );

    public record PortInfo(
            int port,
            String processName,
            long pid,
            String executablePath,
            String commandLine,
            String windowTitle,
            String description
    ) {
        public String getDisplayName() {
            if (windowTitle != null && !windowTitle.isEmpty() && !windowTitle.equals("N/A")) {
                return windowTitle;
            }
            if (description != null && !description.isEmpty() && !description.equals("N/A")) {
                return description;
            }
            return processName;
        }

        public String getMainClass() {
            if (commandLine == null || commandLine.isEmpty() || commandLine.equals("N/A")) {
                return null;
            }

            Pattern springNamePattern = Pattern.compile("-Dspring\\.application\\.name=([^\\s]+)");
            Matcher springNameMatcher = springNamePattern.matcher(commandLine);
            if (springNameMatcher.find()) {
                return springNameMatcher.group(1);
            }

            Pattern jarPattern = Pattern.compile("-jar\\s+(?:\"([^\"]+)\"|'([^']+)'|([^\\s]+\\.jar))");
            Matcher jarMatcher = jarPattern.matcher(commandLine);
            if (jarMatcher.find()) {
                String jarPath = jarMatcher.group(1);
                if (jarPath == null) jarPath = jarMatcher.group(2);
                if (jarPath == null) jarPath = jarMatcher.group(3);

                if (jarPath != null) {
                    int lastSep = Math.max(jarPath.lastIndexOf('/'), jarPath.lastIndexOf('\\'));
                    String jarName = lastSep >= 0 ? jarPath.substring(lastSep + 1) : jarPath;

                    if (jarName.toLowerCase().endsWith(".jar")) {
                        jarName = jarName.substring(0, jarName.length() - 4);
                    }

                    jarName = jarName.replaceAll("-\\d+\\.\\d+.*$", "");
                    jarName = jarName.replaceAll("-SNAPSHOT$", "");

                    return jarName;
                }
            }

            Pattern mainClassPattern = Pattern.compile("\\s([a-z][a-z0-9_]*(?:\\.[a-z][a-z0-9_]*)*\\.[A-Z][a-zA-Z0-9_]*)(?:\\s|$)");
            Matcher mainClassMatcher = mainClassPattern.matcher(commandLine);
            if (mainClassMatcher.find()) {
                return mainClassMatcher.group(1);
            }

            Pattern nodeScriptPattern = Pattern.compile("node(?:\\.exe)?\\s+(?:\"([^\"]+)\"|'([^']+)'|([^\\s]+\\.m?js))");
            Matcher nodeScriptMatcher = nodeScriptPattern.matcher(commandLine.toLowerCase());
            if (nodeScriptMatcher.find()) {
                String script = nodeScriptMatcher.group(1);
                if (script == null) script = nodeScriptMatcher.group(2);
                if (script == null) script = nodeScriptMatcher.group(3);

                if (script != null) {
                    int lastSep = Math.max(script.lastIndexOf('/'), script.lastIndexOf('\\'));
                    return lastSep >= 0 ? script.substring(lastSep + 1) : script;
                }
            }

            Pattern pythonScriptPattern = Pattern.compile("python[3]?(?:\\.exe)?\\s+(?:\"([^\"]+)\"|'([^']+)'|([^\\s]+\\.py))");
            Matcher pythonScriptMatcher = pythonScriptPattern.matcher(commandLine.toLowerCase());
            if (pythonScriptMatcher.find()) {
                String script = pythonScriptMatcher.group(1);
                if (script == null) script = pythonScriptMatcher.group(2);
                if (script == null) script = pythonScriptMatcher.group(3);

                if (script != null) {
                    int lastSep = Math.max(script.lastIndexOf('/'), script.lastIndexOf('\\'));
                    return lastSep >= 0 ? script.substring(lastSep + 1) : script;
                }
            }

            return null;
        }

        public boolean isDebugPort() {
            if (commandLine == null || commandLine.equals("N/A")) {
                return false;
            }

            Pattern jdwpPattern = Pattern.compile("-agentlib:jdwp=.*address=.*:(\\d+)");
            Matcher matcher = jdwpPattern.matcher(commandLine);
            if (matcher.find()) {
                try {
                    int debugPort = Integer.parseInt(matcher.group(1));
                    return this.port == debugPort || isNearDebugPort(debugPort);
                } catch (NumberFormatException e) {
                    return false;
                }
            }

            Pattern debugPattern = Pattern.compile("-Xdebug|-Xrunjdwp|-agentlib:jdwp");
            if (debugPattern.matcher(commandLine).find()) {
                return port >= 50000 && port <= 65535;
            }

            return false;
        }

        private boolean isNearDebugPort(int debugPort) {
            return Math.abs(this.port - debugPort) <= 10;
        }
    }

    public static List<PortInfo> getActivePorts() {
        String os = System.getProperty("os.name").toLowerCase();

        try {
            List<PortInfo> allPorts;
            if (os.contains("win")) {
                allPorts = getWindowsPorts();
            } else if (os.contains("mac")) {
                allPorts = getMacPorts();
            } else {
                allPorts = getLinuxPorts();
            }

            Set<Long> seenPids = new HashSet<>();
            Map<Integer, PortInfo> uniquePorts = new LinkedHashMap<>();

            for (PortInfo port : allPorts) {
                if (!isDeveloperProcess(port)) {
                    continue;
                }

                if (port.isDebugPort()) {
                    continue;
                }

                if (uniquePorts.containsKey(port.port())) {
                    continue;
                }

                if (seenPids.contains(port.pid())) {
                    continue;
                }

                seenPids.add(port.pid());
                uniquePorts.put(port.port(), port);
            }

            return uniquePorts.values().stream()
                    .sorted(Comparator.comparingInt(PortInfo::port))
                    .toList();
        } catch (Exception e) {
            e.printStackTrace();
            return Collections.emptyList();
        }
    }

    private static boolean isDeveloperProcess(PortInfo portInfo) {
        String processLower = portInfo.processName().toLowerCase().replace(".exe", "");
        String cmdLower = portInfo.commandLine() != null ? portInfo.commandLine().toLowerCase() : "";

        for (String systemProcess : SYSTEM_PROCESSES) {
            if (processLower.equals(systemProcess) || processLower.startsWith(systemProcess + ".")) {
                return false;
            }
        }

        for (String idePattern : IDE_INTERNAL_PATTERNS) {
            if (cmdLower.contains(idePattern.toLowerCase())) {
                return false;
            }
        }

        for (String devKeyword : DEVELOPER_KEYWORDS) {
            if (processLower.equals(devKeyword) || processLower.equals(devKeyword + ".exe")) {
                return true;
            }
            if (cmdLower.contains(devKeyword)) {
                if (cmdLower.contains("-jar") ||
                        cmdLower.contains("spring") ||
                        cmdLower.contains("boot") ||
                        cmdLower.contains("application")) {
                    return true;
                }
            }
        }

        int port = portInfo.port();
        if ((port >= 3000 && port <= 3999) ||
                (port >= 4000 && port <= 4999) ||
                (port >= 5000 && port <= 5999) ||
                (port >= 8000 && port <= 9999)) {

            for (String systemProcess : SYSTEM_PROCESSES) {
                if (processLower.contains(systemProcess)) {
                    return false;
                }
            }

            for (String idePattern : IDE_INTERNAL_PATTERNS) {
                if (cmdLower.contains(idePattern.toLowerCase())) {
                    return false;
                }
            }

            return true;
        }

        return false;
    }

    private static List<PortInfo> getWindowsPorts() throws Exception {
        Map<Long, String> processNames = new HashMap<>();
        Map<Long, String> executablePaths = new HashMap<>();
        Map<Long, String> commandLines = new HashMap<>();
        Map<Long, String> windowTitles = new HashMap<>();
        Map<Long, String> descriptions = new HashMap<>();

        getWindowsProcessInfo(processNames, executablePaths, commandLines, descriptions);
        getWindowsWindowTitles(windowTitles);

        List<PortInfo> ports = new ArrayList<>();
        Set<Integer> seenPorts = new HashSet<>();

        Process process = Runtime.getRuntime().exec("netstat -ano");
        BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));

        String line;
        Pattern pattern = Pattern.compile("\\s+TCP\\s+\\S+:(\\d+)\\s+\\S+\\s+LISTENING\\s+(\\d+)");

        while ((line = reader.readLine()) != null) {
            Matcher matcher = pattern.matcher(line);
            if (matcher.find()) {
                int port = Integer.parseInt(matcher.group(1));
                long pid = Long.parseLong(matcher.group(2));

                if (seenPorts.contains(port)) {
                    continue;
                }
                seenPorts.add(port);

                String name = processNames.getOrDefault(pid, "Unknown");
                String path = executablePaths.getOrDefault(pid, "N/A");
                String cmd = commandLines.getOrDefault(pid, "N/A");
                String title = windowTitles.getOrDefault(pid, "N/A");
                String desc = descriptions.getOrDefault(pid, "N/A");

                ports.add(new PortInfo(port, name, pid, path, cmd, title, desc));
            }
        }

        reader.close();
        process.waitFor();

        return ports;
    }

    private static void getWindowsProcessInfo(
            Map<Long, String> processNames,
            Map<Long, String> executablePaths,
            Map<Long, String> commandLines,
            Map<Long, String> descriptions
    ) {
        try {
            String[] cmd = {
                    "powershell",
                    "-NoProfile",
                    "-Command",
                    "Get-CimInstance Win32_Process | Select-Object ProcessId,Name,ExecutablePath,CommandLine,Description | ConvertTo-Csv -NoTypeInformation"
            };

            Process process = Runtime.getRuntime().exec(cmd);
            BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), "UTF-8"));

            String line;
            boolean firstLine = true;

            while ((line = reader.readLine()) != null) {
                if (firstLine) {
                    firstLine = false;
                    continue;
                }

                List<String> fields = parseCsvLine(line);
                if (fields.size() >= 5) {
                    try {
                        long pid = Long.parseLong(fields.get(0).trim());
                        String name = fields.get(1).trim();
                        String path = fields.get(2).trim();
                        String cmdLine = fields.get(3).trim();
                        String desc = fields.get(4).trim();

                        if (!name.isEmpty()) processNames.put(pid, name);
                        if (!path.isEmpty()) executablePaths.put(pid, path);
                        if (!cmdLine.isEmpty()) commandLines.put(pid, cmdLine);
                        if (!desc.isEmpty()) descriptions.put(pid, desc);
                    } catch (NumberFormatException ignored) {}
                }
            }

            reader.close();
            process.waitFor();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static void getWindowsWindowTitles(Map<Long, String> windowTitles) {
        try {
            String[] cmd = {
                    "powershell",
                    "-NoProfile",
                    "-Command",
                    "Get-Process | Where-Object {$_.MainWindowTitle -ne ''} | Select-Object Id,MainWindowTitle | ConvertTo-Csv -NoTypeInformation"
            };

            Process process = Runtime.getRuntime().exec(cmd);
            BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), "UTF-8"));

            String line;
            boolean firstLine = true;

            while ((line = reader.readLine()) != null) {
                if (firstLine) {
                    firstLine = false;
                    continue;
                }

                List<String> fields = parseCsvLine(line);
                if (fields.size() >= 2) {
                    try {
                        long pid = Long.parseLong(fields.get(0).trim());
                        String title = fields.get(1).trim();
                        if (!title.isEmpty()) {
                            windowTitles.put(pid, title);
                        }
                    } catch (NumberFormatException ignored) {}
                }
            }

            reader.close();
            process.waitFor();
        } catch (Exception ignored) {}
    }

    private static List<String> parseCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);

            if (c == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == ',' && !inQuotes) {
                fields.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }

        fields.add(current.toString());
        return fields;
    }

    private static List<PortInfo> getMacPorts() throws Exception {
        List<PortInfo> ports = new ArrayList<>();
        Map<Long, ProcessDetails> processDetails = getUnixProcessDetails();
        Set<Integer> seenPorts = new HashSet<>();

        Process process = Runtime.getRuntime().exec(new String[]{"lsof", "-i", "-P", "-n"});
        BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));

        String line;
        Pattern pattern = Pattern.compile("(\\S+)\\s+(\\d+)\\s+.*:(\\d+)\\s+\\(LISTEN\\)");

        while ((line = reader.readLine()) != null) {
            Matcher matcher = pattern.matcher(line);
            if (matcher.find()) {
                String name = matcher.group(1);
                long pid = Long.parseLong(matcher.group(2));
                int port = Integer.parseInt(matcher.group(3));

                if (seenPorts.contains(port)) {
                    continue;
                }
                seenPorts.add(port);

                ProcessDetails details = processDetails.getOrDefault(pid, new ProcessDetails(name, "N/A", "N/A"));

                ports.add(new PortInfo(port, name, pid, details.path, details.command, "N/A", "N/A"));
            }
        }

        reader.close();
        process.waitFor();

        return ports;
    }

    private static List<PortInfo> getLinuxPorts() throws Exception {
        List<PortInfo> ports = new ArrayList<>();
        Map<Long, ProcessDetails> processDetails = getUnixProcessDetails();
        Set<Integer> seenPorts = new HashSet<>();

        Process process = Runtime.getRuntime().exec(new String[]{"ss", "-tlnp"});
        BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));

        String line;
        Pattern portPattern = Pattern.compile(":([\\d]+)\\s");
        Pattern pidPattern = Pattern.compile("pid=(\\d+)");
        Pattern namePattern = Pattern.compile("\"([^\"]+)\"");

        while ((line = reader.readLine()) != null) {
            if (!line.contains("LISTEN")) continue;

            Matcher portMatcher = portPattern.matcher(line);
            Matcher pidMatcher = pidPattern.matcher(line);
            Matcher nameMatcher = namePattern.matcher(line);

            if (portMatcher.find() && pidMatcher.find()) {
                int port = Integer.parseInt(portMatcher.group(1));
                long pid = Long.parseLong(pidMatcher.group(1));
                String name = nameMatcher.find() ? nameMatcher.group(1) : "Unknown";

                if (seenPorts.contains(port)) {
                    continue;
                }
                seenPorts.add(port);

                ProcessDetails details = processDetails.getOrDefault(pid, new ProcessDetails(name, "N/A", "N/A"));

                ports.add(new PortInfo(port, name, pid, details.path, details.command, "N/A", "N/A"));
            }
        }

        reader.close();
        process.waitFor();

        return ports;
    }

    private static Map<Long, ProcessDetails> getUnixProcessDetails() {
        Map<Long, ProcessDetails> details = new HashMap<>();

        try {
            Process process = Runtime.getRuntime().exec(new String[]{"ps", "-eo", "pid,comm,args"});
            BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));

            reader.readLine();

            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                String[] parts = line.split("\\s+", 3);
                if (parts.length >= 2) {
                    try {
                        long pid = Long.parseLong(parts[0]);
                        String comm = parts[1];
                        String args = parts.length > 2 ? parts[2] : comm;
                        details.put(pid, new ProcessDetails(comm, comm, args));
                    } catch (NumberFormatException ignored) {}
                }
            }

            reader.close();
            process.waitFor();
        } catch (Exception ignored) {}

        return details;
    }

    private record ProcessDetails(String name, String path, String command) {}

    public static boolean killProcess(long pid) {
        String os = System.getProperty("os.name").toLowerCase();

        try {
            ProcessBuilder builder;
            if (os.contains("win")) {
                builder = new ProcessBuilder("taskkill", "/F", "/PID", String.valueOf(pid));
            } else {
                builder = new ProcessBuilder("kill", "-9", String.valueOf(pid));
            }

            Process process = builder.start();
            return process.waitFor() == 0;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    public static void openInExplorer(String path) {
        if (path == null || path.equals("N/A")) return;

        String os = System.getProperty("os.name").toLowerCase();
        try {
            if (os.contains("win")) {
                Runtime.getRuntime().exec(new String[]{"explorer", "/select,", path});
            } else if (os.contains("mac")) {
                Runtime.getRuntime().exec(new String[]{"open", "-R", path});
            } else {
                File file = new File(path);
                String dir = file.isDirectory() ? path : file.getParent();
                Runtime.getRuntime().exec(new String[]{"xdg-open", dir});
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}