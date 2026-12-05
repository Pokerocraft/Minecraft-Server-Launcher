package com.servermanager;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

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
    /** Not sure what I put this in for, but I guess it's the filename of the server executable */
    private String serverJarName;
    /** Location to where Java Executable is located, for example, for Minecraft Java Version 26.2, I set this path to be C:\\Program Files\\Eclipse Adoptium\\jdk-25.0.3.9-hotspot\\bin\\java.exe */
    private String javaPath;
    /** The Type of the Server, VANILLA is well, Vanilla Minecraft, the other options mentioned in the line are for mod loaders */
    private String serverType; // Likely Options would be VANILLA, FORGE, FABRIC, or NEOFORGE
    /**The name of the server's folder never seemingly configured as it takes the folder name by default*/
    private String serverFolderName;
    /** ID of Discord Channel for Chat Messages */
    private String chatChannelId;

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
        templateData.setServerJarName("server.jar");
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

    public String getServerJarName() { return serverJarName; }
    public void setServerJarName(String serverJarName) { this.serverJarName = serverJarName; }

    public String getJavaPath() {return (javaPath != null && !javaPath.isEmpty() && !javaPath.startsWith("REPLACE_WITH_YOUR_"))
    ? javaPath
        : "java";
    }
    public void setJavaPath(String javaPath) {this.javaPath = javaPath;}

    public String getServerType() {return serverType;}
    public void setServerType(String serverType) {this.serverType = serverType;}

    public String getChatChannelId() { return chatChannelId; }
    public void setChatChannelId(String id) { this.chatChannelId = id; }
}
