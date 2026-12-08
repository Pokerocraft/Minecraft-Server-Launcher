package com.servermanager;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.regex.Pattern;

import javax.swing.JOptionPane;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

/**
 * This class acts as a data model for settings / JSON files
 */
public class ServerConfig {
    /** Bot Token for Discord Integration */
    private String token;
    /** ID of Discord Channel for Logs */
    private String logsChannelId;
    /** ID of Discord Channel for Status Updates */
    private String statusChannelId;
    /** ID of Discord Channel for Join Logs */
    private String joinLogsChannelId;
    /** Maximum RAM allocation for the server */
    private String maxRam;
    /** Minimum RAM allocation for the server */
    private String minRam;
    /** Filename of the main server executable, for Vanilla Minecraft, this is usually server.jar, though modern Forge, Neoforge, and Fabric tend to use batch or shell scripts rather than the jar file*/
    private String serverExecutableName;
    /** Location to where Java Executable is located, for example, for Minecraft Java Version 26.2, I set this path to be C:\\Program Files\\Eclipse Adoptium\\jdk-25.0.3.9-hotspot\\bin\\java.exe on my Windows Laptop*/
    private String javaPath;
    /** The Type of the Server, VANILLA is well, Vanilla Minecraft, the other options mentioned in the line are for mod loaders */
    private String serverType; // Likely Options would be VANILLA, FORGE, FABRIC, or NEOFORGE
    /**The name of the server's folder never seemingly configured as it takes the folder name by default*/
    private String serverFolderName;
    /** ID of Discord Channel for Chat Messages */
    private String chatChannelId;
    /** Essentially a way to see the version, and also */
    private String minecraftVersion;
    /** A display name for the discord bot I guess */
    private String displayName;

    /**
     * The type of Operating System the user is using
     */
    public enum OSType {
        WINDOWS, LINUX, UNKNOWN;

        public static OSType detect() {
            String os = System.getProperty("os.name").toLowerCase();
            if (os.contains("win")) return WINDOWS;
            if (os.contains("nix") || os.contains("nux")) return LINUX;
            return UNKNOWN;
        }
    }
    //Constructor required for GSON instantiation
    public ServerConfig() {}

    /**
     * Cross-platform utility to find the primary servers' directory.
     */
    public static File getServersFolder(){
        String userHome = System.getProperty("user.home");
        File serversDir = new File(userHome, "mc_servers");

        if (!serversDir.exists()) {
            serversDir.mkdirs();
            generateExampleTemplate(serversDir);
        } else {
            Path templateFolder = Paths.get(userHome, "mc_servers", "ExampleServerTemplate");
            if (Files.isDirectory(templateFolder)) {} else {generateExampleTemplate(serversDir); System.out.println("Created an Example Template");}
        }
        return serversDir;
    }

    /**
     * Generates an example template for you to add to your own server to make it work as intended.
     * @param mainDir A folder on your user.home file location, so in my case on Windows, it would be Users\pokerocraft, but for Linux, it should be your standard Home Directory
     */
    private static void generateExampleTemplate(File mainDir) {
        File exampleFolder = new File(mainDir, "ExampleServerTemplate");
        if (!exampleFolder.exists()){
            exampleFolder.mkdirs();
        }
        File templateJson = new File(exampleFolder, "launcher_config.json");
        ServerConfig templateData = new ServerConfig();
        templateData.setToken("REPLACE_WITH_YOUR_BOT_TOKEN");
        templateData.setLogsChannelId("REPLACE_WITH_YOUR_LOG_CHANNEL_ID");
        templateData.setStatusChannelId("REPLACE_WITH_YOUR_STATUS_CHANNEL_ID");
        templateData.setJoinLogsChannelId("REPLACE_WITH_YOUR_JOIN_LOG_CHANNEL_ID");
        templateData.setChatChannelId("REPLACE_WITH_YOUR_CHAR_CHANNEL_ID");
        templateData.setMinRam("4G");
        templateData.setMaxRam("6G");
        templateData.setJavaPath("REPLACE_WITH_YOUR_JAVA_BINARY_PATH");
        templateData.setServerExecutableName("server.jar");
        templateData.setServerType("VANILLA"); 

        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        try (FileWriter writer = new FileWriter(templateJson)) {
            gson.toJson(templateData, writer);
        } catch (IOException e) {
            System.err.println("Crud, I couldn't make the example template... " + e.getMessage());
        }
        JOptionPane.showMessageDialog(null, "An example server folder was generated with a launcher configuration file, if you decide to host a server, copy that file into your server, and you should be able to edit the rest inside of the program itself.");
    }

    /**
     * Loads launcher.config.json within your server config
     * @param serverFolder Location of the Server
     * @return Returns the Config to be used by {@link MinecraftServer} and also {@link DiscordBot} so you know the server name, and can likely open up a settings gui or the launcher_config json file to see stuff.
     * @throws IOException Probably if there's some issue regarding input or output.
     */
    public static ServerConfig loadFromFolder(File serverFolder) throws IOException {
        File configFile = new File(serverFolder, "launcher_config.json");
        if (!configFile.exists()){
            throw new IOException("Missing the launcher_config.json file in " + serverFolder + ".");
        }
        try (FileReader reader = new FileReader(configFile)) {
            Gson gson = new Gson();
            ServerConfig config = gson.fromJson(reader, ServerConfig.class);
            if (config == null) {
                config = new ServerConfig();
            }
            if (config.getMinecraftVersion() == null || config.getMinecraftVersion().isEmpty()) {
                String detected = detectMinecraftVersion(serverFolder);
                if (!detected.isEmpty()) {
                    config.setMinecraftVersion(detected);
                    config.saveToFolder(serverFolder);
                }
            }
            config.setServerFolderName(serverFolder.getName());
            return config;
        }
    }
    /**
     * Essentially a method to allow you to save current config to the launcher config file, mainly here for GUI settings integration.
     * @param serverFolder Location of the Server
     * @throws IOException Probably if there's some issue regarding input or output.
     */
    public void saveToFolder(File serverFolder) throws IOException {
        File configFile = new File(serverFolder, "launcher_config.json");
        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        try (FileWriter writer = new FileWriter(configFile)) {
            gson.toJson(this, writer);
        }
    }
    /**
     * Attempts to load the server config file, if it doesn't exist, then it just makes a default one instead
     */
    public static ServerConfig loadOrCreate(File serverFolder) throws IOException{
        File configFile = new File(serverFolder, "launcher_config.json");
        if (!configFile.exists()) {
            ServerConfig cfg = new ServerConfig();
            cfg.setServerFolderName(serverFolder.getName());
            cfg.setMinRam("4G");
            cfg.setMaxRam("6G");
            cfg.setJavaPath("java");
            cfg.setToken("");
            cfg.setLogsChannelId("REPLACE_WITH_LOG_CHANNEL_ID");
            cfg.setStatusChannelId("REPLACE_WITH_STATUS_CHANNEL_ID");
            cfg.setJoinLogsChannelId("REPLACE_WITH_JOIN_LOG_CHANNEL_ID");
            cfg.setChatChannelId("REPLACE_WITH_CHAT_CHANNEL_ID");
            cfg.setMinecraftVersion(detectMinecraftVersion(serverFolder));
            cfg.setDisplayName(serverFolder.getName());

            if (new File(serverFolder, "libraries/net/neoforged/neoforge").exists()) {
                cfg.setServerType("NEOFORGE");
                cfg.setServerExecutableName("");
            } else if (new File(serverFolder, "libraries/net/minecraftforge/forge").exists()) {
                cfg.setServerType("FORGE");
                File[] forgeJars = serverFolder.listFiles((d, n) -> n.startsWith("forge-") && n.endsWith(".jar") && !n.contains("installer"));
                cfg.setServerExecutableName(forgeJars != null && forgeJars.length > 0 ? forgeJars[0].getName() : "");
            } else if (new File(serverFolder, "fabric-server-launch.jar").exists()){
                cfg.setServerType("FABRIC");
                cfg.setServerExecutableName("fabric-server-launch.jar");
            }else if (new File(serverFolder, "libraries/net/fabricmc").exists()) {
                cfg.setServerType("FABRIC");
                cfg.setServerExecutableName("");
            } else {
                cfg.setServerType("VANILLA");
                cfg.setServerExecutableName("server.jar");
            }

            cfg.saveToFolder(serverFolder);
            return cfg;
        }
        return loadFromFolder(serverFolder);
    }

    /**
     * Helper method to try and detect a Minecraft Version
     * @param serverDir Server's Directory
     * @return
     */
    public static String detectMinecraftVersion(File serverDir) {
        // Modern Vanilla / Fabric / NeoForge
        File versionsDir = new File(serverDir, "versions");
        if (versionsDir.isDirectory() && versionsDir.list() != null && versionsDir.list().length > 0) {
            return versionsDir.list()[0];
        }
        //Modern and Legacy Forge Libraries
        File mcLibDir = new File(serverDir, "libraries/net/minecraft/server");
        if (mcLibDir.isDirectory() && mcLibDir.list() != null && mcLibDir.list().length > 0) {
            return mcLibDir.list()[0];
        }
        //Legacy and Modern Fabric intermediary folder
        File fabricIntermediaryDir = new File(serverDir, "libraries/net/fabricmc/intermediary");
        if (fabricIntermediaryDir.isDirectory() && fabricIntermediaryDir.list() != null && fabricIntermediaryDir.list().length > 0) {
            return fabricIntermediaryDir.list()[0];
        }
        //Fallback for jar filenames I guess
        File[] jars = serverDir.listFiles((dir, name) -> name.endsWith(".jar"));
        if (jars != null) {
            for (File jar : jars) {
                java.util.regex.Matcher m = Pattern.compile("((?:1\\.\\d+|2[6-9])(?:\\.\\d+)?)").matcher(jar.getName());
                if (m.find()) return m.group(1);
            }
        }
        return "";
    }

    /**
     * Method to check the Java Version, you know, in case you try running Java 8 on something requiring Java 21
     * @param javaPath
     * @return
     */
    public static int getJavaMajorVersion(String javaPath) {
        try {
            Process p = new ProcessBuilder(javaPath, "-version").redirectErrorStream(true).start();
            try (java.io.BufferedReader br = new BufferedReader(
                    new InputStreamReader(p.getInputStream()))) {
                String line = br.readLine();
                if (line != null && line.contains("\"")) {
                    String ver = line.split("\"")[1];
                    if (ver.startsWith("1.")) {
                        return Integer.parseInt(ver.split("\\.")[1]);
                    }
                    return Integer.parseInt(ver.split("[.\\-+]")[0]);
                }
            }
        } catch (Exception ignored) {}
        return -1;
    }

    public static String checkJavaCompatibility(String mcVersion, String javaPath) {
        int javaMajor = getJavaMajorVersion(javaPath);
        if (javaMajor == -1) {
            return "Couldn't run Java at: " + javaPath;
        }
        if (mcVersion == null || mcVersion.isEmpty()) return null;
        //Apparently to parse the minor version (This would only work on versions before 26.1 if I only had a return null)
        String[] parts = mcVersion.split("\\.");

        int majorVersion, minorVersion;
        try {
            majorVersion = Integer.parseInt(parts[0]);
            minorVersion = Integer.parseInt(parts[1]);
        } catch (NumberFormatException e) {
            return null;
        }
        if (majorVersion >= 26) {
            if (javaMajor < 25) {
                return "Minecraft Version " + mcVersion + " requires Java 25 or newer, but you selected Java " + javaMajor + ".";
            }
            return null;
        }
        //Pretty much anything before Version 26.1 uses the version format of 1.### with the # being the actual version.
        if (majorVersion == 1) {
            if (minorVersion <= 16 && javaMajor != 8) {
                return "MC " + mcVersion + " typically requires Java 8, but you selected Java " + javaMajor + ".";
            } else if (minorVersion >= 17 && minorVersion <= 19 && javaMajor != 17) {
                return "MC " + mcVersion + " typically requires Java 17, but you selected Java " + javaMajor + ".";
            } else if (minorVersion == 20) {
                int patch = (parts.length >= 3) ? Integer.parseInt(parts[2].replaceAll("\\D.*","")) : 0;
                int expected = (patch >= 5) ? 21 : 17;
                if (javaMajor != expected) {
                    return "MC " + mcVersion + " requires Java " + expected + ", but you selected Java " + javaMajor + ".";
                }
            } else if (minorVersion >= 21 && javaMajor < 21) {
                return "MC " + mcVersion + " requires Java 21 or newer, but you selected Java " + javaMajor + ".";
            }
        }
        return null;
    }

    //Copious Amounts of Getters and Setters
    public String getServerFolderName() {return serverFolderName; }
    public void setServerFolderName(String name) {this.serverFolderName = name;}

    public String getToken() {return token;}
    public void setToken(String token) {this.token = token;}

    public String getLogsChannelId() {return logsChannelId;}
    public void setLogsChannelId(String id) {this.logsChannelId = id;}

    public String getStatusChannelId() {return statusChannelId;}
    public void setStatusChannelId(String id) {this.statusChannelId = id;}

    public String getJoinLogsChannelId() {return joinLogsChannelId;}
    public void setJoinLogsChannelId(String id){this.joinLogsChannelId = id;}

    public String getMaxRam() {return maxRam != null ? maxRam : "6G";}
    public void setMaxRam(String maxRam) {this.maxRam = maxRam;}

    public String getMinRam() {return minRam != null ? minRam : "4G";}
    public void setMinRam(String minRam) {this.minRam = minRam;}

    public String getServerExecutableName() { return serverExecutableName; }
    public void setServerExecutableName(String serverExecutableName) { this.serverExecutableName = serverExecutableName; }

    public String getJavaPath() {return (javaPath != null && !javaPath.isEmpty() && !javaPath.startsWith("REPLACE_WITH_YOUR_"))
    ? javaPath
        : "java";
    }
    public void setJavaPath(String javaPath) {this.javaPath = javaPath;}

    public String getServerType() {return serverType;}
    public void setServerType(String serverType) {this.serverType = serverType;}

    public String getChatChannelId() { return chatChannelId; }
    public void setChatChannelId(String id) { this.chatChannelId = id; }

    public String getMinecraftVersion() {return minecraftVersion;}
    public void setMinecraftVersion(String minecraftVersion) {this.minecraftVersion = minecraftVersion;}

    /**
     * I suppose a bit different than a standard getter, if the display name exists, this gets the display name, otherwise it gets the folder name.
     * @return Returns a ternary operator checking if the display name isn't null and also isn't empty, if that result is true, then this returns the display name, otherwise, this returns the server's folder name.
     */
    public String getDisplayName() {
        return (displayName != null && !displayName.isEmpty()) ? displayName : serverFolderName;
    }
    public void setDisplayName(String displayName) {this.displayName = displayName;}
}
