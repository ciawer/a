package ru.onhcet.prefixes;

import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class OnhcetPrefixes extends JavaPlugin implements CommandExecutor, TabCompleter, Listener {

    private File dataFile;
    private FileConfiguration dataConfig;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();
    private final Pattern hexPattern = Pattern.compile("&#([A-Fa-f0-9]{6})");

    private static final String SERVER_PREFIX = "<gradient:#FF1E1E:#FFFFFF><b>ONHCET SMP</b></gradient> <dark_gray>»</dark_gray> ";

    @Override
    public void onEnable() {
        setupStorage();
        if (getCommand("prefix") != null) {
            getCommand("prefix").setExecutor(this);
            getCommand("prefix").setTabCompleter(this);
        }
        getServer().getPluginManager().registerEvents(this, this);

        for (Player player : Bukkit.getOnlinePlayers()) {
            applyPrefix(player);
        }
    }

    private void setupStorage() {
        if (!getDataFolder().exists()) {
            getDataFolder().mkdirs();
        }
        dataFile = new File(getDataFolder(), "prefixes.yml");
        if (!dataFile.exists()) {
            try {
                dataFile.createNewFile();
            } catch (IOException e) {
                getLogger().severe("Не удалось создать prefixes.yml: " + e.getMessage());
            }
        }
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);
    }

    private void saveStorage() {
        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            getLogger().severe("Не удалось сохранить prefixes.yml: " + e.getMessage());
        }
    }

    private Component parseColors(String input) {
        if (input == null || input.isEmpty()) {
            return Component.empty();
        }
        Matcher matcher = hexPattern.matcher(input);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            matcher.appendReplacement(sb, "<#" + matcher.group(1) + ">");
        }
        matcher.appendTail(sb);
        String formatted = sb.toString();

        if (formatted.contains("&") && !formatted.contains("<")) {
            return LegacyComponentSerializer.legacyAmpersand().deserialize(formatted);
        }
        formatted = formatted
                .replace("&0", "<black>").replace("&1", "<dark_blue>")
                .replace("&2", "<dark_green>").replace("&3", "<dark_aqua>")
                .replace("&4", "<dark_red>").replace("&5", "<dark_purple>")
                .replace("&6", "<gold>").replace("&7", "<gray>")
                .replace("&8", "<dark_gray>").replace("&9", "<blue>")
                .replace("&a", "<green>").replace("&b", "<aqua>")
                .replace("&c", "<red>").replace("&d", "<light_purple>")
                .replace("&e", "<yellow>").replace("&f", "<white>")
                .replace("&l", "<b>").replace("&o", "<i>")
                .replace("&n", "<u>").replace("&m", "<st>")
                .replace("&k", "<obf>").replace("&r", "<reset>");

        return miniMessage.deserialize(formatted);
    }

    private String getRawPrefix(UUID uuid) {
        return dataConfig.getString("players." + uuid.toString(), "");
    }

    public void applyPrefix(Player player) {
        String rawPrefix = getRawPrefix(player.getUniqueId());
        Component prefixComponent = parseColors(rawPrefix);

        if (rawPrefix.isEmpty()) {
            player.playerListName(Component.text(player.getName()));
        } else {
            player.playerListName(prefixComponent.append(Component.text(player.getName())));
        }

        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        String teamName = "onhcet_" + player.getName();
        if (teamName.length() > 16) {
            teamName = teamName.substring(0, 16);
        }

        Team team = scoreboard.getTeam(teamName);
        if (team == null) {
            team = scoreboard.registerNewTeam(teamName);
        }

        team.prefix(prefixComponent);
        if (!team.hasEntry(player.getName())) {
            team.addEntry(player.getName());
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        applyPrefix(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        String rawPrefix = getRawPrefix(player.getUniqueId());
        Component prefixComponent = parseColors(rawPrefix);

        event.renderer(ChatRenderer.viewerUnaware((source, sourceDisplayName, message) ->
                prefixComponent
                        .append(Component.text(source.getName()).color(NamedTextColor.WHITE))
                        .append(miniMessage.deserialize(" <dark_gray>»</dark_gray> <white>"))
                        .append(message)
        ));
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("onhcet.prefix")) {
            sender.sendMessage(miniMessage.deserialize(SERVER_PREFIX + "<#FF3B3B>У вас нет прав на использование этой команды."));
            return true;
        }

        if (args.length < 2) {
            sender.sendMessage(miniMessage.deserialize(SERVER_PREFIX + "<white>Использование: <#FF3B3B>/prefix <ник> <префикс | clear>"));
            return true;
        }

        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            sender.sendMessage(miniMessage.deserialize(SERVER_PREFIX + "<#FF3B3B>Игрок <white>" + args[0] + " <#FF3B3B>не найден в сети."));
            return true;
        }

        String rawPrefix = String.join(" ", Arrays.copyOfRange(args, 1, args.length));

        if (rawPrefix.equalsIgnoreCase("clear") || rawPrefix.equalsIgnoreCase("remove")) {
            dataConfig.set("players." + target.getUniqueId(), null);
            saveStorage();
            applyPrefix(target);
            sender.sendMessage(miniMessage.deserialize(SERVER_PREFIX + "<white>Префикс игрока <#FF3B3B>" + target.getName() + " <white>успешно удалён."));
            return true;
        }

        if (!rawPrefix.endsWith(" ")) {
            rawPrefix += " ";
        }

        dataConfig.set("players." + target.getUniqueId(), rawPrefix);
        saveStorage();
        applyPrefix(target);

        Component preview = parseColors(rawPrefix).append(Component.text(target.getName()));
        sender.sendMessage(miniMessage.deserialize(SERVER_PREFIX + "<white>Установлен новый вид: ").append(preview));
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission("onhcet.prefix")) {
            return Collections.emptyList();
        }
        if (args.length == 1) {
            List<String> names = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase().startsWith(args[0].toLowerCase())) {
                    names.add(p.getName());
                }
            }
            return names;
        }
        if (args.length == 2) {
            return Arrays.asList("clear", "<gradient:#FF1E1E:#FFFFFF>[Глава]</gradient>", "&#FF3B3B[Игрок]");
        }
        return Collections.emptyList();
    }
}
