package com.servermanager;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;

/**
 * GUI for handling server stuff.
 */
public class ServerManagerGUI extends Application{

    private ListView<String> serverListView;
    private Button launchButton;
    private Button safeStopButton;
    private Button forceStopButton;
    private Label statusLabel;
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
        statusLabel.setStyle("-fx-font-weight: bold;");

        launchButton = new Button("Launch the Server");
        launchButton.setMaxWidth(Double.MAX_VALUE);

        safeStopButton = new Button("Stop Server");
        safeStopButton.setMaxWidth(Double.MAX_VALUE);
        safeStopButton.setDisable(true);

        forceStopButton = new Button("Force Stop Server");
        forceStopButton.setMaxWidth(Double.MAX_VALUE);
        forceStopButton.setDisable(true);

        controlPanel.getChildren().addAll(statusLabel, launchButton, safeStopButton, forceStopButton);

        // --- Center Panel: A Real Terminal Like Console ---
        consoleArea = new TextArea();
        consoleArea.setEditable(false);
        consoleArea.setWrapText(true);
        consoleArea.setPromptText("Server logs will display here...");

        // --- Layout Composition ---
        BorderPane root = new BorderPane();
        root.setLeft(serverListView);
        root.setCenter(consoleArea);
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
        root.setStyle(darkGreenBackground);
        controlPanel.setStyle(darkGreenBackground);
        serverListView.setStyle(darkGreenBackground);
        consoleArea.setStyle(listAndConsoleStyle);
        launchButton.setStyle(buttonStyle);
        safeStopButton.setStyle(buttonStyle);
        forceStopButton.setStyle(buttonStyle);

        // --- Single-Server Enforcement Listeners ---
        serverListView.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                if (activeServer != null) {
                    launchButton.setDisable(true);
                    boolean matchesActive = newVal.equals(activeServerName);
                    safeStopButton.setDisable(!matchesActive);
                    forceStopButton.setDisable(!matchesActive);
                } else {
                    launchButton.setDisable(false);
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

}