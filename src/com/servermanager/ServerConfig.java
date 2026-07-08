package com.servermanager;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;

/**
 * This class acts as a data model for settings / JSON files
 */
public class ServerConfig {

    private String token;
    private String logsChannelId;
    private String statusChannelId;
    private String joinLogsChannelId;
    private String maxRam;
    private String minRam;
    private String serverJarName;
    private String javaPath;

    private String serverFolderName;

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
        templateData.setMinRam("4G");
        templateData.setMaxRam("6G");
        templateData.setJavaPath("REPLACE_WITH_YOUR_JAVA_BINARY_PATH");

        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        try (FileWriter writer = new FileWriter(templateJson)) {
            gson.toJson(templateData, writer);
        } catch (IOException e) {
            System.err.println("Crud, I couldn't make the example template... " + e.getMessage());
        }
    }

    /**
     * Loads launcher.config.json within your server config
     * @param serverFolder
     * @return
     * @throws IOException
     */
    public static ServerConfig loadFromFolder(File serverFolder) throws IOException {
        File configFile = new File(serverFolder, "launcher_config.json");
        if (!configFile.exists()){
            throw new IOException("Missing the launcher_config.json file in " + serverFolder + ".");
        }
        try (FileReader reader = new FileReader(configFile)) {
            Gson gson = new Gson();
            ServerConfig config = gson.fromJson(reader, ServerConfig.class);
            if (config != null) {
                config.setServerFolderName(serverFolder.getName());
            }
            return config;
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
}
