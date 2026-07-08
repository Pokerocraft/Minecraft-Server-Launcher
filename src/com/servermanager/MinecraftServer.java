package com.servermanager;

import java.io.*;
import java.util.ArrayList;
import java.util.List;

/**
 * This class handles everything related to the server itself. It runs the Discord Bot and the Server itself.
 */
public class MinecraftServer {

    private final ServerConfig config;
    private final DiscordBot bot;
    private Process serverProcess;
    private Process playitProcess;
    private BufferedWriter serverInputWriter;
    private boolean isRunning = false;

    /**
     * Gets configuration for use within this class, alongside the Discord Bot
     * @param config Configuration File (JSON File)
     */
    public MinecraftServer(ServerConfig config) {
        this.config = config;
        this.bot = new DiscordBot(config);
    }

    /**
     * Does separate threads to start up the server, by first launching playit.gg, and then configuring the server based on server config.
     * @param onShutdownCallback
     */
    public void start(Runnable onShutdownCallback) {
        if (isRunning) return;
        isRunning = true;

        new Thread(() -> {
            try {
                File serverDir = new File(ServerConfig.getServersFolder(), config.getServerFolderName());
                ServerConfig.OSType os = ServerConfig.OSType.detect();

                bot.start();
                bot.sendStatusAlert("Server **" + config.getServerFolderName() + "** is starting up!");
                //Boots a playit.gg tunnel
                try {
                    ProcessBuilder playitBuilder; if (os == ServerConfig.OSType.WINDOWS) {
                        playitBuilder = new ProcessBuilder("C:\\Program Files\\playit_gg\\bin\\playit.exe");
                        playitBuilder.directory(new File("C:\\Program Files\\playit_gg\\bin\\"));
                    } else {
                        playitBuilder = new ProcessBuilder("playit");
                        playitBuilder.directory(new File(System.getProperty("user.home")));

                    }
                    this.playitProcess = playitBuilder.start();
                    System.out.println("[Launcher] Playit Initialized.");
                } catch (Exception e) {
                    System.err.println("[Launcher] Failed to boot the Playit tunnel... " + e.getMessage());
                }
                //Some Argument Generation to configure a server
                List<String> args = new ArrayList<>();
                args.add(config.getJavaPath());
                args.add("-Xms" + config.getMinRam());
                args.add("-Xmx" + config.getMaxRam());
                //Case 1: Standard Jar execution (Vanilla, Fabric, Or old Forge)
                if (config.getServerJarName() != null && !config.getServerJarName().isEmpty()) {
                    args.add("-jar");
                    args.add(config.getServerJarName());
                }
                //Case 2: Modern Forge / Neoforge
                else {
                    args.add("@user_jvm_args.txt");
                    File librariesDir = new File(serverDir, "libraries/net/neoforged/neoforge");
                    if (!librariesDir.exists()) {
                        librariesDir = new File(serverDir, "libraries/net/minecraftforge/forge");
                    }
                    String platformArgsPath = findPlatformArgsFile(librariesDir, os);
                    if (platformArgsPath != null) {
                        args.add("@" + platformArgsPath);
                    } else {
                        System.err.println("[Launcher Warning] Dynamic args file not found");
                    }
                }

                args.add("nogui");

                ProcessBuilder mcBuilder = new ProcessBuilder(args);
                mcBuilder.directory(serverDir);
                mcBuilder.redirectErrorStream(true);
                this.serverProcess = mcBuilder.start();

                this.serverInputWriter = new BufferedWriter(new OutputStreamWriter(serverProcess.getOutputStream()));

                try(BufferedReader reader = new BufferedReader(new InputStreamReader(serverProcess.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        System.out.println("[" + config.getServerFolderName() + "] " + line);
                        ServerManagerGUI.logToConsole(line);
                        parseAndRouteLog(line);
                    }
                }
                int exitCode = serverProcess.waitFor();
                System.out.println("[Launcher] Server exited with code: " + exitCode);
            } catch (Exception e) {
                System.err.println("[Launcher Error] Process Failed: " + e.getMessage());
            } finally {
                cleanShutdown();

                if (onShutdownCallback != null) {
                    onShutdownCallback.run();
                }
            }
        }).start();
    }

    /**
     * Helper to find Forge/Neoforge Platform arguments without hardcoding versions
     * @param baseLibDir
     * @param system
     * @return
     */
    private String findPlatformArgsFile(File baseLibDir, ServerConfig.OSType system) {
        if (!baseLibDir.exists()) return null;
        String targetFile = (system == ServerConfig.OSType.WINDOWS) ? "win_args.txt" : "unix_args.txt";
        return searchForFile(baseLibDir, targetFile, baseLibDir.getParentFile().getParentFile().getParentFile());
    }

    /**
     * Searches recursively to find a particular thing
     * @param file
     * @param targetName
     * @param serverDir
     * @return
     */
    private String searchForFile(File file, String targetName, File serverDir) {
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child: children) {
                    String found = searchForFile(child, targetName, serverDir);
                    if (found != null) return found;
                }
            }
        } else if (file.getName().equals(targetName)) {
            return serverDir.toURI().relativize(file.toURI()).getPath();
        }
        return null;
    }

    /**
     * Basically forwards the server logs to Discord
     * @param logLine Logs
     */
    private void parseAndRouteLog(String logLine) {
        bot.sendConsoleLog("`" + logLine + "`");

        if (logLine.contains("joined the game")) {
            bot.sendPlayerAlert("😸 " + logLine.substring(logLine.indexOf("]") + 2));
        } else if (logLine.contains("left the game")) {
            bot.sendPlayerAlert("😿 " + logLine.substring(logLine.indexOf("]") + 2));
        } else if (logLine.contains("Done (")) {
            bot.sendStatusAlert("Server's Up (Specifically **" + config.getServerFolderName() + "**)");
            ServerManagerGUI.updateStatusToOnline();
        }
    }

    /**
     * Allows the server to safely shut down (So corruption doesn't happen)
     */
    public void safeStop() {
        if (serverInputWriter != null && serverProcess != null && serverProcess.isAlive()) {
            try {
                serverInputWriter.write("stop");
                serverInputWriter.newLine();
                serverInputWriter.flush();
                System.out.println("[Launcher] Sent safe 'stop' command to the server");
            } catch (Exception e) {
                System.err.println("[Launcher] Crap, the safe stop failed, I guess let's force stop it.");
                forceStop();
            }
        }
    }

    /**
     * Does some cleanup, drops network links, and stops the playit tunnel.
     */
    private void cleanShutdown() {
        bot.sendStatusAlert("Server's Shut Down... (Specifically **" + config.getServerFolderName() + "**)");
        bot.shutdown();

        if (playitProcess != null && playitProcess.isAlive()) {
            playitProcess.destroy();
            System.out.println("[Launcher] Playit tunnel process killed");
        }
        isRunning = false;
    }

    /**
     * Forces the server to terminate immediately if requested, I guess.
     */
    public void forceStop() {
        if (serverProcess != null && serverProcess.isAlive()) {
            serverProcess.destroy();
        }
    }
}