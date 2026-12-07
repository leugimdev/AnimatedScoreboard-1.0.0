package com.leugim.scoreboard;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ScoreboardAnimada extends JavaPlugin implements Listener {
    private final Map<UUID, Scoreboard> boards = new HashMap<>();
    private List<String> titles;
    private List<String> lines;
    private BukkitTask task;
    private int frame;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this, this);
        loadSettings();
        for (Player player : Bukkit.getOnlinePlayers()) {
            createBoard(player);
        }
        startAnimation();
    }

    @Override
    public void onDisable() {
        if (task != null) {
            task.cancel();
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            Scoreboard board = boards.get(player.getUniqueId());
            if (board != null && player.getScoreboard() == board) {
                player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
            }
        }
        boards.clear();
    }

    private void loadSettings() {
        titles = new ArrayList<>(getConfig().getStringList("titulos"));
        if (titles.isEmpty()) {
            titles.add("&b&lSERVIDOR");
        }
        lines = new ArrayList<>(getConfig().getStringList("linhas"));
        if (lines.size() > 15) {
            getLogger().warning("O placar suporta apenas 15 linhas; as demais serão ignoradas.");
            lines = new ArrayList<>(lines.subList(0, 15));
        }
        frame = 0;
    }

    private void startAnimation() {
        if (task != null) {
            task.cancel();
        }
        long interval = Math.max(1L, getConfig().getLong("intervalo", 10L));
        task = Bukkit.getScheduler().runTaskTimer(this, new Runnable() {
            @Override
            public void run() {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    updateBoard(player);
                }
                frame = (frame + 1) % titles.size();
            }
        }, 0L, interval);
    }

    private void createBoard(Player player) {
        Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective objective = board.registerNewObjective("animated", "dummy");
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        for (int i = 0; i < lines.size(); i++) {
            String entry = ChatColor.values()[i].toString();
            Team team = board.registerNewTeam("line" + i);
            team.addEntry(entry);
            objective.getScore(entry).setScore(lines.size() - i);
        }
        boards.put(player.getUniqueId(), board);
        player.setScoreboard(board);
        updateBoard(player);
    }

    private void updateBoard(Player player) {
        Scoreboard board = boards.get(player.getUniqueId());
        if (board == null) {
            return;
        }
        Objective objective = board.getObjective("animated");
        objective.setDisplayName(limit(color(replace(titles.get(frame), player)), 32));
        for (int i = 0; i < lines.size(); i++) {
            String text = color(replace(lines.get(i), player));
            String prefix = limit(text, 16);
            String remaining = text.substring(prefix.length());
            String suffix = remaining.isEmpty() ? "" : ChatColor.getLastColors(prefix) + remaining;
            Team team = board.getTeam("line" + i);
            team.setPrefix(prefix);
            team.setSuffix(limit(suffix, 16));
        }
    }

    private String replace(String text, Player player) {
        return text.replace("{player}", player.getName())
                .replace("{online}", String.valueOf(Bukkit.getOnlinePlayers().size()))
                .replace("{max}", String.valueOf(Bukkit.getMaxPlayers()))
                .replace("{world}", player.getWorld().getName());
    }

    private String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }

    private String limit(String text, int max) {
        if (text.length() <= max) {
            return text;
        }
        int end = max;
        if (text.charAt(end - 1) == ChatColor.COLOR_CHAR) {
            end--;
        }
        return text.substring(0, end);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        createBoard(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        boards.remove(event.getPlayer().getUniqueId());
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length != 1 || !args[0].equalsIgnoreCase("reload")) {
            sender.sendMessage(ChatColor.RED + "Use /" + label + " reload");
            return true;
        }
        if (!sender.hasPermission("scoreboardanimada.admin")) {
            sender.sendMessage(ChatColor.RED + "Você não tem permissão para executar este comando.");
            return true;
        }
        reloadConfig();
        loadSettings();
        for (Player player : Bukkit.getOnlinePlayers()) {
            createBoard(player);
        }
        startAnimation();
        sender.sendMessage(ChatColor.GREEN + "Configuração do placar recarregada.");
        return true;
    }
}