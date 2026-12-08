package com.servermanager;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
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
    private int onlinePlayers = 0;
    /**
     * Gets configuration for use within this class, alongside the Discord Bot
     * @param config Configuration File (JSON File)
     */
    public MinecraftServer(ServerConfig config) {
        this.config = config;
        this.bot = new DiscordBot(config, this);
    }

    /**
     * Does separate threads to start up the server, by first launching playit.gg, and then configuring the server based on server config.
     * @param onShutdownCallback
     */
    public void start(Runnable onShutdownCallback) {
        if (isRunning) return;
        int javaMajor = ServerConfig.getJavaMajorVersion(config.getJavaPath());
        if (javaMajor == -1) {
            ServerManagerGUI.logToConsole("[Launcher Error] Couldn't run Java at: " + config.getJavaPath() + ". Check 'Edit Server Config'.");
            return;
        } ServerManagerGUI.logToConsole("[Launcher] Detected Java " + javaMajor + " at " + config.getJavaPath());
        String serverName = (config.getDisplayName() != null && !config.getDisplayName().isEmpty()) ? config.getDisplayName() : config.getServerFolderName();
        isRunning = true;

        new Thread(() -> {
            try {
                File serverDir = new File(ServerConfig.getServersFolder(), config.getServerFolderName());
                ServerConfig.OSType os = ServerConfig.OSType.detect();
                try {
                    bot.start();
                    bot.sendStatusAlert("Server **" + serverName + "** is starting up!");
                } catch (Exception botEx) {
                    ServerManagerGUI.logToConsole("[Discord Warning] Bot failed to start: " + botEx.getMessage());
                }
                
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
                String exec = config.getServerExecutableName() != null ? config.getServerExecutableName().trim() : "";
                String execLower = exec.toLowerCase();
                List<String> args = new ArrayList<>();

                if (execLower.endsWith(".bat")){
                    args.add("cmd.exe");
                    args.add("/c");
                    args.add(exec);
                } else if (execLower.endsWith(".sh")) {
                    File scriptFile = new File(serverDir, exec);
                    if (scriptFile.exists()) {
                        scriptFile.setExecutable(true); //Ensures that Linux doesn't get denied.
                    }
                    args.add("bash");
                    args.add(exec);
                } else {
                    args.add(config.getJavaPath());
                    args.add("-Xms" + config.getMinRam());
                    args.add("-Xmx" + config.getMaxRam());

                    String type = config.getServerType().toUpperCase();
                    if (type.equals("FORGE") || type.equals("NEOFORGE")) {
                        File userJvmArgs = new File(serverDir, "user_jvm_args.txt");
                        if (userJvmArgs.exists()) {
                            args.add("@user_jvm_args.txt");
                        }
                        File librariesDir = new File(serverDir, "libraries/net/neoforged/neoforge");
                        if (!librariesDir.exists()) {
                            librariesDir = new File(serverDir, "libraries/net/minecraftforge/forge");
                        }
                        String platformArgsPath = findPlatformArgsFile(librariesDir, serverDir, os);
                        if (platformArgsPath != null) {
                            args.add("@" + platformArgsPath);
                        } else if (config.getServerExecutableName() != null && !config.getServerExecutableName().isEmpty()) {
                            args.add("-jar");
                            args.add(config.getServerExecutableName());
                        } else {
                            ServerManagerGUI.logToConsole("[Launcher Error] Couldn't find args.txt or a Legacy Forge JAR. Stopping.");
                            return;
                        }
                    }  else {
                        if (config.getServerExecutableName() == null || config.getServerExecutableName().isEmpty()) {
                            ServerManagerGUI.logToConsole("[Launcher Error] Missing 'serverExecutableName' in launcher config. Stopping");
                            return;
                        }
                        args.add("-jar");
                        args.add(config.getServerExecutableName());

                    }

                    args.add("nogui");
                }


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
    private String findPlatformArgsFile(File baseLibDir,File serverDir, ServerConfig.OSType system) {
        if (!baseLibDir.exists()) return null;
        String targetFile = (system == ServerConfig.OSType.WINDOWS) ? "win_args.txt" : "unix_args.txt";
        return searchForFile(baseLibDir, targetFile, serverDir);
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
     * Allows you to remotely send commands to Minecraft, likely going to be used by Discord or the actual server launcher, or as people on Roblox like to say, FREE ADMIN!
     */
    public void sendCommand(String command) {
        if (serverInputWriter != null && serverProcess != null && serverProcess.isAlive()) {
            try {
                serverInputWriter.write(command);
                serverInputWriter.newLine();
                serverInputWriter.flush();
                ServerManagerGUI.logToConsole("> " + command);
            } catch (IOException e) {
                System.err.println("[Launcher] Failed to send command: " + e.getMessage());
            }
        }
    }

    /**
     * Basically forwards the server logs to Discord
     * @param logLine Logs
     */
    private void parseAndRouteLog(String logLine) {
        bot.sendConsoleLog(logLine);
        String serverTag = "[" + config.getDisplayName() + "] ";
        int msgStart = logLine.indexOf("]: ");
        String content = (msgStart != -1) ? logLine.substring(msgStart+3) : logLine;
        if (content.startsWith("[Not Secure] ")) {
            content = content.substring("[Not Secure] ".length());
        }
        if (content.contains("joined the game")) {
            onlinePlayers++;
            bot.sendPlayerAlert("😸 " + serverTag + content);
            bot.updatePlayerStatus(onlinePlayers);
        } else if (content.contains("left the game")) {
            onlinePlayers = Math.max(0, onlinePlayers -1);
            bot.sendPlayerAlert("😿 " + serverTag + content);
            bot.updatePlayerStatus(onlinePlayers);
        } else if (content.startsWith("<") && content.contains("> ")) {
            int endBracket = content.indexOf("> ");
            String player = content.substring(1, endBracket);
            String msg = content.substring(endBracket + 2);
            bot.sendChatMessage(serverTag+"**" + player + "**: " + msg);
        } else if (content.startsWith("[Server] ")) {
            String msg = content.substring(9);
            bot.sendChatMessage(serverTag+"**[Server]**: " + msg);
        }
         else if (logLine.contains("Done (")) {
            String serverName = (config.getDisplayName() != null && !config.getDisplayName().isEmpty()) ? config.getDisplayName() : config.getServerFolderName();
            bot.sendStatusAlert("Server's Up (Specifically **" + serverName + "**)");
            bot.updatePlayerStatus(0);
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
        onlinePlayers = 0;
        String serverName = (config.getDisplayName() != null && !config.getDisplayName().isEmpty()) ? config.getDisplayName() : config.getServerFolderName();
        bot.sendStatusAlert("Server's Shut Down... (Specifically **" + serverName + "**)");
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
            serverProcess.descendants().forEach(ProcessHandle::destroyForcibly);
            serverProcess.destroyForcibly();
        }
    }
}