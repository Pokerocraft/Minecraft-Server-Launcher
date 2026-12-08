package com.servermanager;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;

public class LauncherSettings {
    /**Preset Name */
    private String preset = "Terminal-ish Green";
    /**Hex Value of the Primary Background */
    private String bgColor = "#14532D";
    /**Hex Value of the inner Background Color, aka the Modpack List and the Console */
    private String innerBgColor = "#041408";
    /**The Colors for Buttons and Borders */
    private String accentColor = "#166534";
    /**Console Text Color */
    private String textColor = "#4ADE80";

    /**
     * Load Launcher Settings
     * @return Returns the Settings of the Launcher loaded from a JSON file
     */
    public static LauncherSettings load() {
        File file = new File(ServerConfig.getServersFolder(), "launcher_settings.json");
        if (!file.exists()) {
            LauncherSettings defaults = new LauncherSettings();
            defaults.save();
            return defaults;
        }
        try (FileReader reader = new FileReader(file)) {
            LauncherSettings loaded = new Gson().fromJson(reader, LauncherSettings.class);
            return loaded != null ? loaded : new LauncherSettings();
        } catch (IOException e) {
            return new LauncherSettings();
        }
    }

    /**
     * Save Launcher Settings into a JSON file
     */
    public void save() {
        File file = new File(ServerConfig.getServersFolder(), "launcher_settings.json");
        try (FileWriter writer = new FileWriter(file)) {
            new GsonBuilder().setPrettyPrinting().create().toJson(this, writer);
        } catch (IOException e) {
            System.err.println("[Launcher] Failed to save launcher_settings.json: " + e.getMessage());
        }
    }

    //Getters and Setters
    public String getPreset() { return preset;}
    public void setPreset(String preset){ this.preset = preset; }
    public String getBgColor() { return bgColor; }
    public void setBgColor(String bgColor) {this.bgColor = bgColor;}
    public String getInnerBgColor() {return innerBgColor;}
    public void setInnerBgColor(String innerBgColor) {this.innerBgColor = innerBgColor;}
    public String getAccentColor() {return accentColor;}
    public void setAccentColor(String accentColor){this.accentColor = accentColor;}
    public String getTextColor(){return textColor;}
    public void setTextColor(String textColor){this.textColor = textColor;}
}
