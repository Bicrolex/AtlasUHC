package com.roccolanciotti.uhc.hud;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameManager;
import com.roccolanciotti.uhc.game.GameState;
import com.roccolanciotti.uhc.game.PlayerData;
import com.roccolanciotti.uhc.settings.GameSettings;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.team.Team;
import com.roccolanciotti.uhc.util.HudHelper;
import com.roccolanciotti.uhc.util.Text;
import io.papermc.paper.scoreboard.numbers.NumberFormat;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;

/**
 * Scoreboard lateral personalizada, definida en plugins/UHC/scoreboards.json
 * (secciones lobby, game, game-episode y end). Ocupa el lugar de la scoreboard
 * clásica del plugin; con scoreboard.custom: false en config.yml vuelve la clásica.
 */
public final class CustomScoreboard {
   private static final String OBJ = "uhc_custom";
   private static final Pattern TEAM_TAG = Pattern.compile("<team:'([^']*)':'([^']*)':'([^']*)'>");
   private final UHCPlugin plugin;
   private static final int DEFAULTS_VERSION = 3;
   private final Map<String, Layout> layouts = new HashMap<>();
   private List<String> tabHeader = new ArrayList<>();
   private List<String> tabFooter = new ArrayList<>();
   private String ip = "";
   private final Map<UUID, List<String>> lastLines = new HashMap<>();
   private final Map<UUID, String> lastTitle = new HashMap<>();
   private BukkitTask task;
   private long frame;

   private static final class Title {
      String text = "<bold>UHC";
      boolean animated;
      List<String> colors = List.of("gold", "yellow");
      int steps = 25;
   }

   private static final class Layout {
      Title title = new Title();
      List<String> lines = new ArrayList<>();
      String healthDisplay = "  → <white><player-name>: <red><player-health><status-symbol>";
      int maxHealth = 4;
      boolean skipDead = true;
      Map<String, String> symbols = new HashMap<>(Map.of("alive", "❤", "dead", "<gray>☠", "disconnected", "<#DBDBDB>🔌"));
   }

   public CustomScoreboard(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   public String ip() {
      return this.ip;
   }

   public boolean enabled() {
      return this.plugin.getConfig().getBoolean("scoreboard.custom", true) && !this.layouts.isEmpty();
   }

   // --------------------------------------------------------------- carga

   public void load() {
      this.layouts.clear();
      this.lastLines.clear();
      this.lastTitle.clear();
      File f = new File(this.plugin.getDataFolder(), "scoreboards.json");
      if (!f.exists()) {
         this.plugin.saveResource("scoreboards.json", false);
      } else {
         this.upgrade(f);
      }

      this.tabHeader = new ArrayList<>();
      this.tabFooter = new ArrayList<>();
      try (InputStreamReader r = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
         JsonObject root = JsonParser.parseReader(r).getAsJsonObject();
         this.ip = root.has("ip") ? root.get("ip").getAsString() : "";
         for (String key : root.keySet()) {
            if (key.equals("tab") && root.get(key).isJsonObject()) {
               JsonObject tab = root.getAsJsonObject("tab");
               if (tab.has("header")) {
                  tab.getAsJsonArray("header").forEach(e -> this.tabHeader.add(e.getAsString()));
               }

               if (tab.has("footer")) {
                  tab.getAsJsonArray("footer").forEach(e -> this.tabFooter.add(e.getAsString()));
               }
            } else if (root.get(key).isJsonObject()) {
               this.layouts.put(key, parse(root.getAsJsonObject(key)));
            }
         }
      } catch (Exception ex) {
         this.plugin.getLogger().warning("No se pudo leer scoreboards.json (se usa la scoreboard clásica): " + ex.getMessage());
         this.layouts.clear();
      }
   }

   /** Si el scoreboards.json del servidor es de una versión vieja, se guarda una copia y se pone el nuevo. */
   private void upgrade(File f) {
      int have = 0;
      try (InputStreamReader r = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
         JsonObject root = JsonParser.parseReader(r).getAsJsonObject();
         have = root.has("version") ? root.get("version").getAsInt() : 0;
      } catch (Exception ignored) {
      }

      if (have < DEFAULTS_VERSION) {
         File backup = new File(f.getParentFile(), "scoreboards.json.v" + have + ".bak");
         if (backup.exists()) {
            backup.delete();
         }

         if (f.renameTo(backup)) {
            this.plugin.saveResource("scoreboards.json", true);
            this.plugin.getLogger().warning("scoreboards.json se actualizó al diseño nuevo; el anterior quedó en " + backup.getName());
         }
      }
   }

   /** Encabezado y pie del TAB (sección "tab" de scoreboards.json). */
   private void tab() {
      if (!this.enabled() || this.tabHeader.isEmpty() && this.tabFooter.isEmpty()) {
         return;
      }

      for (Player p : Bukkit.getOnlinePlayers()) {
         try {
            Component h = this.joinTab(p, this.tabHeader);
            Component f = this.joinTab(p, this.tabFooter);
            Component[] last = this.lastTab.get(p.getUniqueId());
            if (last == null || !last[0].equals(h) || !last[1].equals(f)) {
               // Solo se manda si cambió (antes se reenviaba a todos cada segundo)
               this.lastTab.put(p.getUniqueId(), new Component[]{h, f});
               p.sendPlayerListHeaderAndFooter(h, f);
            }
         } catch (RuntimeException ignored) {
         }
      }

      this.lastTab.keySet().removeIf(u -> Bukkit.getPlayer(u) == null);
   }

   private final java.util.Map<java.util.UUID, Component[]> lastTab = new java.util.HashMap<>();

   private Component joinTab(Player p, List<String> lines) {
      String host = this.plugin.game().hostName() != null ? this.plugin.game().hostName() : this.plugin.messages().raw("hud.no-host");
      List<String> filled = new ArrayList<>();
      for (String l : lines) {
         filled.add(l.replace("<online-players>", String.valueOf(Bukkit.getOnlinePlayers().size()))
            .replace("<max-players>", String.valueOf(Bukkit.getMaxPlayers()))
            .replace("<game-host>", host)
            .replace("<ping>", String.valueOf(p.getPing()))
            .replace("<ip>", this.ip)
            .replace("<alive-players>", String.valueOf(this.plugin.game().aliveCount()))
            .replace("<game-time>", hms(this.plugin.game().elapsed())));
      }

      return Text.parse(String.join("<reset>\n", filled));
   }

   private static Layout parse(JsonObject o) {
      Layout l = new Layout();
      if (o.has("title")) {
         JsonElement t = o.get("title");
         if (t.isJsonPrimitive()) {
            l.title.text = t.getAsString();
         } else {
            JsonObject to = t.getAsJsonObject();
            if (to.has("title")) {
               l.title.text = to.get("title").getAsString();
            }

            if (to.has("animated")) {
               l.title.animated = to.get("animated").getAsBoolean();
            }

            if (to.has("steps")) {
               l.title.steps = Math.max(2, to.get("steps").getAsInt());
            }

            if (to.has("colors") && to.get("colors").isJsonArray()) {
               List<String> c = new ArrayList<>();
               for (JsonElement e : to.getAsJsonArray("colors")) {
                  c.add(e.getAsString());
               }

               if (c.size() >= 2) {
                  l.title.colors = c;
               }
            }
         }
      }

      if (o.has("lines") && o.get("lines").isJsonArray()) {
         JsonArray arr = o.getAsJsonArray("lines");
         for (JsonElement e : arr) {
            String line = e.getAsString();
            // limpieza de una comilla suelta al final (error típico al editar el JSON)
            if (line.endsWith("\"") && (line.length() - line.replace("\"", "").length()) % 2 == 1) {
               line = line.substring(0, line.length() - 1);
            }

            l.lines.add(line);
         }
      }

      if (o.has("player-health-display")) {
         l.healthDisplay = o.get("player-health-display").getAsString();
      }

      if (o.has("max-players-health-to-display")) {
         l.maxHealth = Math.max(0, o.get("max-players-health-to-display").getAsInt());
      }

      if (o.has("skip-dead-players")) {
         l.skipDead = o.get("skip-dead-players").getAsBoolean();
      }

      if (o.has("symbols") && o.get("symbols").isJsonObject()) {
         JsonObject s = o.getAsJsonObject("symbols");
         for (String k : s.keySet()) {
            l.symbols.put(k, s.get(k).getAsString());
         }
      }

      return l;
   }

   // --------------------------------------------------------------- ciclo

   public void start() {
      this.load();
      if (this.task == null) {
         this.task = Bukkit.getScheduler().runTaskTimer(this.plugin, this::tick, 20L, 2L);
      }
   }

   public void stop() {
      if (this.task != null) {
         this.task.cancel();
         this.task = null;
      }
   }

   private void tick() {
      this.frame++;
      boolean on = this.enabled();
      boolean linesNow = this.frame % 5L == 0L;
      for (Player p : Bukkit.getOnlinePlayers()) {
         try {
            this.tickPlayer(p, on, linesNow);
         } catch (RuntimeException ex) {
            if (!this.errorLogged) {
               this.errorLogged = true;
               this.plugin.getLogger().log(java.util.logging.Level.WARNING, "Error en la scoreboard personalizada", ex);
            }
         }
      }

      if (this.frame % 10L == 0L) {
         this.tab();
      }
   }

   private boolean errorLogged;

   private void tickPlayer(Player p, boolean on, boolean linesNow) {
      {
         Scoreboard sb = p.getScoreboard();
         if (sb == Bukkit.getScoreboardManager().getMainScoreboard()) {
            return;
         }

         Objective obj = sb.getObjective(OBJ);
         if (!on) {
            if (obj != null) {
               obj.unregister();
               Objective classic = sb.getObjective("uhc_side");
               if (classic != null) {
                  classic.setDisplaySlot(DisplaySlot.SIDEBAR);
               }
            }

            return;
         }

         boolean fresh = false;
         if (obj == null) {
            obj = sb.registerNewObjective(OBJ, Criteria.DUMMY, Component.text(" "));
            obj.numberFormat(NumberFormat.blank());
            this.lastLines.remove(p.getUniqueId());
            this.lastTitle.remove(p.getUniqueId());
            fresh = true;
         }

         if (obj.getDisplaySlot() != DisplaySlot.SIDEBAR) {
            obj.setDisplaySlot(DisplaySlot.SIDEBAR);
         }

         Layout layout = this.layoutFor(this.plugin.game().state());
         if (layout == null) {
            return;
         }

         String title = this.title(layout);
         if (!title.equals(this.lastTitle.get(p.getUniqueId()))) {
            this.lastTitle.put(p.getUniqueId(), title);
            obj.displayName(Text.parse(title));
         }

         if (linesNow || fresh) {
            this.renderLines(p, sb, obj, layout);
         }
      }
   }

   private Layout layoutFor(GameState state) {
      if (state == GameState.LOBBY) {
         return this.layouts.get("lobby");
      } else if (state == GameState.FINISHED) {
         Layout end = this.layouts.get("end");
         return end != null ? end : this.layouts.get("game");
      } else {
         int ep = this.plugin.getConfig().getInt("scoreboard.episode-minutes", 0);
         Layout l = ep > 0 ? this.layouts.get("game-episode") : null;
         return l != null ? l : this.layouts.get("game");
      }
   }

   private String title(Layout l) {
      if (!l.title.animated) {
         return l.title.text;
      } else {
         int steps = l.title.steps;
         long k = this.frame % (steps * 2L);
         double pos = k < steps ? (double)k / steps : (double)(steps * 2L - k) / steps;
         double phase = Math.max(-1.0, Math.min(1.0, pos * 2.0 - 1.0));
         return "<gradient:" + String.join(":", l.title.colors) + ":" + String.format(Locale.ROOT, "%.2f", phase) + ">" + l.title.text + "</gradient>";
      }
   }

   private static final String CODES = "0123456789abcdef";

   /** Entrada invisible y única para la línea i (funciona en todas las versiones de cliente). */
   private static String entry(int i) {
      return "\u00a7" + CODES.charAt(i % 16) + "\u00a7r";
   }

   private void renderLines(Player p, Scoreboard sb, Objective obj, Layout layout) {
      List<String> lines = this.build(p, layout);
      // máximo 15 líneas: se sacan líneas vacías desde abajo y, si hace falta, se corta
      for (int i = lines.size() - 1; lines.size() > 15 && i >= 0; i--) {
         if (lines.get(i).trim().isEmpty()) {
            lines.remove(i);
         }
      }

      while (lines.size() > 15) {
         lines.remove(lines.size() - 1);
      }

      List<String> prev = this.lastLines.get(p.getUniqueId());
      int n = lines.size();
      for (int i = 0; i < n; i++) {
         String entry = entry(i);
         org.bukkit.scoreboard.Team line = sb.getTeam("uhcsb_" + i);
         boolean created = false;
         if (line == null) {
            line = sb.registerNewTeam("uhcsb_" + i);
            created = true;
         }

         if (!line.hasEntry(entry)) {
            line.addEntry(entry);
         }

         Score score = obj.getScore(entry);
         if (created || prev == null || i >= prev.size() || !prev.get(i).equals(lines.get(i)) || score.getScore() != n - i) {
            String raw = lines.get(i);
            line.prefix(raw.isEmpty() ? Component.empty() : Text.parse(raw));
            score.setScore(n - i);
         }
      }

      for (int i = n; i < 16; i++) {
         if (obj.getScore(entry(i)).isScoreSet()) {
            sb.resetScores(entry(i));
         }
      }

      this.lastLines.put(p.getUniqueId(), lines);
   }

   // -------------------------------------------------------- placeholders

   private List<String> build(Player viewer, Layout layout) {
      GameManager g = this.plugin.game();
      GameSettings s = g.settings();
      Map<String, String> ph = new HashMap<>();
      ph.put("online-players", String.valueOf(Bukkit.getOnlinePlayers().size()));
      ph.put("max-players", String.valueOf(Bukkit.getMaxPlayers()));
      ph.put("game-host", g.hostName() != null ? g.hostName() : this.plugin.messages().raw("hud.no-host"));
      ph.put("game-state", this.plugin.messages().raw("phase." + g.state().name().toLowerCase(Locale.ROOT)));
      ph.put("remaining-state-time", this.remaining(g, s));
      ph.put("world-border", String.valueOf((int)Math.round(this.plugin.border().diameter() / 2.0)));
      ph.put("border-diameter", String.valueOf((int)this.plugin.border().diameter()));
      ph.put("game-time", hms(g.elapsed()));
      ph.put("alive-players", String.valueOf(g.aliveCount()));
      ph.put("ip", this.ip);
      ph.put("ping", String.valueOf(viewer.getPing()));
      PlayerData own = g.data(viewer.getUniqueId());
      ph.put("player-kills", String.valueOf(own == null ? 0 : own.kills()));
      ph.put("pvp-damage", String.format(Locale.ROOT, "%.1f", this.plugin.scenarios().damageTracker().dealt(viewer.getUniqueId()) / 2.0));
      ph.put("player-name", viewer.getName());
      int epMin = this.plugin.getConfig().getInt("scoreboard.episode-minutes", 0);
      if (epMin > 0) {
         long len = epMin * 60L;
         ph.put("episode", String.valueOf(g.elapsed() / len + 1L));
         ph.put("episode-time", Text.time(g.elapsed() % len));
      } else {
         ph.put("episode", "1");
         ph.put("episode-time", Text.time(g.elapsed()));
      }

      com.roccolanciotti.uhc.game.IronmanService iron = this.plugin.ironman();
      String none = this.plugin.messages().raw("scoreboard.none");
      ph.put("ironman", iron != null && iron.ironmanName() != null ? iron.ironmanName() : none);
      ph.put("paperman", iron != null && iron.papermanName() != null ? iron.papermanName() : none);
      List<PlayerData> top = g.topKills(1);
      ph.put("top-kills", top.isEmpty() || top.get(0).kills() <= 0 ? none : top.get(0).name() + " (" + top.get(0).kills() + ")");
      ph.put("winner-team", this.winner(g, none));
      Team team = this.plugin.teams().teamOf(viewer.getUniqueId());
      // En FFA cada jugador está solo: no se muestra "equipo" (se ve como FFA)
      boolean ffa = g.settings().choice(com.roccolanciotti.uhc.settings.Options.TEAM_MODE).equals("FFA");
      if (ffa && (team == null || team.size() <= 1)) {
         team = null;
      }

      List<String> out = new ArrayList<>();
      for (String line : layout.lines) {
         if (line.contains("<team-status>")) {
            List<String> status = this.teamStatus(viewer, team, layout);
            String before = line.substring(0, line.indexOf("<team-status>"));
            String after = line.substring(line.indexOf("<team-status>") + "<team-status>".length());
            if (status.isEmpty()) {
               out.add(this.fill(before + after, ph, team));
            } else {
               for (String st : status) {
                  out.add(this.fill(before + st + after, ph, team));
               }
            }
         } else {
            out.add(this.fill(line, ph, team));
         }
      }

      this.addDamageLines(viewer, layout, out);
      return out;
   }

   /** Con Damage Surge o PvP Rewards activos, el scoreboard de la partida muestra tu daño PvP (y el próximo Surge). */
   private void addDamageLines(Player viewer, Layout layout, List<String> out) {
      GameManager g = this.plugin.game();
      com.roccolanciotti.uhc.scenario.ScenarioManager sm = this.plugin.scenarios();
      boolean surge = sm.isEnabled("damage-surge");
      if (!g.state().running() || !(surge || sm.isEnabled("pvp-rewards")) || !g.isAlive(viewer.getUniqueId()) || out.isEmpty()) {
         return;
      }

      for (String l : layout.lines) {
         if (l.contains("<pvp-damage>")) {
            return;
         }
      }

      List<String> add = new ArrayList<>();
      add.add(" <#FF5555>⚔ Daño PvP: <white>" + String.format(Locale.ROOT, "%.1f", sm.damageTracker().dealt(viewer.getUniqueId()) / 2.0) + "❤");
      if (surge) {
         com.roccolanciotti.uhc.scenario.impl.DamageSurge ds = (com.roccolanciotti.uhc.scenario.impl.DamageSurge)sm.get("damage-surge");
         long left = ds.secondsLeft();
         boolean next = ds.nextTargets().contains(viewer.getUniqueId());
         add.add(" <white>→ Surge: " + (left < 0L ? "<gray>esperando" : (next ? "<red>" : "<white>") + left + "s" + (next ? " ⚠" : "")));
      }

      add.add("");
      out.addAll(out.size() - 1, add);
   }

   private String fill(String line, Map<String, String> ph, Team team) {
      Matcher m = TEAM_TAG.matcher(line);
      StringBuilder sb = new StringBuilder();
      while (m.find()) {
         String rep;
         if (team != null) {
            int alive = 0;
            for (UUID u : team.members()) {
               if (this.plugin.game().isAlive(u)) {
                  alive++;
               }
            }

            rep = m.group(2).replace("<alive>", String.valueOf(alive)).replace("<members>", String.valueOf(team.size()));
         } else if (this.plugin.game().settings().choice(com.roccolanciotti.uhc.settings.Options.TEAM_MODE).equals("FFA")) {
            rep = this.plugin.messages().raw("scoreboard.ffa");
         } else {
            rep = m.group(3);
         }

         m.appendReplacement(sb, Matcher.quoteReplacement(rep));
      }

      m.appendTail(sb);
      String result = sb.toString();
      for (Map.Entry<String, String> e : ph.entrySet()) {
         result = result.replace("<" + e.getKey() + ">", e.getValue());
      }

      return result;
   }

   private List<String> teamStatus(Player viewer, Team team, Layout layout) {
      List<String> out = new ArrayList<>();
      if (team == null || layout.maxHealth <= 0) {
         return out;
      } else {
         for (UUID u : team.members()) {
            if (out.size() >= layout.maxHealth) {
               break;
            }

            if (u.equals(viewer.getUniqueId())) {
               continue;
            }

            PlayerData d = this.plugin.game().data(u);
            boolean alive = this.plugin.game().isAlive(u);
            if (!alive && layout.skipDead && this.plugin.game().state() != GameState.LOBBY) {
               continue;
            }

            Player online = Bukkit.getPlayer(u);
            String name = online != null ? online.getName() : (d != null ? d.name() : "?");
            String symbol;
            String health;
            if (!alive && this.plugin.game().state().running()) {
               symbol = layout.symbols.getOrDefault("dead", "☠");
               health = "0";
            } else if (online == null) {
               symbol = layout.symbols.getOrDefault("disconnected", "🔌");
               health = "?";
            } else {
               symbol = layout.symbols.getOrDefault("alive", "❤");
               double hearts = HudHelper.displayHealth(online) / 2.0;
               health = hearts == Math.rint(hearts) ? String.valueOf((long)hearts) : String.format(Locale.ROOT, "%.1f", hearts);
            }

            out.add(layout.healthDisplay.replace("<player-name>", name).replace("<player-health>", health).replace("<status-symbol>", symbol));
         }

         return out;
      }
   }

   private static String hms(long seconds) {
      long v = Math.max(0L, seconds);
      return String.format(Locale.ROOT, "%02d:%02d:%02d", v / 3600L, v % 3600L / 60L, v % 60L);
   }

   private String remaining(GameManager g, GameSettings s) {
      GameState st = g.state();
      com.roccolanciotti.uhc.util.Messages m = this.plugin.messages();
      if (st == GameState.LOBBY) {
         return m.raw("scoreboard.remaining.lobby");
      } else if (st == GameState.SCATTERING || st == GameState.FROZEN) {
         return m.raw("scoreboard.remaining.preparing");
      } else if (st == GameState.FINISHED) {
         return m.raw("scoreboard.remaining.finished");
      } else if (g.paused()) {
         return m.raw("scoreboard.remaining.paused");
      } else {
         long now = g.elapsed();
         long pvp = s.integer(Options.PVP_TIME);
         long meetup = s.integer(Options.MEETUP_TIME);
         if (now < pvp && !g.hasFired("pvp")) {
            return hms(pvp - now);
         } else if (now < meetup && !g.hasFired("meetup")) {
            return hms(meetup - now);
         } else if (!this.plugin.border().closed() && s.choice(Options.MEETUP_MODE).equals("GRADUAL")) {
            double speed = com.roccolanciotti.uhc.game.BorderService.gradualSpeed(s);
            return hms(Math.round((this.plugin.border().diameter() - s.integer(Options.BORDER_FINAL)) / speed));
         } else {
            return m.raw("scoreboard.remaining.border-closed");
         }
      }
   }

   private String winner(GameManager g, String none) {
      if (g.state() != GameState.FINISHED) {
         return none;
      } else {
         List<String> names = new ArrayList<>();
         Team t = null;
         for (PlayerData d : g.participants()) {
            if (d.alive()) {
               names.add(d.name());
               if (t == null) {
                  t = this.plugin.teams().teamOf(d.uuid());
               }
            }
         }

         if (names.isEmpty()) {
            return none;
         } else {
            return t != null && t.size() > 1 ? t.name() : String.join(", ", names);
         }
      }
   }
}
