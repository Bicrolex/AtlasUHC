package com.roccolanciotti.uhc.stats;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.PlayerData;
import com.roccolanciotti.uhc.util.Text;
import io.papermc.paper.connection.PlayerGameConnection;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.event.player.PlayerCustomClickEvent;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

/**
 * Estadísticas globales (stats.yml). Por jugador: kills, muertes, arma favorita, ironmans, papermans,
 * manzanas de oro consumidas y mejor compañero. Generales del server: totales, mejor dúo, récord y Top Killers. Se ven con /stats.
 * Las partidas en Modo Pruebas no cuentan.
 */
public final class StatsService implements Listener {
   public static final Key MENU = Key.key("uhc", "menu");
   public static final Key MY = Key.key("uhc", "stats");
   public static final Key TOP = Key.key("uhc", "top");
   public static final Key TOP_ELO = Key.key("uhc", "top_elo");
   public static final Key GENERAL = Key.key("uhc", "general");
   public static final Key SEARCH = Key.key("uhc", "search");
   public static final Key SEARCH_GO = Key.key("uhc", "search_go");
   private static final String VIEW = "ver/";
   private final UHCPlugin plugin;
   private final File file;
   private YamlConfiguration yaml;
   // datos de la partida en curso (se guardan solo si la partida termina y no es de prueba)
   private final Map<UUID, Integer> pDeaths = new HashMap<>();
   private final Map<UUID, Integer> pGapples = new HashMap<>();
   private final Map<UUID, Map<String, Integer>> pWeapons = new HashMap<>();
   /** Golpes dados por arma (para el "arma más usada"). */
   private final Map<UUID, Map<String, Integer>> pWeaponUse = new HashMap<>();
   /** Segundos jugados vivo en cada dimensión. */
   private final Map<UUID, Map<String, Integer>> pDims = new HashMap<>();

   public StatsService(UHCPlugin plugin) {
      this.plugin = plugin;
      this.file = new File(plugin.getDataFolder(), "stats.yml");
   }

   public void start() {
      this.yaml = YamlConfiguration.loadConfiguration(this.file);
      Bukkit.getPluginManager().registerEvents(this, this.plugin);
      Bukkit.getScheduler().runTaskTimer(this.plugin, this::trackDimensions, 100L, 100L);
      this.elo = new EloService(this.plugin, this);
      this.elo.start();
      // Las estadísticas se abren con /stats (ya no con la tecla G): se quita el datapack viejo si quedó instalado
      this.removeDatapack();
   }

   /** Cada 5 segundos suma tiempo a la dimensión donde está cada jugador vivo. */
   private void trackDimensions() {
      try {
         if (!this.plugin.game().state().running()) {
            return;
         }

         for (Player p : Bukkit.getOnlinePlayers()) {
            if (this.plugin.game().isAlive(p.getUniqueId())) {
               String dim = switch (p.getWorld().getEnvironment()) {
                  case NETHER -> "NETHER";
                  case THE_END -> "END";
                  default -> "OVERWORLD";
               };
               this.pDims.computeIfAbsent(p.getUniqueId(), k -> new HashMap<>()).merge(dim, 5, Integer::sum);
            }
         }
      } catch (Throwable ignored) {
      }
   }

   /** Cada golpe cuerpo a cuerpo o proyectil de un jugador vivo cuenta como "uso" del arma que tiene en la mano. */
   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onHit(org.bukkit.event.entity.EntityDamageByEntityEvent e) {
      Player attacker = null;
      if (e.getDamager() instanceof Player p) {
         attacker = p;
      } else if (e.getDamager() instanceof org.bukkit.entity.Projectile pr && pr.getShooter() instanceof Player p) {
         attacker = p;
      }

      if (attacker == null || !(e.getEntity() instanceof org.bukkit.entity.LivingEntity)) {
         return;
      }

      try {
         if (!this.plugin.game().state().running() || !this.plugin.game().isAlive(attacker.getUniqueId())) {
            return;
         }
      } catch (Throwable ignored) {
         return;
      }

      Material m = attacker.getInventory().getItemInMainHand().getType();
      String w = m == null || m.isAir() ? "FIST" : m.name();
      this.pWeaponUse.computeIfAbsent(attacker.getUniqueId(), k -> new HashMap<>()).merge(w, 1, Integer::sum);
   }

   // ---------------- seguimiento durante la partida ----------------

   private EloService elo;

   public EloService elo() {
      return this.elo;
   }

   public void onGameStart() {
      if (this.elo != null) {
         this.elo.onGameStart();
      }

      this.pDeaths.clear();
      this.pGapples.clear();
      this.pWeapons.clear();
      this.pWeaponUse.clear();
      this.pDims.clear();
   }

   /** Un participante murió; killer puede ser null (PvE, desconexión...). */
   public void onDeath(UUID victim, Player killer) {
      this.pDeaths.merge(victim, 1, Integer::sum);
      if (killer != null && !killer.getUniqueId().equals(victim)) {
         Material m = killer.getInventory().getItemInMainHand().getType();
         String w = m == null || m.isAir() ? "FIST" : m.name();
         this.pWeapons.computeIfAbsent(killer.getUniqueId(), k -> new HashMap<>()).merge(w, 1, Integer::sum);
      }
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onConsume(PlayerItemConsumeEvent e) {
      Material m = e.getItem().getType();
      if (m != Material.GOLDEN_APPLE && m != Material.ENCHANTED_GOLDEN_APPLE) {
         return;
      }

      try {
         if (this.plugin.game().state().running() && this.plugin.game().isAlive(e.getPlayer().getUniqueId())) {
            this.pGapples.merge(e.getPlayer().getUniqueId(), 1, Integer::sum);
         }
      } catch (Throwable ignored) {
      }
   }

   // ---------------- datos ----------------

   private ConfigurationSection sec(UUID u) {
      ConfigurationSection s = this.yaml.getConfigurationSection("players." + u);
      return s != null ? s : this.yaml.createSection("players." + u);
   }

   /** Datos crudos de stats.yml (solo leer desde el hilo principal). */
   YamlConfiguration yaml() {
      return this.yaml;
   }

   public int get(UUID u, String key) {
      return this.yaml.getInt("players." + u + "." + key, 0);
   }

   private void add(ConfigurationSection s, String key, int n) {
      if (n != 0) {
         s.set(key, s.getInt(key) + n);
      }
   }

   /** Al terminar una partida (que no sea de prueba). */
   public void recordGame(List<PlayerData> players, UUID paperman, UUID ironman) {
      Map<UUID, Integer> killsThisGame = new HashMap<>();
      for (PlayerData d : players) {
         ConfigurationSection s = this.sec(d.uuid());
         s.set("name", d.name());
         this.add(s, "games", 1);
         this.add(s, "kills", d.kills());
         this.add(s, "deaths", this.pDeaths.getOrDefault(d.uuid(), 0));
         this.add(s, "gapples", this.pGapples.getOrDefault(d.uuid(), 0));
         int dmg = (int)Math.round(this.plugin.scenarios().damageTracker().dealt(d.uuid()));
         this.add(s, "pvp-damage", dmg);
         if (dmg > s.getInt("best-damage")) {
            s.set("best-damage", dmg);
         }
         if (d.kills() > s.getInt("best-game")) {
            s.set("best-game", d.kills());
         }

         Map<String, Integer> w = this.pWeapons.get(d.uuid());
         if (w != null) {
            w.forEach((k, v) -> this.add(s, "weapons." + k, v));
         }

         Map<String, Integer> wu = this.pWeaponUse.get(d.uuid());
         if (wu != null) {
            wu.forEach((k, v) -> this.add(s, "weapon-use." + k, v));
         }

         Map<String, Integer> dims = this.pDims.get(d.uuid());
         if (dims != null) {
            dims.forEach((k, v) -> this.add(s, "dims." + k, v));
         }

         killsThisGame.put(d.uuid(), d.kills());
      }

      // compañeros: partidas jugadas juntos y kills sumadas en equipo
      Set<Object> seen = new HashSet<>();
      for (PlayerData d : players) {
         com.roccolanciotti.uhc.team.Team t = null;
         try {
            t = this.plugin.teams().teamOf(d.uuid());
         } catch (Throwable ignored) {
         }

         if (t == null || !seen.add(t)) {
            continue;
         }

         List<UUID> mates = new ArrayList<>();
         for (UUID m : new ArrayList<>(t.members())) {
            if (killsThisGame.containsKey(m)) {
               mates.add(m);
            }
         }

         int teamKills = 0;
         for (UUID m : mates) {
            teamKills += killsThisGame.get(m);
         }

         for (UUID a : mates) {
            for (UUID b : mates) {
               if (!a.equals(b)) {
                  ConfigurationSection s = this.sec(a);
                  this.add(s, "mates." + b + ".games", 1);
                  this.add(s, "mates." + b + ".kills", teamKills);
               }
            }
         }
      }

      if (paperman != null) {
         this.add(this.sec(paperman), "papermans", 1);
      }

      if (ironman != null) {
         this.add(this.sec(ironman), "ironmans", 1);
      }

      this.onGameStart();
      this.save();
   }

   private void save() {
      try {
         this.yaml.save(this.file);
      } catch (IOException ex) {
         this.plugin.getLogger().warning("No se pudo guardar stats.yml: " + ex.getMessage());
      }
   }

   private String nameOf(String uuid) {
      return this.yaml.getString("players." + uuid + ".name", "?");
   }

   private static String safe(String s) {
      return s == null ? "?" : s.replace("<", "").replace(">", "");
   }

   public record Row(String name, int kills) {
   }

   public List<Row> topKillers(int n) {
      List<Row> rows = new ArrayList<>();
      ConfigurationSection all = this.yaml.getConfigurationSection("players");
      if (all != null) {
         for (String k : all.getKeys(false)) {
            ConfigurationSection s = all.getConfigurationSection(k);
            if (s != null && s.getInt("kills") > 0) {
               rows.add(new Row(s.getString("name", "?"), s.getInt("kills")));
            }
         }
      }

      rows.sort((a, b) -> Integer.compare(b.kills(), a.kills()));
      return rows.subList(0, Math.min(n, rows.size()));
   }

   /** Arma con la que más golpes dio (si no hay datos de golpes, la de más kills). */
   private String mostUsedWeapon(UUID u) {
      ConfigurationSection w = this.yaml.getConfigurationSection("players." + u + ".weapon-use");
      if (w == null) {
         return this.favoriteWeapon(u);
      }

      String best = null;
      int max = 0;
      int total = 0;
      for (String k : w.getKeys(false)) {
         total += w.getInt(k);
         if (w.getInt(k) > max) {
            max = w.getInt(k);
            best = k;
         }
      }

      return best == null ? "—" : weaponName(best) + " <gray>(" + Math.round(max * 100.0 / Math.max(1, total)) + "% de los golpes)</gray>";
   }

   /** Dimensión donde más tiempo pasó vivo. */
   private String favoriteDimension(UUID u) {
      ConfigurationSection d = this.yaml.getConfigurationSection("players." + u + ".dims");
      if (d == null) {
         return "—";
      }

      String best = null;
      int max = 0;
      int total = 0;
      for (String k : d.getKeys(false)) {
         total += d.getInt(k);
         if (d.getInt(k) > max) {
            max = d.getInt(k);
            best = k;
         }
      }

      if (best == null) {
         return "—";
      }

      String name = switch (best) {
         case "NETHER" -> "<red>Nether</red>";
         case "END" -> "<light_purple>End</light_purple>";
         default -> "<green>Overworld</green>";
      };
      return name + " <gray>(" + Math.round(max * 100.0 / Math.max(1, total)) + "% del tiempo)</gray>";
   }

   /** Arma con más kills del jugador ("—" si no tiene). */
   private String favoriteWeapon(UUID u) {
      ConfigurationSection w = this.yaml.getConfigurationSection("players." + u + ".weapons");
      if (w == null) {
         return "—";
      }

      String best = null;
      int max = 0;
      for (String k : w.getKeys(false)) {
         if (w.getInt(k) > max) {
            max = w.getInt(k);
            best = k;
         }
      }

      return best == null ? "—" : weaponName(best) + " <gray>(" + max + ")</gray>";
   }

   /** Compañero con más kills sumadas jugando juntos (desempate: más partidas). */
   private String bestMate(UUID u) {
      ConfigurationSection m = this.yaml.getConfigurationSection("players." + u + ".mates");
      if (m == null) {
         return "—";
      }

      String best = null;
      int bk = -1;
      int bg = -1;
      for (String k : m.getKeys(false)) {
         int kills = m.getInt(k + ".kills");
         int games = m.getInt(k + ".games");
         if (kills > bk || kills == bk && games > bg) {
            best = k;
            bk = kills;
            bg = games;
         }
      }

      return best == null ? "—" : safe(this.nameOf(best)) + " <gray>(" + bg + " partidas, " + bk + " kills)</gray>";
   }

   static String weaponName(String mat) {
      if (mat.equals("FIST")) {
         return "Puño";
      }

      String[][] tools = {{"_SWORD", "Espada"}, {"_AXE", "Hacha"}, {"_SPEAR", "Lanza"}, {"_PICKAXE", "Pico"}, {"_SHOVEL", "Pala"}, {"_HOE", "Azada"}};
      String[][] mats = {{"WOODEN", "madera"}, {"STONE", "piedra"}, {"COPPER", "cobre"}, {"IRON", "hierro"}, {"GOLDEN", "oro"}, {"DIAMOND", "diamante"}, {"NETHERITE", "netherite"}};
      for (String[] t : tools) {
         if (mat.endsWith(t[0])) {
            String m = mat.substring(0, mat.length() - t[0].length());
            for (String[] mm : mats) {
               if (mm[0].equals(m)) {
                  return t[1] + " de " + mm[1];
               }
            }

            return t[1];
         }
      }

      switch (mat) {
         case "BOW": return "Arco";
         case "CROSSBOW": return "Ballesta";
         case "TRIDENT": return "Tridente";
         case "MACE": return "Maza";
         case "FISHING_ROD": return "Caña de pescar";
         default:
            String s = mat.toLowerCase(Locale.ROOT).replace('_', ' ');
            return Character.toUpperCase(s.charAt(0)) + s.substring(1);
      }
   }

   // ---------------- diálogos ----------------

   private static Component t(String mini) {
      return Text.parse(mini);
   }

   private ActionButton button(String label, Key action) {
      return ActionButton.builder(t(label)).width(200).action(DialogAction.customClick(action, null)).build();
   }

   private static final String TITLE = "<gradient:#FEE679:#E5BF18><b>ATLAS UHC</b></gradient>";

   private List<ActionButton> menuButtons() {
      return List.of(
         this.button("<yellow>📊 Mis estadísticas", MY),
         this.button("<aqua>🔎 Buscar jugador", SEARCH),
         this.button("<light_purple>⭐ Top ELO", TOP_ELO),
         this.button("<green>🌍 Estadísticas generales", GENERAL),
         this.button("<gold>🏆 Top Killers", TOP)
      );
   }

   private void show(Player p, String title, String body, List<ActionButton> buttons) {
      p.showDialog(Dialog.create(b -> b.empty()
         .base(DialogBase.builder(t(title)).externalTitle(t("Estadísticas UHC")).body(List.of(DialogBody.plainMessage(t(body), 280))).build())
         .type(DialogType.multiAction(buttons).columns(1).build())));
   }

   public void openMenu(Player p) {
      this.show(p, TITLE, "<gray>¿Qué querés ver?</gray>", this.menuButtons());
   }

   public void openStats(Player viewer, UUID target, String targetName) {
      if (!this.yaml.isConfigurationSection("players." + target)) {
         this.show(viewer, "<gradient:#FEE679:#E5BF18><b>Estadísticas</b></gradient>",
            "<white><b>" + safe(targetName) + "</b></white>\n\n<gray>Este jugador todavía no jugó ninguna partida.</gray>",
            List.of(this.button("<aqua>🔎 Buscar otro", SEARCH), this.button("<gray>← Volver", MENU)));
         return;
      }

      int games = this.get(target, "games");
      int kills = this.get(target, "kills");
      int deaths = this.get(target, "deaths");
      String kd = String.format(Locale.ROOT, "%.2f", kills / (double)Math.max(1, deaths));
      int elo = this.elo != null ? this.elo.elo(target) : EloService.START;
      int last = this.yaml.getInt("players." + target + ".elo-last", 0);
      String eloLine = this.elo == null ? "" : "<light_purple>⭐ ELO: <white><b>" + elo + "</b></white></light_purple> <gray>(" + this.elo.rankMini(elo) + "<gray>)"
         + (this.yaml.contains("players." + target + ".elo-last") ? " · última: " + (last >= 0 ? "<green>+" + last : "<red>" + last) : "") + "</gray>\n"
         + "<gray>🏅 Puesto en el ranking: <white>#" + this.eloPosition(target) + "</white> · mejor ELO: <white>" + this.yaml.getInt("players." + target + ".elo-peak", elo) + "</white></gray>\n\n";
      String body = "<white><b>👤 " + safe(targetName) + "</b></white>\n\n"
         + eloLine
         + "<red>⚔ Kills: <white>" + kills + "</white></red>\n"
         + "<dark_red>☠ Muertes: <white>" + deaths + "</white></dark_red> <gray>(K/D " + kd + ")</gray>\n"
         + "<aqua>🎮 Partidas jugadas: <white>" + games + "</white></aqua>\n"
         + "<gold>🛡 Ironmans: <white>" + this.get(target, "ironmans") + "</white></gold>\n"
         + "<yellow>📄 Papermans: <white>" + this.get(target, "papermans") + "</white></yellow>\n\n"
         + "<light_purple>🗡 Arma más usada: <white>" + this.mostUsedWeapon(target) + "</white></light_purple>\n"
         + "<light_purple>⚔ Arma con más kills: <white>" + this.favoriteWeapon(target) + "</white></light_purple>\n"
         + "<dark_aqua>🌍 Dimensión más frecuente: <white>" + this.favoriteDimension(target) + "</white></dark_aqua>\n"
         + "<#FFD24A>🍎 Manzanas de oro consumidas: <white>" + this.get(target, "gapples") + " en total</white></#FFD24A>\n"
         + "<#FF6B6B>💥 Daño PvP total: <white>" + String.format(Locale.ROOT, "%.1f", this.get(target, "pvp-damage") / 2.0) + "❤</white> <gray>(mejor partida: "
         + String.format(Locale.ROOT, "%.1f", this.get(target, "best-damage") / 2.0) + "❤)</gray></#FF6B6B>\n"
         + "<gray>🔥 Máximo de kills en una partida: <white>" + this.get(target, "best-game") + "</white></gray>\n"
         + "<green>🤝 Mejor compañero en teams: <white>" + this.bestMate(target) + "</white></green>";
      this.show(viewer, "<gradient:#FEE679:#E5BF18><b>Estadísticas</b></gradient>", body,
         List.of(this.button("<aqua>🔎 Buscar otro jugador", SEARCH), this.button("<gray>← Volver", MENU)));
   }

   public void openGeneral(Player viewer) {
      int kills = 0;
      int deaths = 0;
      int papermans = 0;
      int ironmans = 0;
      int players = 0;
      String recordName = null;
      int record = 0;
      String duo = "—";
      int duoKills = -1;
      int duoGames = 0;
      ConfigurationSection all = this.yaml.getConfigurationSection("players");
      if (all != null) {
         for (String k : all.getKeys(false)) {
            ConfigurationSection s = all.getConfigurationSection(k);
            if (s == null) {
               continue;
            }

            players++;
            kills += s.getInt("kills");
            deaths += s.getInt("deaths");
            papermans += s.getInt("papermans");
            ironmans += s.getInt("ironmans");
            if (s.getInt("best-game") > record) {
               record = s.getInt("best-game");
               recordName = s.getString("name", "?");
            }

            ConfigurationSection m = s.getConfigurationSection("mates");
            if (m != null) {
               for (String other : m.getKeys(false)) {
                  int dk = m.getInt(other + ".kills");
                  int dg = m.getInt(other + ".games");
                  if (dk > duoKills || dk == duoKills && dg > duoGames) {
                     duoKills = dk;
                     duoGames = dg;
                     duo = safe(s.getString("name", "?")) + " & " + safe(this.nameOf(other));
                  }
               }
            }
         }
      }

      StringBuilder top = new StringBuilder();
      List<Row> rows = this.topKillers(3);
      String[] medals = {"#FFD700", "#C0C0C0", "#CD7F32"};
      for (int i = 0; i < rows.size(); i++) {
         top.append("\n  <color:").append(medals[i]).append(">#").append(i + 1).append(" ").append(safe(rows.get(i).name()))
            .append("</color> <gray>— ").append(rows.get(i).kills()).append(" kills</gray>");
      }

      if (rows.isEmpty()) {
         top.append(" <gray>—</gray>");
      }

      String body = "<white><b>🌍 Datos generales del server</b></white>\n\n"
         + "<red>⚔ Kills totales: <white>" + kills + "</white></red>\n"
         + "<dark_red>☠ Muertes totales: <white>" + deaths + "</white></dark_red>\n"
         + "<green>🤝 Mejor dúo: <white>" + duo + (duoKills > 0 ? " <gray>(" + duoKills + " kills juntos)</gray>" : "") + "</white></green>\n"
         + "<yellow>📄 Papermans: <white>" + papermans + "</white></yellow>\n"
         + "<gold>🛡 Ironmans: <white>" + ironmans + "</white></gold>\n"
         + "<gray>🔥 Récord en una partida: <white>" + (recordName == null ? "—" : record + " kills (" + safe(recordName) + ")") + "</white></gray>\n"
         + "<aqua>👥 Jugadores registrados: <white>" + players + "</white></aqua>\n\n"
         + "<gold>🏆 Kill top:</gold>" + top;
      this.show(viewer, TITLE, body, List.of(this.button("<gold>🏆 Top Killers completo", TOP), this.button("<gray>← Volver", MENU)));
   }

   /** Puesto del jugador en el ranking de ELO (1 = el mejor). */
   private int eloPosition(UUID target) {
      List<Row> rows = this.topElo(Integer.MAX_VALUE);
      for (int i = 0; i < rows.size(); i++) {
         if (rows.get(i).name().equals(this.nameOf(target.toString()))) {
            return i + 1;
         }
      }

      return rows.size() + 1;
   }

   /** Ranking de ELO de mayor a menor (solo jugadores que jugaron al menos una partida). */
   public List<Row> topElo(int n) {
      List<Row> rows = new ArrayList<>();
      ConfigurationSection all = this.yaml.getConfigurationSection("players");
      if (all != null) {
         for (String k : all.getKeys(false)) {
            ConfigurationSection s = all.getConfigurationSection(k);
            if (s != null && s.getInt("games") > 0) {
               rows.add(new Row(s.getString("name", "?"), s.getInt("elo", EloService.START)));
            }
         }
      }

      rows.sort((a, b) -> Integer.compare(b.kills(), a.kills()));
      return rows.subList(0, Math.min(n, rows.size()));
   }

   public void openTopElo(Player viewer) {
      List<Row> top = this.topElo(15);
      StringBuilder sb = new StringBuilder();
      if (top.isEmpty()) {
         sb.append("<gray>Todavía no hay partidas con ELO.</gray>");
      }

      String[] medals = {"#FFD700", "#C0C0C0", "#CD7F32"};
      for (int i = 0; i < top.size(); i++) {
         Row r = top.get(i);
         String color = i < 3 ? medals[i] : "#FFFFFF";
         sb.append("<color:").append(color).append(">#").append(i + 1).append("  ").append(safe(r.name())).append("</color>")
            .append(" <gray>— <light_purple>").append(r.kills()).append("</light_purple> ").append(this.elo != null ? "(" + this.elo.rankMini(r.kills()) + "<gray>)" : "")
            .append("</gray>");
         if (i < top.size() - 1) {
            sb.append("\n");
         }
      }

      this.show(viewer, "<gradient:#FEE679:#E5BF18><b>⭐ Top ELO</b></gradient>", sb.toString(),
         List.of(this.button("<yellow>📊 Mis estadísticas", MY), this.button("<gray>← Volver", MENU)));
   }

   public void openTop(Player viewer) {
      List<Row> top = this.topKillers(10);
      StringBuilder sb = new StringBuilder();
      if (top.isEmpty()) {
         sb.append("<gray>Todavía no hay asesinatos registrados.</gray>");
      }

      String[] medals = {"#FFD700", "#C0C0C0", "#CD7F32"};
      for (int i = 0; i < top.size(); i++) {
         Row r = top.get(i);
         String color = i < 3 ? medals[i] : "#FFFFFF";
         sb.append("<color:").append(color).append(">#").append(i + 1).append("  ").append(safe(r.name())).append("</color>")
            .append(" <gray>— <red>").append(r.kills()).append(" kills</red></gray>");
         if (i < top.size() - 1) {
            sb.append("\n");
         }
      }

      this.show(viewer, "<gradient:#FEE679:#E5BF18><b>🏆 Top Killers</b></gradient>", sb.toString(),
         List.of(this.button("<green>🌍 Estadísticas generales", GENERAL), this.button("<gray>← Volver", MENU)));
   }

   /** Diálogo con un campo de texto para escribir el nombre. */
   public void openSearch(Player p, String error) {
      String body = error == null ? "<gray>Escribí el nombre del jugador (o parte del nombre).</gray>" : error;
      ActionButton go = ActionButton.builder(t("<green>🔎 Buscar")).width(150).action(DialogAction.customClick(SEARCH_GO, null)).build();
      ActionButton back = ActionButton.builder(t("<gray>← Volver")).width(150).action(DialogAction.customClick(MENU, null)).build();
      p.showDialog(Dialog.create(b -> b.empty()
         .base(DialogBase.builder(t("<gradient:#FEE679:#E5BF18><b>🔎 Buscar jugador</b></gradient>")).externalTitle(t("Estadísticas UHC"))
            .body(List.of(DialogBody.plainMessage(t(body), 280)))
            .inputs(List.of(DialogInput.text("jugador", t("Jugador")).width(250).maxLength(16).build()))
            .build())
         .type(DialogType.confirmation(go, back))));
   }

   private void search(Player p, String query) {
      String q = query == null ? "" : query.trim();
      if (q.isEmpty()) {
         this.openSearch(p, "<red>Escribí un nombre.</red>");
         return;
      }

      String ql = q.toLowerCase(Locale.ROOT);
      List<String[]> matches = new ArrayList<>();
      ConfigurationSection all = this.yaml.getConfigurationSection("players");
      if (all != null) {
         for (String k : all.getKeys(false)) {
            String n = all.getString(k + ".name", "");
            if (n.equalsIgnoreCase(q)) {
               this.openStats(p, UUID.fromString(k), n);
               return;
            }

            if (n.toLowerCase(Locale.ROOT).contains(ql)) {
               matches.add(new String[]{k, n});
            }
         }
      }

      if (matches.size() == 1) {
         this.openStats(p, UUID.fromString(matches.get(0)[0]), matches.get(0)[1]);
         return;
      }

      if (matches.isEmpty()) {
         this.openSearch(p, "<red>No encontré a nadie con «" + safe(q) + "» que haya jugado una partida.</red>");
         return;
      }

      matches.sort((a, b) -> a[1].compareToIgnoreCase(b[1]));
      List<ActionButton> buttons = new ArrayList<>();
      for (String[] m : matches.subList(0, Math.min(12, matches.size()))) {
         buttons.add(this.button("<white>👤 " + safe(m[1]), Key.key("uhc", VIEW + m[0].toLowerCase(Locale.ROOT))));
      }

      buttons.add(this.button("<aqua>🔎 Buscar de nuevo", SEARCH));
      buttons.add(this.button("<gray>← Volver", MENU));
      this.show(p, "<gradient:#FEE679:#E5BF18><b>🔎 Resultados</b></gradient>",
         "<gray>Hay " + matches.size() + " jugadores con «" + safe(q) + "»" + (matches.size() > 12 ? " (muestro 12)" : "") + ". Elegí uno:</gray>", buttons);
   }

   @EventHandler
   public void onClick(PlayerCustomClickEvent e) {
      if (!(e.getCommonConnection() instanceof PlayerGameConnection conn)) {
         return;
      }

      Key id = e.getIdentifier();
      if (!id.namespace().equals("uhc")) {
         return;
      }

      Player p = conn.getPlayer();
      String typed = null;
      if (id.equals(SEARCH_GO)) {
         try {
            typed = e.getDialogResponseView() != null ? e.getDialogResponseView().getText("jugador") : null;
         } catch (Throwable ignored) {
         }
      }

      String q = typed;
      Bukkit.getScheduler().runTask(this.plugin, () -> {
         if (id.equals(MENU)) {
            this.openMenu(p);
         } else if (id.equals(MY)) {
            this.openStats(p, p.getUniqueId(), p.getName());
         } else if (id.equals(TOP)) {
            this.openTop(p);
         } else if (id.equals(TOP_ELO)) {
            this.openTopElo(p);
         } else if (id.equals(GENERAL)) {
            this.openGeneral(p);
         } else if (id.equals(SEARCH)) {
            this.openSearch(p, null);
         } else if (id.equals(SEARCH_GO)) {
            this.search(p, q);
         } else if (id.value().startsWith(VIEW)) {
            try {
               UUID u = UUID.fromString(id.value().substring(VIEW.length()));
               this.openStats(p, u, this.nameOf(u.toString()));
            } catch (IllegalArgumentException ignored) {
            }
         }
      });
   }

   /** /stats [jugador|top|general|buscar] */
   public void command(Player p, String[] args) {
      if (args.length == 0) {
         this.openMenu(p);
      } else if (args[0].equalsIgnoreCase("elo") || args[0].equalsIgnoreCase("ranking")) {
         this.openTopElo(p);
      } else if (args[0].equalsIgnoreCase("top")) {
         this.openTop(p);
      } else if (args[0].equalsIgnoreCase("general") || args[0].equalsIgnoreCase("generales")) {
         this.openGeneral(p);
      } else if (args[0].equalsIgnoreCase("buscar")) {
         if (args.length > 1) {
            this.search(p, args[1]);
         } else {
            this.openSearch(p, null);
         }
      } else if (args[0].equalsIgnoreCase("yo") || args[0].equalsIgnoreCase("me")) {
         this.openStats(p, p.getUniqueId(), p.getName());
      } else {
         this.search(p, args[0]);
      }
   }

   // ---------------- tecla G (Acciones rápidas) ----------------

   /**
    * La tecla G abre los diálogos del tag #minecraft:quick_actions. Eso solo se puede agregar con un
    * datapack, así que el plugin lo crea en la carpeta datapacks del mundo (hace falta reiniciar una vez).
    */
   private void removeDatapack() {
      try {
         Path level;
         try {
            level = Bukkit.getServer().getLevelDirectory();
         } catch (Throwable t) {
            level = Bukkit.getWorlds().get(0).getWorldFolder().toPath();
         }

         Path root = level.resolve("datapacks").resolve("uhc-estadisticas");
         if (java.nio.file.Files.exists(root)) {
            try (java.util.stream.Stream<Path> walk = java.nio.file.Files.walk(root)) {
               walk.sorted(java.util.Comparator.reverseOrder()).forEach(f -> {
                  try {
                     java.nio.file.Files.deleteIfExists(f);
                  } catch (java.io.IOException ignored) {
                  }
               });
            }

            this.plugin.getLogger().info("Se quitó el datapack de la tecla G: las estadísticas ahora se abren con /stats.");
         }
      } catch (Throwable t) {
         this.plugin.getLogger().warning("No se pudo quitar el datapack de estadísticas: " + t.getMessage());
      }
   }

   @SuppressWarnings("unused")
   private void installDatapack() {
      try {
         Path level;
         try {
            level = Bukkit.getServer().getLevelDirectory();
         } catch (Throwable t) {
            level = Bukkit.getWorlds().get(0).getWorldFolder().toPath();
         }

         Path root = level.resolve("datapacks").resolve("uhc-estadisticas");
         String mcmeta = "{\"pack\":{\"description\":\"UHC: estadisticas con la tecla G\",\"min_format\":88,\"max_format\":999}}";
         String dialog = "{\"type\":\"minecraft:multi_action\","
            + "\"title\":{\"text\":\"ATLAS UHC\",\"color\":\"gold\",\"bold\":true},"
            + "\"external_title\":\"Estadisticas UHC\","
            + "\"body\":{\"type\":\"minecraft:plain_message\",\"contents\":{\"text\":\"¿Qué querés ver?\",\"color\":\"gray\"}},"
            + "\"columns\":1,"
            + "\"actions\":["
            + "{\"label\":{\"text\":\"📊 Mis estadísticas\",\"color\":\"yellow\"},\"width\":200,\"action\":{\"type\":\"minecraft:custom\",\"id\":\"uhc:stats\"}},"
            + "{\"label\":{\"text\":\"🔎 Buscar jugador\",\"color\":\"aqua\"},\"width\":200,\"action\":{\"type\":\"minecraft:custom\",\"id\":\"uhc:search\"}},"
            + "{\"label\":{\"text\":\"🌍 Estadísticas generales\",\"color\":\"green\"},\"width\":200,\"action\":{\"type\":\"minecraft:custom\",\"id\":\"uhc:general\"}},"
            + "{\"label\":{\"text\":\"🏆 Top Killers\",\"color\":\"gold\"},\"width\":200,\"action\":{\"type\":\"minecraft:custom\",\"id\":\"uhc:top\"}}"
            + "]}";
         String tag = "{\"values\":[\"uhc:menu\"]}";
         boolean fresh = !Files.exists(root.resolve("pack.mcmeta"));
         write(root.resolve("pack.mcmeta"), mcmeta);
         write(root.resolve("data/uhc/dialog/menu.json"), dialog);
         write(root.resolve("data/minecraft/tags/dialog/quick_actions.json"), tag);
         if (fresh) {
            this.plugin.getLogger().info("Se creó el datapack de estadísticas (tecla G). Reiniciá el server una vez para que funcione.");
         }
      } catch (Throwable t) {
         this.plugin.getLogger().warning("No se pudo crear el datapack de la tecla G: " + t);
      }
   }

   private static void write(Path p, String content) throws IOException {
      Files.createDirectories(p.getParent());
      if (!Files.exists(p) || !Files.readString(p, StandardCharsets.UTF_8).equals(content)) {
         Files.writeString(p, content, StandardCharsets.UTF_8);
      }
   }
}
