package com.roccolanciotti.uhc.stats;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.PlayerData;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.team.Team;
import com.roccolanciotti.uhc.util.Text;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;

/**
 * Sistema ELO de Atlas UHC. Todos empiezan con 600. Al terminar cada partida (que no sea de prueba):
 * <pre>
 * Base            +10 por partida
 * Posición        1.º +15 · 2.º +10 · 3.º +5 · resto del top 50% +0 · bajo 50% −10
 * Kills           +3 por kill (×1,3 si fue el Kill Top). Sin kills, lo ganado se reduce un 30%
 * Bonificaciones  Ironman +5 · First Nether +3
 * Penalizaciones  Paperman −3 · First Death −15
 * Supervivencia   Sobrevivir al Pacto +8 / morir antes −8 · sobrevivir al Meetup +5 / morir antes −5
 * </pre>
 * El Pacto es el fin del tiempo de gracia (empieza el PvP) y el Meetup el tiempo de meetup de la partida.
 * La posición es la del equipo (o del jugador en FFA) según el orden de eliminación.
 * Todos los valores y los rangos se pueden cambiar en config.yml » elo.
 */
public final class EloService implements Listener {
   public static final int START = 600;
   private final UHCPlugin plugin;
   private final StatsService stats;
   private final Map<UUID, Long> deathAt = new HashMap<>();
   private UUID firstNether;

   public EloService(UHCPlugin plugin, StatsService stats) {
      this.plugin = plugin;
      this.stats = stats;
   }

   public void start() {
      Bukkit.getPluginManager().registerEvents(this, this.plugin);
   }

   public void onGameStart() {
      this.deathAt.clear();
      this.firstNether = null;
   }

   /** Llamado cuando muere (queda eliminado) un participante. */
   public void onDeath(UUID victim) {
      this.deathAt.putIfAbsent(victim, this.plugin.game().elapsed());
   }

   @EventHandler
   public void onWorld(PlayerChangedWorldEvent e) {
      Player p = e.getPlayer();
      World nether = this.plugin.worlds().nether();
      if (this.firstNether == null && nether != null && p.getWorld().equals(nether) && this.plugin.game().state().running()
         && this.plugin.game().isAlive(p.getUniqueId())) {
         this.firstNether = p.getUniqueId();
      }
   }

   private int cfg(String key, int def) {
      return this.plugin.getConfig().getInt("elo.points." + key, def);
   }

   // ------------------------------------------------------------------ rangos

   public record Rank(String name, int min, String color) {
   }

   private static final String[][] DEFAULT_RANKS = {
      {"Bronce I", "0", "#CD7F32"}, {"Bronce II", "700", "#CD7F32"}, {"Bronce III", "800", "#CD7F32"},
      {"Hierro I", "900", "#D8D8D8"}, {"Hierro II", "1000", "#D8D8D8"}, {"Hierro III", "1100", "#D8D8D8"},
      {"Plata I", "1200", "#C0C0C0"}, {"Plata II", "1300", "#C0C0C0"}, {"Plata III", "1400", "#C0C0C0"},
      {"Oro I", "1500", "#FFD700"}, {"Oro II", "1600", "#FFD700"}, {"Oro III", "1700", "#FFD700"},
      {"Platino I", "1800", "#5CE1E6"}, {"Platino II", "1900", "#5CE1E6"}, {"Platino III", "2000", "#5CE1E6"},
      {"Diamante I", "2100", "#55AAFF"}, {"Diamante II", "2200", "#55AAFF"}, {"Diamante III", "2300", "#55AAFF"},
      {"Maestro I", "2400", "#AA55FF"}, {"Maestro II", "2500", "#AA55FF"}, {"Maestro III", "2600", "#AA55FF"}
   };

   /** Rangos de menor a mayor (config.yml » elo.ranks: "Nombre": mínimo, o los de siempre). */
   public List<Rank> ranks() {
      List<Rank> out = new ArrayList<>();
      ConfigurationSection sec = this.plugin.getConfig().getConfigurationSection("elo.ranks");
      if (sec != null && !sec.getKeys(false).isEmpty()) {
         for (String k : sec.getKeys(false)) {
            String color = "#FFFFFF";
            for (String[] d : DEFAULT_RANKS) {
               if (k.toLowerCase().startsWith(d[0].split(" ")[0].toLowerCase())) {
                  color = d[2];
               }
            }

            out.add(new Rank(k, sec.getInt(k), color));
         }
      } else {
         for (String[] d : DEFAULT_RANKS) {
            out.add(new Rank(d[0], Integer.parseInt(d[1]), d[2]));
         }
      }

      out.sort((a, b) -> Integer.compare(a.min(), b.min()));
      return out;
   }

   public Rank rankOf(int elo) {
      List<Rank> rs = this.ranks();
      Rank cur = rs.get(0);
      for (Rank r : rs) {
         if (elo >= r.min()) {
            cur = r;
         }
      }

      return cur;
   }

   /** Rango con su color en MiniMessage, ej. "<color:#FFD700>Oro II</color>". */
   public String rankMini(int elo) {
      Rank r = this.rankOf(elo);
      return "<color:" + r.color() + ">" + r.name() + "</color>";
   }

   public int elo(UUID u) {
      return this.yaml().getInt("players." + u + ".elo", START);
   }

   private YamlConfiguration yaml() {
      return this.stats.yaml();
   }

   // ------------------------------------------------------------------ cálculo

   /**
    * Calcula y guarda el ELO de todos los participantes. Devuelve el detalle por jugador (para avisarles).
    * eliminated: unidades eliminadas en orden (la primera es la primera que quedó afuera).
    */
   public Map<UUID, Map<String, Integer>> apply(List<PlayerData> players, Team winner, List<List<UUID>> eliminated, UUID firstDeath, UUID paperman,
      UUID ironman) {
      Map<UUID, Map<String, Integer>> result = new LinkedHashMap<>();
      if (!this.plugin.getConfig().getBoolean("elo.enabled", true) || players.isEmpty()) {
         return result;
      }

      // --- posiciones: ganadores 1.º, después los vivos que no ganaron, después las unidades eliminadas de la última a la primera
      Map<UUID, Integer> place = new HashMap<>();
      int next = 1;
      Set<UUID> placed = new HashSet<>();
      List<UUID> winners = new ArrayList<>();
      if (winner != null) {
         winners.addAll(winner.members());
      }

      if (!winners.isEmpty()) {
         for (UUID u : winners) {
            place.put(u, next);
            placed.add(u);
         }

         next++;
      }

      // vivos que no ganaron (partida terminada a la fuerza): por equipo
      Map<Team, List<UUID>> aliveOthers = new LinkedHashMap<>();
      for (PlayerData d : players) {
         if (d.alive() && !placed.contains(d.uuid())) {
            Team t = this.plugin.teams().teamOf(d.uuid());
            aliveOthers.computeIfAbsent(t, k -> new ArrayList<>()).add(d.uuid());
         }
      }

      for (List<UUID> unit : aliveOthers.values()) {
         for (UUID u : unit) {
            place.put(u, next);
            placed.add(u);
         }

         next++;
      }

      for (int i = eliminated.size() - 1; i >= 0; i--) {
         boolean any = false;
         for (UUID u : eliminated.get(i)) {
            if (!placed.contains(u)) {
               place.put(u, next);
               placed.add(u);
               any = true;
            }
         }

         if (any) {
            next++;
         }
      }

      for (PlayerData d : players) {
         if (!placed.contains(d.uuid())) {
            place.put(d.uuid(), next);
         }
      }

      int units = Math.max(1, place.values().stream().max(Integer::compare).orElse(1));
      int half = (int)Math.ceil(units / 2.0);

      // --- kill top
      int maxKills = 0;
      for (PlayerData d : players) {
         maxKills = Math.max(maxKills, d.kills());
      }

      long pacto = this.plugin.game().settings().integer(Options.PVP_TIME);
      long meetup = this.plugin.game().settings().integer(Options.MEETUP_TIME);
      for (PlayerData d : players) {
         UUID u = d.uuid();
         Map<String, Integer> parts = new LinkedHashMap<>();
         parts.put("Partida jugada", this.cfg("base", 10));
         int pos = place.getOrDefault(u, units);
         int posPts = pos == 1 ? this.cfg("first", 15) : pos == 2 ? this.cfg("second", 10) : pos == 3 ? this.cfg("third", 5)
            : pos <= half ? this.cfg("top-half", 0) : this.cfg("bottom-half", -10);
         parts.put("Posición " + pos + "º", posPts);
         if (d.kills() > 0) {
            double kp = d.kills() * this.cfg("per-kill", 3);
            boolean kt = d.kills() == maxKills;
            if (kt) {
               kp *= this.plugin.getConfig().getDouble("elo.points.kill-top-multiplier", 1.3);
            }

            parts.put(d.kills() + " kill" + (d.kills() == 1 ? "" : "s") + (kt ? " (KT ×1,3)" : ""), (int)Math.round(kp));
         }

         if (u.equals(ironman)) {
            parts.put("Ironman", this.cfg("ironman", 5));
         }

         if (u.equals(this.firstNether)) {
            parts.put("First Nether", this.cfg("first-nether", 3));
         }

         if (u.equals(paperman)) {
            parts.put("Paperman", this.cfg("paperman", -3));
         }

         if (u.equals(firstDeath)) {
            parts.put("First Death", this.cfg("first-death", -15));
         }

         Long died = d.alive() ? null : this.deathAt.get(u);
         if (pacto > 0) {
            boolean survived = died == null || died >= pacto;
            parts.put(survived ? "Sobrevivió al Pacto" : "Murió antes del Pacto", survived ? this.cfg("survive-pact", 8) : this.cfg("die-before-pact", -8));
         }

         if (meetup > 0) {
            boolean survived = died == null || died >= meetup;
            parts.put(survived ? "Sobrevivió al Meetup" : "Murió antes del Meetup", survived ? this.cfg("survive-meetup", 5) : this.cfg("die-before-meetup", -5));
         }

         int total = 0;
         for (int v : parts.values()) {
            total += v;
         }

         if (d.kills() == 0 && total > 0) {
            int cut = (int)Math.round(total * this.plugin.getConfig().getDouble("elo.points.no-kills-reduction", 0.30));
            parts.put("Sin kills (−30%)", -cut);
            total -= cut;
         }

         ConfigurationSection s = this.yaml().getConfigurationSection("players." + u);
         if (s == null) {
            s = this.yaml().createSection("players." + u);
         }

         int before = s.getInt("elo", START);
         int after = Math.max(0, before + total);
         s.set("elo", after);
         s.set("elo-last", after - before);
         if (after > s.getInt("elo-peak", START)) {
            s.set("elo-peak", after);
         }

         parts.put("__total", after - before);
         parts.put("__before", before);
         parts.put("__after", after);
         result.put(u, parts);
      }

      this.notifyPlayers(result);
      return result;
   }

   private void notifyPlayers(Map<UUID, Map<String, Integer>> result) {
      for (Map.Entry<UUID, Map<String, Integer>> e : result.entrySet()) {
         Player p = Bukkit.getPlayer(e.getKey());
         if (p == null) {
            continue;
         }

         Map<String, Integer> parts = e.getValue();
         int delta = parts.get("__total");
         int before = parts.get("__before");
         int after = parts.get("__after");
         StringBuilder hover = new StringBuilder("<gold><b>Detalle del ELO</b></gold>");
         for (Map.Entry<String, Integer> pe : parts.entrySet()) {
            if (pe.getKey().startsWith("__")) {
               continue;
            }

            int v = pe.getValue();
            hover.append("\n<gray>").append(pe.getKey()).append(": ").append(v >= 0 ? "<green>+" + v : "<red>" + v);
         }

         String oldRank = this.rankOf(before).name();
         String newRank = this.rankOf(after).name();
         String deltaTxt = delta >= 0 ? "<green>+" + delta : "<red>" + delta;
         String safeHover = hover.toString().replace("'", "’");
         p.sendMessage(Text.parse(this.plugin.messages().raw("prefix") + "<hover:show_text:'" + safeHover + "'><gold>ELO: " + deltaTxt
            + " <gray>→ <white>" + after + " <gray>(" + this.rankMini(after) + "<gray>) <dark_gray>[pasá el mouse]</dark_gray></hover>"));
         if (!oldRank.equals(newRank)) {
            boolean up = after > before;
            p.sendMessage(Text.parse(this.plugin.messages().raw("prefix") + (up ? "<green><b>¡Subiste de rango!</b> " : "<red>Bajaste de rango: ") + "<gray>" + oldRank + " → "
               + this.rankMini(after)));
            p.playSound(p.getLocation(), up ? org.bukkit.Sound.UI_TOAST_CHALLENGE_COMPLETE : org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, 0.8F, 1.0F);
         }
      }
   }
}
