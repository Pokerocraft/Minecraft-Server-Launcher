package com.servermanager;

import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Activity;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.requests.GatewayIntent;

/**
 * The primary backend for allowing you to use Discord in case you have admins for your server
 */
public class DiscordBot extends ListenerAdapter{
    private final ServerConfig config;
    private final MinecraftServer server;
    private JDA jda;
    private ScheduledExecutorService logScheduler;
    private final ConcurrentLinkedQueue<String> logQueue = new ConcurrentLinkedQueue<>();

    public DiscordBot(ServerConfig config, MinecraftServer server) {
        this.config = config;
        this.server = server;
    }

    /**
     * Initializes the JDA client asynchronously using the server's specific token.
     * @throws Exception Safety thing I guess.
     */
    public void start() throws Exception {
        if (config.getToken() == null || config.getToken().startsWith("REPLACE_WITH_YOUR_")) {
            System.out.println("[Discord] Invalid or Placeholder Token Found. Skipping I guess.");
            return;
        }
        this.jda = JDABuilder.createDefault(config.getToken())
        .enableIntents(GatewayIntent.MESSAGE_CONTENT)
        .addEventListeners(this)
        .build()
        .awaitReady();

        System.out.println("[Discord] Successfully logged in as: " + jda.getSelfUser().getAsTag());
        this.logScheduler = Executors.newSingleThreadScheduledExecutor();
        this.logScheduler.scheduleAtFixedRate(this::flushLogs, 1500, 1500, TimeUnit.MILLISECONDS);
    }
    @Override
    public void onMessageReceived(MessageReceivedEvent event) {
        System.out.println("Event Detected: " + event);
        if (event.getAuthor().isBot()) return;
        String channelId = event.getChannel().getId();
        if (channelId.equals(config.getLogsChannelId())) {
            if (event.getMember() != null && event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
                String cmd = event.getMessage().getContentRaw().trim();
                if (!cmd.isEmpty()) {
                    server.sendCommand(cmd);
                    event.getMessage().addReaction(net.dv8tion.jda.api.entities.emoji.Emoji.fromUnicode("✔️")).queue();
                }
            }
        }
        else if (channelId.equals(config.getChatChannelId())) {
            String user = event.getMember() != null ? event.getMember().getEffectiveName() : event.getAuthor().getName();
            String msg = event.getMessage().getContentDisplay()
                .replace("\\", "\\\\")
                .replace("\"", "\\\"");
            if (!msg.isEmpty()) {
                String tellraw = String.format(
                    "tellraw @a [\"\",{\"text\":\"[Discord] \",\"color\":\"blue\",\"bold\":true},{\"text\":\"%s: \",\"color\":\"aqua\"},{\"text\":\"%s\",\"color\":\"white\"}]",
                user, msg
                );
                server.sendCommand(tellraw);
            }
        }
    }

    public void updatePlayerStatus(int count) {
        if (jda != null) {
            String label = config.getServerFolderName() + " | " + count +(count == 1 ? " player": " players");
            jda.getPresence().setActivity(Activity.playing(label));
        }
    }

    /**
     * Sends general console log logs to the a configured Discord Channel
     */
    public void sendConsoleLog(String message) {
        if (jda != null && config.getLogsChannelId() != null) {
            logQueue.add(message);
        }
    }

    private void flushLogs() {
        if (logQueue.isEmpty() || jda == null) return;
        StringBuilder batch = new StringBuilder();
        while (!logQueue.isEmpty()) {
            String line = logQueue.peek();
            if (batch.length() + line.length() + 10 > 1900) {
                break;
            }
            batch.append(logQueue.poll()).append("\n");
        }
        if (batch.length() > 0) {
            sendMessageToChannel(config.getLogsChannelId(), "```\n" + batch.toString() + "```");
        }
    }

    /**
     * Sends system alerts (Server Started / Server Stopped)
     */
    public void sendStatusAlert(String message) {
        sendMessageToChannel(config.getStatusChannelId(), message);
    }

    /**
     * Sends player event notifications (AKA, Player Join / Leave Logs)
     */
    public void sendPlayerAlert(String message) {
        sendMessageToChannel(config.getJoinLogsChannelId(), message);
    }

    public void sendChatMessage(String message) {
        //String safeMessage = message.replace("@everyone", "(Player tried pinging everyone");
        sendMessageToChannel(config.getChatChannelId(), message);
    }

    /**
     * Internal thread-safe helper to fetch text channels and queue delivery
     * @param channelId
     * @param text
     */
    private void sendMessageToChannel(String channelId, String text) {
        if (jda  == null || channelId == null || channelId.isEmpty() || channelId.contains("REPLACE_WITH_YOUR")) {
            return;
        }
        try {
            TextChannel channel = jda.getTextChannelById(channelId);
            if (channel != null){
                channel.sendMessage(text).queue();
            }
        } catch (Exception e) {
            System.err.println("[Discord Error] Failed to route message to channel " + channelId + " : " + e.getMessage());
        }
    }

    /**
     * Allows for a safe shutdown of the Discord Bot
     */
    public void shutdown() {
        if (jda != null){
            System.out.println("[Discord] Shutting down JDA link safely...");
            logScheduler.shutdown();
            jda.shutdown();
        }
    }
}
