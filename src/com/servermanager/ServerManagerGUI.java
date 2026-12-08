package com.servermanager;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

/**
 * GUI for handling server stuff.
 */
public class ServerManagerGUI extends Application{

    private ListView<ServerEntry> serverListView;
    private Button launchButton;
    private Button safeStopButton;
    private Button forceStopButton;
    private Label statusLabel;
    private Button editConfigButton;
    private Button howToButton;
    private static ServerManagerGUI instance;

    private static TextArea consoleArea;

    private MinecraftServer activeServer = null;
    private String activeServerName = null;

    private static final ConcurrentLinkedQueue<String> uiLogQueue = new ConcurrentLinkedQueue<>();
    private static final AtomicBoolean uiFlushScheduled = new AtomicBoolean(false);
    private LauncherSettings appSettings = LauncherSettings.load();
    private Button themeButton;

    /**
     * Posts stuff to a {@link TextArea} to act as a sort of log for yourself, updated December 7th to be similar to Discord where I append characters so that way it doesn't have a panic attack for All the Mods 10
     * @param message
     */
    public static void logToConsole(String message) {
        if (consoleArea == null) return;
        uiLogQueue.add(message);
        if (uiFlushScheduled.compareAndSet(false, true)) {
            Platform.runLater(() -> {
                try {
                    StringBuilder sb = new StringBuilder();
                    String line;
                    int count = 0;
                    while ((line = uiLogQueue.poll()) != null && count < 200) {
                        sb.append(line).append("\n");
                        count++;
                    }
                    if (sb.length() >  0){
                        consoleArea.appendText(sb.toString());
                        // Trimming Oldest text when the console exceeds 50k characters for prevention of UI lag
                        if (consoleArea.getLength() > 50000) {
                            consoleArea.deleteText(0, consoleArea.getLength() - 40000);
                        }
                    }
                } finally {
                    uiFlushScheduled.set(false);
                    if (!uiLogQueue.isEmpty()) {
                        logToConsole("");
                    }
                }
            });
        }
    }

    /**
     * Method from {@link Application} class, used to set up the
     * @param primaryStage the primary stage for this application, onto which
     * the application scene can be set.
     * Applications may create other stages, if needed, but they will not be
     * primary stages.
     */
    @Override
    public void start(Stage primaryStage){
        instance = this;
        primaryStage.setTitle("Minecraft Server Manager");

        // --- Left Panel: Server Directory Scan & a Refresh Button---
        serverListView = new ListView<>();
        refreshServerList();

        Button refreshButton = new Button("Refresh Server List");
        refreshButton.setMaxWidth(Double.MAX_VALUE);
        refreshButton.setOnAction(e -> {
            if (activeServer == null) {
                refreshServerList();
                statusLabel.setText("Status: Idle (No Server Chosen)");
            }
        });

        VBox leftPanel = new VBox(8, serverListView, refreshButton);
        leftPanel.setPadding(new Insets(10, 0, 10, 10));
        VBox.setVgrow(serverListView, Priority.ALWAYS);

        // --- Right Panel: Settings and Controls ---
        VBox controlPanel = new VBox(15);
        controlPanel.setPadding(new Insets(15));
        controlPanel.setPrefWidth(240);

        primaryStage.setMinHeight(450);
        primaryStage.setMinWidth(850);

        statusLabel = new Label("Status: Idle (No Server Chosen)");
        statusLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #FFFFFF; -fx-font-size: 14px;");
        statusLabel.setWrapText(true);
        statusLabel.setMaxWidth(Double.MAX_VALUE);

        launchButton = new Button("Launch the Server");
        launchButton.setMaxWidth(Double.MAX_VALUE);

        safeStopButton = new Button("Stop Server");
        safeStopButton.setMaxWidth(Double.MAX_VALUE);
        safeStopButton.setDisable(true);

        forceStopButton = new Button("Force Stop Server");
        forceStopButton.setMaxWidth(Double.MAX_VALUE);
        forceStopButton.setDisable(true);


        editConfigButton = new Button("Edit Server Config");
        editConfigButton.setMaxWidth(Double.MAX_VALUE);

        themeButton = new Button("Customize Theme");
        themeButton.setMaxWidth(Double.MAX_VALUE);
        
        howToButton = new Button("How to Use This Launcher");
        howToButton.setMaxWidth(Double.MAX_VALUE);

        controlPanel.getChildren().addAll(statusLabel, launchButton, safeStopButton, forceStopButton, editConfigButton, themeButton, howToButton);

        // --- Center Panel: A Real Terminal Like Console ---
        consoleArea = new TextArea();
        consoleArea.setEditable(false);
        consoleArea.setWrapText(true);
        consoleArea.setPromptText("Server logs will display here...");
        TextField commandInput = new TextField();
        commandInput.setPromptText("Enter server command (e.g., op Username, say Hello)...");
        commandInput.setOnAction(e -> {
            String cmd = commandInput.getText().trim();
            if (!cmd.isEmpty() && activeServer != null) {
                activeServer.sendCommand(cmd);
                commandInput.clear();
            }
        });
        VBox centerBox = new VBox(5, consoleArea, commandInput);
        javafx.scene.layout.VBox.setVgrow(consoleArea, javafx.scene.layout.Priority.ALWAYS);
        // --- Layout Composition ---
        BorderPane root = new BorderPane();
        root.setLeft(leftPanel);
        root.setCenter(centerBox);
        root.setRight(controlPanel);
        BorderPane.setMargin(consoleArea, new Insets(10, 0, 10, 10));

        
        // --- Who says we can't have AURA? ---
        editConfigButton.setOnAction(eh -> {
            ServerEntry selectedEntry = serverListView.getSelectionModel().getSelectedItem();
            if (selectedEntry == null) return;
            String selected = selectedEntry.folderName;
            File serverDir = new File(ServerConfig.getServersFolder(), selected);
            try {
                ServerConfig cfg = ServerConfig.loadOrCreate(serverDir);
                Dialog<ButtonType> dialog = new Dialog<>();
                dialog.setTitle("Settings - " + selected);
                dialog.initOwner(primaryStage);
                DialogPane pane = dialog.getDialogPane();
                applyDynamicCss(pane.getStylesheets());
                pane.getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
                pane.setStyle("-fx-background-color: "+appSettings.getBgColor()+";");
                String labelStyle = "-fx-text-fill: #FFFFFF; -fx-font-weight: bold; -fx-font-size: 12px;";
                String fieldStyle = "-fx-background-color: "+appSettings.getInnerBgColor()+"; -fx-text-fill: "+appSettings.getTextColor()+"; " +
                            "-fx-border-color: "+appSettings.getAccentColor()+"; -fx-border-radius: 4px; -fx-background-radius: 4px; " +
                            "-fx-font-family: 'Consolas', monospace;";
                javafx.scene.layout.GridPane grid = new GridPane();
                grid.setHgap(10); grid.setVgap(10); grid.setPadding(new Insets(15));
                ComboBox<String> typeBox = new ComboBox<>(FXCollections.observableArrayList("VANILLA", "FABRIC", "FORGE", "NEOFORGE"));
        typeBox.setValue(cfg.getServerType());
        TextField jarField = new TextField(noNullStr(cfg.getServerExecutableName()));
        Button browseJarBtn = new Button("Browse...");
        browseJarBtn.setStyle(getButtonStyle());
        browseJarBtn.setOnAction(ev -> {
            FileChooser fc = new FileChooser();
            fc.setTitle("Select Server Executable");
            if (serverDir.exists()) {
                fc.setInitialDirectory(serverDir);
            }
            fc.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter("Server Executables (*.jar, *.bat, *.sh)", "*.jar", "*.bat", "*.sh")
            );
            File chosen = fc.showOpenDialog(dialog.getOwner());
            if (chosen != null) {
                jarField.setText(chosen.getName());
            }
        });
        HBox jarBox = new HBox(6, jarField, browseJarBtn);
        HBox.setHgrow(jarField, Priority.ALWAYS);
        jarField.setPromptText("Click Browse for the executable, Forge/NeoForge post 1.17 should be left empty");

        TextField minRamField = new TextField(noNullStr(cfg.getMinRam()));
        TextField maxRamField = new TextField(noNullStr(cfg.getMaxRam()));
        TextField javaField = new TextField(noNullStr(cfg.getJavaPath()));
        Button browseJavaBtn = new Button("Browse...");
        browseJavaBtn.setStyle(getButtonStyle());
        browseJavaBtn.setOnAction(ev -> {
            javafx.stage.FileChooser fc = new FileChooser();
            fc.setTitle("Select Java Executable");
            File chosen = fc.showOpenDialog(dialog.getOwner());
            if (chosen != null) javaField.setText(chosen.getAbsolutePath());
        });
        javafx.scene.layout.HBox javaBox = new javafx.scene.layout.HBox(6, javaField, browseJavaBtn);
        javafx.scene.layout.HBox.setHgrow(javaField, javafx.scene.layout.Priority.ALWAYS);
        PasswordField tokenField = new PasswordField(); 
        tokenField.setText(noNullStr(cfg.getToken()));
        TextField logsIdField = new TextField(noNullStr(cfg.getLogsChannelId()));
        TextField statusIdField = new TextField(noNullStr(cfg.getStatusChannelId()));
        TextField joinIdField = new TextField(noNullStr(cfg.getJoinLogsChannelId()));
        TextField chatIdField = new TextField(noNullStr(cfg.getChatChannelId()));
        String detectedVer = noNullStr(cfg.getMinecraftVersion()).isEmpty()
                ? ServerConfig.detectMinecraftVersion(serverDir)
                : cfg.getMinecraftVersion();
        TextField versionField = new TextField(detectedVer);
        versionField.setPromptText("e.g. 1.12.2, 1.16.5, 1.21.1");
        TextField displayField = new TextField(noNullStr(cfg.getDisplayName()));
        displayField.setPromptText("Name announced in Discord");

        for (TextField tf : new TextField[]{displayField,versionField, jarField, minRamField, maxRamField, javaField, tokenField, logsIdField, statusIdField, joinIdField, chatIdField}) {
            tf.setStyle(fieldStyle);
            tf.setPrefWidth(250);
        }

        String[] labels = {
           "Server Display Name (Discord):", "Server Type:", "Minecraft Version:", "Server Executable Name (Including File Extension):", "Min RAM:", "Max RAM:",
            "Java Path:", "Discord Bot Token:", "Discord Logs Channel ID:", "Discord Status Channel ID",
            "Discord Join Logs Channel ID:", "Discord Chat Message Channel ID:" 
        };

        javafx.scene.Node[] controls = {
            displayField,typeBox, versionField, jarBox, minRamField, maxRamField, javaBox, tokenField, logsIdField, statusIdField, joinIdField, chatIdField
        };

        for (int i = 0; i < labels.length; i++) {
            Label lbl = new Label(labels[i]);
            lbl.setStyle(labelStyle);
            grid.addRow(i, lbl, controls[i]);
        }

        pane.setContent(grid);

        Button okBtn = (Button) pane.lookupButton(ButtonType.OK);
        Button cancelBtn = (Button) pane.lookupButton(ButtonType.CANCEL);
        okBtn.setStyle(getButtonStyle());
        cancelBtn.setStyle("-fx-background-color: #374151; -fx-text-fill: #FFFFFF; -fx-font-weight: bold; -fx-background-radius: 5px; -fx-cursor: hand;");
        if (dialog.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
            cfg.setServerType(typeBox.getValue());
            cfg.setServerExecutableName(noNullStr(jarField.getText()).trim());
            cfg.setMinRam(noNullStr(minRamField.getText()).trim());
            cfg.setMaxRam(noNullStr(maxRamField.getText()).trim());
            cfg.setJavaPath(noNullStr(javaField.getText()).trim());
            cfg.setToken(noNullStr(tokenField.getText()).trim());
            cfg.setLogsChannelId(noNullStr(logsIdField.getText()).trim());
            cfg.setStatusChannelId(noNullStr(statusIdField.getText()).trim());
            cfg.setJoinLogsChannelId(noNullStr(joinIdField.getText()).trim());
            cfg.setChatChannelId(noNullStr(chatIdField.getText()).trim());
            cfg.setMinecraftVersion(noNullStr(versionField.getText()).trim());
            cfg.setDisplayName(noNullStr(displayField.getText()).trim());
            cfg.saveToFolder(serverDir);
            refreshServerList();
        }
    }catch (Exception ex) {
                ex.printStackTrace();
        new Alert(Alert.AlertType.ERROR, "Failed to load/save config: " + ex.getMessage()).showAndWait();
    }
        
        });
        howToButton.setOnAction(evh -> {
            Dialog<ButtonType> helpDialog = new Dialog<>();
            helpDialog.setTitle("How to Use this Minecraft Server Manager");
            helpDialog.initOwner(primaryStage);
            DialogPane pane = helpDialog.getDialogPane();
            applyDynamicCss(pane.getStylesheets());
            pane.getButtonTypes().add(ButtonType.CLOSE);
            Button closeBtn = (Button) pane.lookupButton(ButtonType.CLOSE);
            closeBtn.setStyle(getButtonStyle());
            pane.setStyle("-fx-background-color: " + appSettings.getBgColor() + ";");

            TextArea helpText = new TextArea(
                    "=== Quick Start Guide ===\n\n" +
                            "1. Installing Server Files" +
                            "   Extract your server pack (or run the Forge/NeoForge/Fabric server installer)\n" +
                            "   into a new subfolder inside: \n" +
                            "   " + ServerConfig.getServersFolder().getAbsolutePath() + "\n\n" +
                            "2. Configure your Server\n" +
                            "   Select the folder on your left side of the screen and click 'Edit Server Config'.\n" +
                            "   If no config file (A JSON File) exists in your server yet, one will be made automatically, the config is for convenience.\n\n" +
                            "3. Choose the correct Java Version\n" +
                            "   For Minecraft Versions 1.16.5 & Older: Use Java 8 (For some modpacks, use Java 8u312, one example I can recommend this for is Create Above and Beyond)\n" +
                            "   For Minecraft Versions 1.17-1.20.4: Use Java 17\n" +
                            "   For Minecraft Versions 1.20.5 to 1.21+: Use Java 25, it's the latest stable version.\n" +
                            "   Use the 'Browse...' button next to the Java Path to select that version's java executable, look up where it would be installed on your system\n" +
                            "4. Server Type & Executable Name\n"+
                            "   Neoforge and Modern Forge (Around 1.17+ I guess): Leave the Executable Name blank, (the launcher finds win_args.txt / unix_args.txt automatically).\n"+
                            "   Legacy Forge (1.16.5 and older): Set the executable name to the forge .jar file (For example: forge-1.16.5-36.2.20.jar.\n" +
                            "   Fabric: Set the executable name to fabric-server-launch.jar\n"+
                            "   Vanilla: Set the executable name to server.jar\n\n" +
                            "5. Starting and Stopping\n" +
                            "   Click 'Launch the Server'. It's always recommended to use 'Stop Server' as 'Force Stop' does exactly as it says, forces the server to shutdown, and could lead to world corruption or player save data getting reverted.\n\n" +
                            "6. Discord Connectivity\n" +
                            "   If you want Discord Integration for a particular Discord Server, ensure in the bot section that your bot has Message Content Intent enabled, I think when adding it to a server, I think that you need to have view channels, send messages, add reactions, and read message history to get it to work. But otherwise, enter your Discord bot stuff into the config, though I will note that pasting and ensuring your bot token is correct might be difficult to where that you may want to enter into the JSON file manually, as that particular section is technically hidden under a \"password\" layer, but as long as you don't open up the JSON in public, you should be fine."
            );
            helpText.setEditable(false);
            helpText.setWrapText(true);
            helpText.setPrefSize(560, 380);
            helpText.setStyle("-fx-control-inner-background: " + appSettings.getInnerBgColor() + "; " +
                    "-fx-text-fill: " + appSettings.getTextColor() + "; " +
                    "-fx-font-family: 'Consolas', 'Courier New', monospace; -fx-font-size: 12px");

            pane.setContent(helpText);
            helpDialog.showAndWait();
        });
        themeButton.setOnAction(e -> {
            Dialog<ButtonType> themeDialog = new Dialog<>();
            themeDialog.setTitle("Customize Launcher Theme");
            themeDialog.initOwner(primaryStage);
            DialogPane pane = themeDialog.getDialogPane();
            applyDynamicCss(pane.getStylesheets());
            pane.getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
            pane.setStyle("-fx-background-color: " + appSettings.getBgColor() + ";");
            String labelStyle = "-fx-text-fill: #FFFFFF; -fx-font-weight: bold; -fx-font-size: 12px;";
            String btnStyle = "-fx-background-color: " + appSettings.getAccentColor() + "; " +
                    "-fx-text-fill: #FFFFFF; -fx-font-weight: bold; -fx-background-radius: 5px; -fx-cursor: hand;";
            ComboBox<String> presetBox = new ComboBox<>(FXCollections.observableArrayList(
                    "Terminal-ish Green", "Deep Purple", "Blue", "Crimson", "Custom"
            ));
            presetBox.setValue(appSettings.getPreset());
            ColorPicker bgPicker = new ColorPicker(Color.web(appSettings.getBgColor()));
            ColorPicker innerPicker = new ColorPicker(Color.web(appSettings.getInnerBgColor()));
            ColorPicker accentPicker = new ColorPicker(Color.web(appSettings.getAccentColor()));
            ColorPicker textPicker = new ColorPicker(Color.web(appSettings.getTextColor()));

            presetBox.setOnAction(ev -> {
                switch (presetBox.getValue()) {
                    case "Terminal-ish Green":
                        bgPicker.setValue(Color.web("#14532D"));
                        innerPicker.setValue(Color.web("#041408"));
                        accentPicker.setValue(Color.web("#166534"));
                        textPicker.setValue(Color.web("#4ADE80"));
                        break;
                    case "Deep Purple":
                        bgPicker.setValue(Color.web("#2E1065"));
                        innerPicker.setValue(Color.web("#0F0524"));
                        accentPicker.setValue(Color.web("#5B21B6"));
                        textPicker.setValue(Color.web("#C084FC"));
                        break;
                    case "Blue":
                        bgPicker.setValue(Color.web("#1E3A8A"));
                        innerPicker.setValue(Color.web("#07122E"));
                        accentPicker.setValue(Color.web("#1D4ED8"));
                        textPicker.setValue(Color.web("#60A5FA"));
                        break;
                    case "Crimson":
                        bgPicker.setValue(Color.web("#7F1D1D"));
                        innerPicker.setValue(Color.web("#1A0505"));
                        accentPicker.setValue(Color.web("#B91C1C"));
                        textPicker.setValue(Color.web("#F87171"));
                        break;
                }
            });
            //Essentially sets the preset box to custom whenever you change any of the color pickers
            for (ColorPicker cp : new ColorPicker[]{bgPicker, innerPicker, accentPicker, textPicker}) {
                cp.setOnAction(ev -> presetBox.setValue("Custom"));
            }

            GridPane grid = new GridPane();
            grid.setHgap(10);
            grid.setVgap(10);
            grid.setPadding(new Insets(15));

            String[] labels = {"Preset:", "Window Background:", "Console / List Background:" , "Buttons & Borders:", "Console Text Color:"};
            Node[] controls = {presetBox,bgPicker,innerPicker,accentPicker,textPicker};
            for (int i = 0; i < labels.length; i++) {
                Label lbl = new Label(labels[i]);
                lbl.setStyle(labelStyle);
                grid.addRow(i, lbl, controls[i]);
            }

            pane.setContent(grid);
            ((Button) pane.lookupButton(ButtonType.OK)).setStyle(btnStyle);
            ((Button) pane.lookupButton(ButtonType.CANCEL)).setStyle("-fx-background-color: #374151; -fx-text-fill: #FFFFFF; -fx-font-weight: bold; -fx-background-radius: 5px; -fx-cursor: hand;");

            if (themeDialog.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
                appSettings.setPreset(presetBox.getValue());
                appSettings.setBgColor(toHex(bgPicker.getValue()));
                appSettings.setInnerBgColor(toHex(innerPicker.getValue()));
                appSettings.setAccentColor(toHex(accentPicker.getValue()));
                appSettings.setTextColor(toHex(textPicker.getValue()));
                appSettings.save();

                applyTheme(root, leftPanel, controlPanel, commandInput, new Button[]{launchButton, safeStopButton, forceStopButton, editConfigButton, howToButton, themeButton, refreshButton});
            }
        });

        applyTheme(root, leftPanel, controlPanel, commandInput, new Button[]{launchButton, safeStopButton, forceStopButton, editConfigButton, howToButton, themeButton, refreshButton});

        // --- Single-Server Enforcement Listeners ---
        serverListView.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                if (activeServer != null) {
                    launchButton.setDisable(true);
                    editConfigButton.setDisable(true);
                    boolean matchesActive = newVal.folderName.equals(activeServerName);
                    safeStopButton.setDisable(!matchesActive);
                    forceStopButton.setDisable(!matchesActive);
                } else {
                    launchButton.setDisable(false);
                    editConfigButton.setDisable(false);
                    safeStopButton.setDisable(true);
                    forceStopButton.setDisable(true);
                    File selectedDir = new File(ServerConfig.getServersFolder(), newVal.folderName);
                    String ver = "";
                    try {
                        ServerConfig existing = ServerConfig.loadFromFolder(selectedDir);
                        ver = noNullStr(existing.getMinecraftVersion());
                    } catch (IOException ignored) {
                        ver = ServerConfig.detectMinecraftVersion(selectedDir);
                    }
                    statusLabel.setText(ver.isEmpty() ? "Status: Ready" : "Status: Ready (MC " + ver + ")");
                }
            }
        });

        launchButton.setOnAction(e -> {
            ServerEntry selectedEntry = serverListView.getSelectionModel().getSelectedItem();
            if (selectedEntry == null) return;
            String selectedServer = selectedEntry.folderName;
            if (selectedServer == null || activeServer != null) return;
            File serverDir = new File(ServerConfig.getServersFolder(), selectedServer);
            try {
                ServerConfig config = ServerConfig.loadFromFolder(serverDir);
                File eulaFile = new File(serverDir, "eula.txt");
                boolean eulaAccepted = false;
                if (eulaFile.exists()) {
                    String content = java.nio.file.Files.readString(eulaFile.toPath());
                    eulaAccepted = content.toLowerCase().contains("eula=true");
                }
                if (!eulaAccepted) {
                    Alert eulaAlert = new Alert(Alert.AlertType.CONFIRMATION,
                            "To run this server, you have to agree to the Minecraft EULA (https://account.mojang.com/documents/minecraft_eula), I don't make the rules\n\n" +
                                    "Will you accept the EULA to launch your server?", ButtonType.YES, ButtonType.NO);
                    eulaAlert.setTitle("Minecraft EULA Agreement");
                    if (eulaAlert.showAndWait().orElse(ButtonType.NO) == ButtonType.YES) {
                        java.nio.file.Files.writeString(eulaFile.toPath(), "#Generated by a Minecraft Server Launcher\neula=true\n");
                    } else {
                        logToConsole(",,, welp, enjoy being stuck here until you accept that EULA, as Mojang's the one making you sign this, not me.");
                        return;
                    }
                }
                String mismatchWarning = ServerConfig.checkJavaCompatibility(config.getMinecraftVersion(), config.getJavaPath());
                if(mismatchWarning != null) {
                    Alert warn = new Alert(Alert.AlertType.WARNING,
                            mismatchWarning + "\n\n Do you want to launch anyways?",
                            ButtonType.YES, ButtonType.NO);
                    warn.setTitle("Java Version Mismatch");
                    if (warn.showAndWait().orElse(ButtonType.NO) != ButtonType.YES) {
                        return;
                    }
                }
                activeServer = new MinecraftServer(config);
                activeServerName = selectedServer;

                consoleArea.clear();
                consoleArea.appendText("=== Booting " + selectedServer + " ===\n");

                launchButton.setDisable(true);
                editConfigButton.setDisable(true);
                safeStopButton.setDisable(false);
                forceStopButton.setDisable(false);
                serverListView.setDisable(true);
                statusLabel.setText("Status: Booting...");

                activeServer.start(() -> {
                    Platform.runLater(() -> {
                        activeServer = null;
                        activeServerName = null;

                        serverListView.setDisable(false);
                        launchButton.setDisable(false);
                        editConfigButton.setDisable(false);
                        safeStopButton.setDisable(true);
                        forceStopButton.setDisable(true);
                        statusLabel.setText("Status: Idle");
                        consoleArea.appendText("\n=== Server Stopped ===\n");
                    });
                });
            } catch (IOException ex) {
                Alert alert = new Alert(Alert.AlertType.ERROR, "Config Error:\n" + ex.getMessage(), ButtonType.OK);
                alert.showAndWait();
            }
        });

        safeStopButton.setOnAction(e -> {
            if (activeServer != null) {
                statusLabel.setText("Status: Saving...");
                activeServer.safeStop();
            }
        });


        forceStopButton.setOnAction(e -> {
            if (activeServer != null) {
                statusLabel.setText("Status: Terminating...");
                activeServer.forceStop();
            }
        });
        Scene scene = new Scene(root, 850, 450);
        applyDynamicCss(scene.getStylesheets());
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    /**
     * Runs when the GUI is intended on stopping, meant to stop an active server, in the event that somebody accidentally closes the window without shutting down the server.
     */
    @Override
    public void stop() {
        System.out.println("[Launcher] Main app windows closed. Beginning shutdown");
        if (activeServer != null) {
            Thread shutdownWatcher = new Thread(() -> {
                try {
                    System.out.println("Sending 'stop' command to the active server");
                    activeServer.safeStop();

                    int maxWaitSeconds = 30;
                    int elapsed = 0;

                    while (activeServer != null && elapsed < maxWaitSeconds) {
                        Thread.sleep(1000);
                        elapsed++;
                    }
                    if (elapsed >= maxWaitSeconds) {
                        System.out.println("[Launcher] Hey Active Server... YOUR TAKING TOO LONG! So we gonna force kill the server");
                        activeServer.forceStop();
                    }
                } catch (InterruptedException e) {
                    System.err.println("[Launcher] Shutdown wait interrupted... " + e.getMessage());
                } finally {
                    System.out.println("[Launcher] Clean shutdown complete. Exiting now!");
                    System.exit(0);
                }
            });
            shutdownWatcher.start();

            try {
                shutdownWatcher.join(31000);
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        } else {
            System.exit(0);
        }
    }

    /**
     * Effectively forces a UI update to go from booting to running
     */
    public static void updateStatusToOnline() {
        Platform.runLater(() -> {
            if (instance != null) {
                instance.statusLabel.setText("Status: Running");
                instance.safeStopButton.setDisable(false);
            }
        });
    }

    /**
     * Refreshes the list on the side to show any recent updates.
     */
    private void refreshServerList() {
        ObservableList<ServerEntry> entries = FXCollections.observableArrayList();
        File masterFolder = ServerConfig.getServersFolder();
        File[] subfolders = masterFolder.listFiles(File::isDirectory);
        if (subfolders != null) {
            for (File folder : subfolders) {
                if (!folder.getName().equals("ExampleServerTemplate")) {
                    String disp = folder.getName();
                    try {
                        ServerConfig cfg = ServerConfig.loadFromFolder(folder);
                        if (cfg.getDisplayName() != null && !cfg.getDisplayName().isEmpty()) {
                            disp = cfg.getDisplayName();
                        }
                    } catch (IOException ignored) {}
                    entries.add(new ServerEntry(folder.getName(), disp));
                }
            }
        }
        serverListView.setItems(entries);
    }

    /**
     * Essentially a method to ensure that stuff saves, as otherwise, your configs would show as null.
     * @param val String value I guess
     * @return Returns the value, or an empty string
     */
    private String noNullStr(String val) {
        return val != null ? val : "";
    }

    /**
     * Essentially a more packed String with 2 Strings inside it, mainly for the purpose of displaying a display name, and a folder name.
     */
    private static class ServerEntry {
        final String folderName;
        final String displayName;

        ServerEntry(String folderName, String displayName) {
            this.folderName = folderName;
            this.displayName = displayName;
        }

        @Override
        public String toString() {
            if (displayName != null && !displayName.isEmpty() && !displayName.equals(folderName)) {
                return displayName + " (" + folderName + ")";
            }
            return folderName;
        }
    }

    /**
     * I guess a way to convert RGB I wanna say into Hex.
     * @param c
     * @return
     */
    private String toHex(javafx.scene.paint.Color c) {
        return String.format("#%02X%02X%02X",
                (int) (c.getRed() * 255),
                (int) (c.getGreen() * 255),
                (int) (c.getBlue() * 255));
    }

    /**
     * Allows for Theme Customization
     * @param root Primary Background
     * @param leftPanel Server List and Reload Server List Button
     * @param controlPanel Buttons for controlling the server, and learning how to use the launcher
     * @param commandInput The location where you input commands
     * @param buttons The numerous amount of buttons this GUI has for some reason.
     */
    private void applyTheme(BorderPane root, VBox leftPanel, VBox controlPanel, TextField commandInput, Button[] buttons) {
        String bg = "-fx-background-color: " + appSettings.getBgColor() + "; ";
        String inner = "-fx-control-inner-background: " + appSettings.getInnerBgColor() + "; " +
                "-fx-text-fill: " + appSettings.getTextColor() + "; " +
                "-fx-font-family: 'Consolas', 'Courier New', monospace; -fx-font-size: 12px";
        String listStyle = "-fx-background-color: " + appSettings.getInnerBgColor() + "; " +
                "-fx-control-inner-background: " + appSettings.getInnerBgColor() + "; " +
                "-fx-background-radius: 8px; -fx-border-color: " + appSettings.getAccentColor() + "; " +
                "-fx-border-width: 1.5px; -fx-border-radius: 8px; -fx-padding: 4px;";
        String btnStyle = "-fx-background-color: " + appSettings.getAccentColor() + "; " +
                "-fx-text-fill: #FFFFFF; -fx-font-weight: bold; -fx-background-radius: 5px; -fx-cursor: hand;";
        root.setStyle(bg);
        leftPanel.setStyle(bg);
        controlPanel.setStyle(bg);
        serverListView.setStyle(listStyle);
        consoleArea.setStyle(inner);
        if (consoleArea.getScene() != null) applyDynamicCss(consoleArea.getScene().getStylesheets());
        commandInput.setStyle(inner);
        for (Button b : buttons) {
            b.setStyle(btnStyle);
        }
    }

    /**
     * Helper method for certain buttons so that way they look like they actually have a theme, and also so that I don't get CSS errors.
     * @return
     */
    private String getButtonStyle() {
        return "-fx-background-color: " + appSettings.getAccentColor() + "; "+
                "-fx-text-fill: #FFFFFF; -fx-font-weight: bold; -fx-background-radius: 5px; -fx-cursor: hand;";
    }
    private void applyDynamicCss(ObservableList<String> stylesheets) {
        try {
            String css =
                    ".scroll-bar:vertical, .scroll-bar:horizontal { -fx-background-color: " + appSettings.getInnerBgColor() + "; }\n" +
                            ".scroll-bar .track { -fx-background-color: " + appSettings.getInnerBgColor() + "; -fx-border-color: transparent; }\n" +
                            ".scroll-bar .thumb { -fx-background-color: " + appSettings.getAccentColor() + "; -fx-background-radius: 5px; }\n" +
                            ".scroll-bar .increment-button, .scroll-bar .decrement-button { -fx-background-color: " + appSettings.getInnerBgColor() + "; -fx-padding: 2px; }\n" +
                            ".scroll-bar .increment-arrow, .scroll-bar .decrement-arrow { -fx-background-color: " + appSettings.getTextColor() + "; }\n" +
                            ".combo-box { -fx-background-color: " + appSettings.getInnerBgColor() + "; -fx-border-color: " + appSettings.getAccentColor() + "; -fx-border-radius: 4px; -fx-background-radius: 4px; }\n" +
                            ".combo-box .list-cell { -fx-background-color: " + appSettings.getInnerBgColor() + "; -fx-text-fill: " + appSettings.getTextColor() + "; }\n" +
                            ".combo-box-popup .list-view { -fx-background-color: " + appSettings.getInnerBgColor() + "; -fx-border-color: " + appSettings.getAccentColor() + "; }\n" +
                            ".combo-box-popup .list-view .list-cell:hover, .combo-box-popup .list-view .list-cell:selected { -fx-background-color: " + appSettings.getAccentColor() + "; -fx-text-fill: #FFFFFF; }\n" +
                            ".combo-box .arrow { -fx-background-color: " + appSettings.getTextColor() + "; }\n" +
                            ".color-picker { -fx-background-color: " + appSettings.getInnerBgColor() + "; -fx-border-color: " + appSettings.getAccentColor() + "; -fx-border-radius: 4px; -fx-background-radius: 4px; }\n" +
                            ".color-picker .color-picker-label { -fx-text-fill: " + appSettings.getTextColor() + "; }\n";
            Path tempCss = Files.createTempFile("mc_launcher_theme_", ".css");
            tempCss.toFile().deleteOnExit();
            Files.writeString(tempCss, css);

            stylesheets.removeIf(s -> s.contains("mc_launcher_theme_"));
            stylesheets.add(tempCss.toUri().toString());
        } catch (IOException ignored) {}
    }
}