package com.servermanager;

import java.io.File;
import java.io.IOException;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

/**
 * GUI for handling server stuff.
 */
public class ServerManagerGUI extends Application{

    private ListView<String> serverListView;
    private Button launchButton;
    private Button safeStopButton;
    private Button forceStopButton;
    private Label statusLabel;
    private Button editConfigButton;
    private static ServerManagerGUI instance;

    private static TextArea consoleArea;

    private MinecraftServer activeServer = null;
    private String activeServerName = null;

    public static void main(String[] args) {
        launch(args);
    }

    /**
     * Posts stuff to a {@link TextArea} to act as a sort of log for yourself
     * @param message
     */
    public static void logToConsole(String message) {
        if (consoleArea != null) {
            Platform.runLater(() -> {
                consoleArea.appendText(message + "\n");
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

        // --- Left Panel: Server Directory Scan ---
        serverListView = new ListView<>();
        ObservableList<String> serverNames = FXCollections.observableArrayList();

        File masterFolder = ServerConfig.getServersFolder();
        File[] subFolders = masterFolder.listFiles(File::isDirectory);

        if (subFolders != null) {
            for (File folder : subFolders) {
                if (!folder.getName().equals("ExampleServerTemplate")) {
                    serverNames.add(folder.getName());
                }
            }
        }
        serverListView.setItems(serverNames);

        // --- Right Panel: Settings and Controls ---
        VBox controlPanel = new VBox(15);
        controlPanel.setPadding(new Insets(15));
        controlPanel.setPrefWidth(220);

        statusLabel = new Label("Status: Idle");
        statusLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #FFFFFF; -fx-font-size: 14px;");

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
        

        controlPanel.getChildren().addAll(statusLabel, launchButton, safeStopButton, forceStopButton, editConfigButton);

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
        root.setLeft(serverListView);
        root.setCenter(centerBox);
        root.setRight(controlPanel);
        BorderPane.setMargin(consoleArea, new Insets(10, 0, 10, 10));

        String darkGreenBackground = "-fx-background-color: #14532D;";
        String listAndConsoleStyle = "-fx-control-inner-background: #041408; " + // Very dark green background
                "-fx-text-fill: #4ADE80; " +                 // Neon terminal green text
                "-fx-font-family: 'Consolas', 'Courier New', monospace; " +
                "-fx-font-size: 12px;";
        String buttonStyle = "-fx-background-color: #166534; " + // Medium dark green button
                "-fx-text-fill: #FFFFFF; " +
                "-fx-font-weight: bold; " +
                "-fx-background-radius: 5px; " +
                "-fx-cursor: hand;";
        
        // --- Who says we can't have AURA? ---
        editConfigButton.setOnAction(eh -> {
            String selected = serverListView.getSelectionModel().getSelectedItem();
            if (selected == null) return;
            File serverDir = new File(ServerConfig.getServersFolder(), selected);
            try {
                ServerConfig cfg = ServerConfig.loadFromFolder(serverDir);
                Dialog<ButtonType> dialog = new Dialog<>();
                dialog.setTitle("Settings - " + selected);
                dialog.initOwner(primaryStage);
                DialogPane pane = dialog.getDialogPane();
                pane.getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
                pane.setStyle("-fx-background-color: #14532D;");
                String labelStyle = "-fx-text-fill: #FFFFFF; -fx-font-weight: bold; -fx-font-size: 12px;";
                String fieldStyle = "-fx-background-color: #041408; -fx-text-fill: #4ADE80; " +
                            "-fx-border-color: #166534; -fx-border-radius: 4px; -fx-background-radius: 4px; " +
                            "-fx-font-family: 'Consolas', monospace;";
                javafx.scene.layout.GridPane grid = new GridPane();
                grid.setHgap(10); grid.setVgap(10); grid.setPadding(new Insets(15));
                ComboBox<String> typeBox = new ComboBox<>(FXCollections.observableArrayList("VANILLA", "FABRIC", "FORGE", "NEOFORGE"));
        typeBox.setValue(cfg.getServerType());
        TextField jarField = new TextField(noNullStr(cfg.getServerJarName()));
        TextField minRamField = new TextField(noNullStr(cfg.getMinRam()));
        TextField maxRamField = new TextField(noNullStr(cfg.getMaxRam()));
        TextField javaField = new TextField(noNullStr(cfg.getJavaPath()));
        Button browseJavaBtn = new Button("Browse...");
        browseJavaBtn.setStyle(buttonStyle);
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

        for (TextField tf : new TextField[]{jarField, minRamField, maxRamField, javaField, tokenField, logsIdField, statusIdField, joinIdField, chatIdField}) {
            tf.setStyle(fieldStyle);
            tf.setPrefWidth(250);
        }

        String[] labels = {
            "Server Type:", "Server Executable Name (Including File Extension):", "Min RAM:", "Max RAM:",
            "Java Path:", "Discord Bot Token:", "Discord Logs Channel ID:", "Discord Status Channel ID",
            "Discord Join Logs Channel ID:", "Discord Chat Message Channel ID:" 
        };

        javafx.scene.Node[] controls = {
            typeBox, jarField, minRamField, maxRamField, javaBox, tokenField, logsIdField, statusIdField, joinIdField, chatIdField
        };

        for (int i = 0; i < labels.length; i++) {
            Label lbl = new Label(labels[i]);
            lbl.setStyle(labelStyle);
            grid.addRow(i, controls[i]);
        }

        pane.setContent(grid);

        Button okBtn = (Button) pane.lookupButton(ButtonType.OK);
        Button cancelBtn = (Button) pane.lookupButton(ButtonType.CANCEL);
        okBtn.setStyle(buttonStyle);
        cancelBtn.setStyle("-fx-background-color: #7F1D1D; -fx-text-fill: #FFFFFF; -fx-font-weight: bold; -fx-background-radius: 5px; -fx-cursor: hand;");
        if (dialog.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
            cfg.setServerType(typeBox.getValue());
            cfg.setServerJarName(noNullStr(jarField.getText()).trim());
            cfg.setMinRam(noNullStr(minRamField.getText()).trim());
            cfg.setMaxRam(noNullStr(maxRamField.getText()).trim());
            cfg.setJavaPath(noNullStr(javaField.getText()).trim());
            cfg.setToken(noNullStr(tokenField.getText()).trim());
            cfg.setLogsChannelId(noNullStr(logsIdField.getText()).trim());
            cfg.setStatusChannelId(noNullStr(statusIdField.getText()).trim());
            cfg.setJoinLogsChannelId(noNullStr(joinIdField.getText()).trim());
            cfg.setChatChannelId(noNullStr(chatIdField.getText()).trim());
            cfg.saveToFolder(serverDir);
        }
    }catch (Exception ex) {
        new Alert(Alert.AlertType.ERROR, "Failed to load/save config: " + ex.getMessage());
    }
        
        });

        root.setStyle(darkGreenBackground);
        controlPanel.setStyle(darkGreenBackground);
        serverListView.setStyle(darkGreenBackground);
        consoleArea.setStyle(listAndConsoleStyle);
        commandInput.setStyle(listAndConsoleStyle);
        launchButton.setStyle(buttonStyle);
        safeStopButton.setStyle(buttonStyle);
        forceStopButton.setStyle(buttonStyle);
        editConfigButton.setStyle(buttonStyle);

        // --- Single-Server Enforcement Listeners ---
        serverListView.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                if (activeServer != null) {
                    launchButton.setDisable(true);
                    editConfigButton.setDisable(true);
                    boolean matchesActive = newVal.equals(activeServerName);
                    safeStopButton.setDisable(!matchesActive);
                    forceStopButton.setDisable(!matchesActive);
                } else {
                    launchButton.setDisable(false);
                    editConfigButton.setDisable(false);
                    safeStopButton.setDisable(true);
                    forceStopButton.setDisable(true);
                    statusLabel.setText("Status: Ready");
                }
            }
        });

        launchButton.setOnAction(e -> {
            String selectedServer = serverListView.getSelectionModel().getSelectedItem();
            if (selectedServer == null || activeServer != null) return;

            File serverDir = new File(ServerConfig.getServersFolder(), selectedServer);
            try {
                ServerConfig config = ServerConfig.loadFromFolder(serverDir);
                activeServer = new MinecraftServer(config);
                activeServerName = selectedServer;

                consoleArea.clear();
                consoleArea.appendText("=== Booting " + selectedServer + " ===\n");

                launchButton.setDisable(true);
                forceStopButton.setDisable(false);
                serverListView.setDisable(true);
                statusLabel.setText("Status: Booting...");

                activeServer.start(() -> {
                    Platform.runLater(() -> {
                        activeServer = null;
                        activeServerName = null;

                        serverListView.setDisable(false);
                        launchButton.setDisable(false);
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

        primaryStage.setScene(new Scene(root, 850, 450));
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
                shutdownWatcher.join(5000);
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

    private String noNullStr(String val) {
        return val != null ? val : "";
    }
}