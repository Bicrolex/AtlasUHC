package com.roccolanciotti.uhc.team;

import com.roccolanciotti.uhc.util.Messages;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.util.HSVLike;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public final class TeamManager {
   private static final List<String> SYMBOLS = List.of(
      "★",
      "✦",
      "✿",
      "❄",
      "☀",
      "☂",
      "☯",
      "♠",
      "♣",
      "♥",
      "♦",
      "♪",
      "⚡",
      "⚔",
      "☘",
      "♛",
      "⚑",
      "✚",
      "☠",
      "✈",
      "⌛",
      "☾",
      "❖",
      "⚓",
      "✪",
      "✸",
      "☢",
      "☣",
      "♞",
      "✎",
      "⚙",
      "☄",
      "✧",
      "♫",
      "⚜",
      "☮",
      "✤",
      "❂",
      "⌘",
      "◆",
      "▲",
      "●",
      "■",
      "✖",
      "✔",
      "☁",
      "⚐",
      "♜"
   );
   private static final float GOLDEN = 0.618034F;
   private final Messages messages;
   private final Map<Integer, Team> teams = new ConcurrentSkipListMap<>();
   private final Map<UUID, Integer> byPlayer = new ConcurrentHashMap<>();
   private final Map<UUID, Integer> invites = new ConcurrentHashMap<>();
   private final Map<UUID, String> names = new ConcurrentHashMap<>();
   private int nextId = 1;
   private float hueBase = ThreadLocalRandom.current().nextFloat();
   private boolean randomized;
   private volatile int version;

   public TeamManager(Messages messages) {
      this.messages = messages;
   }

   public int version() {
      return this.version;
   }

   /** Avisa que cambió algo de un equipo (color, nombre...) para refrescar el HUD. */
   public void touch() {
      this.changed();
   }

   private void changed() {
      this.version++;
   }

   public Collection<Team> teams() {
      return Collections.unmodifiableCollection(this.teams.values());
   }

   public Team teamOf(UUID player) {
      Integer id = this.byPlayer.get(player);
      return id == null ? null : this.teams.get(id);
   }

   public Team byId(int id) {
      return this.teams.get(id);
   }

   public boolean sameTeam(UUID a, UUID b) {
      Integer ta = this.byPlayer.get(a);
      return ta != null && ta.equals(this.byPlayer.get(b));
   }

   public boolean randomized() {
      return this.randomized;
   }

   public String nameOf(UUID u) {
      Player p = Bukkit.getPlayer(u);
      if (p != null) {
         this.names.put(u, p.getName());
         return p.getName();
      } else {
         String cached = this.names.get(u);
         if (cached != null) {
            return cached;
         } else {
            String off = Bukkit.getOfflinePlayer(u).getName();
            return off != null ? off : u.toString().substring(0, 8);
         }
      }
   }

   public List<String> memberNames(Team t) {
      List<String> out = new ArrayList<>();
      synchronized (t.members()) {
         for (UUID u : t.members()) {
            out.add(this.nameOf(u));
         }

         return out;
      }
   }

   public void clear() {
      this.teams.clear();
      this.byPlayer.clear();
      this.invites.clear();
      this.nextId = 1;
      this.randomized = false;
      this.hueBase = ThreadLocalRandom.current().nextFloat();
      this.changed();
   }

   private Team newTeam(String name, TextColor fixedColor) {
      int id = this.nextId++;
      TextColor color = fixedColor != null ? fixedColor : this.paletteColor(id);
      Team t = new Team(id, name != null ? name : this.messages.plain("team.name", "id", String.valueOf(id)), color, this.freeSymbol());
      this.teams.put(id, t);
      this.changed();
      return t;
   }

   private TextColor randomColor(int id) {
      ThreadLocalRandom r = ThreadLocalRandom.current();
      float hue = (this.hueBase + id * 0.618034F) % 1.0F;
      float sat = 0.55F + r.nextFloat() * 0.35F;
      float val = 0.85F + r.nextFloat() * 0.15F;
      return TextColor.color(HSVLike.hsvLike(hue, sat, val));
   }

   private String freeSymbol() {
      Set<String> used = new HashSet<>();
      this.teams.values().forEach(t -> used.add(t.symbol()));
      List<String> all = this.icons();
      List<String> free = new ArrayList<>(all);
      free.removeAll(used);
      List<String> pool = free.isEmpty() ? all : free;
      return config().getBoolean("teams.random-order", true)
         ? pool.get(ThreadLocalRandom.current().nextInt(pool.size()))
         : pool.get(0);
   }

   // ------------------------------------------------ estilos personalizables

   private static org.bukkit.configuration.file.FileConfiguration config() {
      return org.bukkit.plugin.java.JavaPlugin.getPlugin(com.roccolanciotti.uhc.UHCPlugin.class).getConfig();
   }

   /** Íconos disponibles (config.yml » teams.icons, o los de siempre). */
   public List<String> icons() {
      List<String> raw = config().getStringList("teams.icons");
      List<String> out = new ArrayList<>();
      for (String r : raw) {
         if (r != null && !r.isBlank() && !out.contains(r.trim())) {
            out.add(r.trim());
         }
      }

      return out.isEmpty() ? SYMBOLS : out;
   }

   /** Colores disponibles (config.yml » teams.colors): hex #RRGGBB o nombre (red, gold...). */
   public List<TextColor> colors() {
      List<TextColor> out = new ArrayList<>();
      for (String r : config().getStringList("teams.colors")) {
         TextColor c = parseColor(r);
         if (c != null && !out.contains(c)) {
            out.add(c);
         }
      }

      return out;
   }

   /** Nombres en español de los colores de la paleta (para /team color y los menús). */
   private static final java.util.LinkedHashMap<Integer, String> COLOR_NAMES = new java.util.LinkedHashMap<>();

   static {
      String[][] n = {
         {"FF5555", "rojo"}, {"5555FF", "azul"}, {"55FF55", "verde"}, {"FFFF55", "amarillo"}, {"FF55FF", "rosa"},
         {"55FFFF", "aqua"}, {"FFAA00", "dorado"}, {"AA00AA", "morado"}, {"00AA00", "verde-oscuro"}, {"00AAAA", "turquesa"},
         {"AA0000", "rojo-oscuro"}, {"0000AA", "azul-oscuro"}, {"FFFFFF", "blanco"}, {"AAAAAA", "gris"}, {"555555", "gris-oscuro"},
         {"000000", "negro"}, {"FF8800", "naranja"}, {"FF77AA", "rosa-chicle"}, {"AA55FF", "violeta"}, {"55AAFF", "celeste"},
         {"AAFF55", "lima"}, {"FFAA55", "durazno"}, {"AAFFFF", "celeste-claro"}
      };
      for (String[] e : n) {
         COLOR_NAMES.put(Integer.parseInt(e[0], 16), e[1]);
      }
   }

   /** Nombre del color ("naranja", "celeste"...); para un hex desconocido, el nombre del más parecido. */
   public static String colorName(TextColor c) {
      if (c == null) {
         return "?";
      }

      String exact = COLOR_NAMES.get(c.value());
      if (exact != null) {
         return exact;
      }

      int best = 0;
      double bd = Double.MAX_VALUE;
      for (int v : COLOR_NAMES.keySet()) {
         int dr = (v >> 16 & 255) - c.red();
         int dg = (v >> 8 & 255) - c.green();
         int db = (v & 255) - c.blue();
         double d = dr * dr * 0.3 + dg * dg * 0.59 + db * db * 0.11;
         if (d < bd) {
            bd = d;
            best = v;
         }
      }

      return COLOR_NAMES.get(best) + "-" + c.asHexString().substring(1).toLowerCase(java.util.Locale.ROOT);
   }

   public static TextColor parseColor(String raw) {
      if (raw == null) {
         return null;
      } else {
         String v = raw.trim().toLowerCase(java.util.Locale.ROOT);
         String asName = v.replace(' ', '-').replace('_', '-');
         for (java.util.Map.Entry<Integer, String> e : COLOR_NAMES.entrySet()) {
            if (e.getValue().equals(asName)) {
               return TextColor.color(e.getKey());
            }
         }

         if (v.startsWith("#")) {
            return TextColor.fromHexString(v);
         } else if (v.matches("[0-9a-f]{6}")) {
            return TextColor.fromHexString("#" + v);
         } else {
            return net.kyori.adventure.text.format.NamedTextColor.NAMES.value(v.replace(' ', '_'));
         }
      }
   }

   private TextColor paletteColor(int id) {
      return this.freeColor(null);
   }

   /**
    * Color que no usa ningún otro equipo, al azar. Primero los colores de la paleta (todos, sin repetir);
    * cuando se acaban, los neutros (blanco, gris) y después colores nuevos generados que tampoco se repiten.
    */
   public TextColor freeColor(Team except) {
      List<TextColor> palette = this.colors();
      List<TextColor> free = new ArrayList<>();
      List<TextColor> freeNeutral = new ArrayList<>();
      for (TextColor c : palette) {
         if (!this.colorUsed(c, except) && (except == null || !c.equals(except.color()))) {
            (neutral(c) ? freeNeutral : free).add(c);
         }
      }

      if (free.isEmpty()) {
         free = freeNeutral;
      }

      if (!free.isEmpty()) {
         return config().getBoolean("teams.random-order", true) ? free.get(ThreadLocalRandom.current().nextInt(free.size())) : free.get(0);
      }

      // paleta agotada: color generado distinto de todos los que ya están en uso
      for (int tries = 0; tries < 200; tries++) {
         TextColor c = this.randomColor(this.nextId + tries);
         boolean close = false;
         for (Team t : this.teams.values()) {
            if (t != except && distance(t.color(), c) < 60) {
               close = true;
               break;
            }
         }

         if (!close) {
            return c;
         }
      }

      return this.randomColor(this.nextId);
   }

   private static int distance(TextColor a, TextColor b) {
      return Math.abs(a.red() - b.red()) + Math.abs(a.green() - b.green()) + Math.abs(a.blue() - b.blue());
   }

   /** Blanco, gris o negro: no cuentan como "color" al crear equipos automáticamente (se pueden elegir a mano). */
   private static boolean neutral(TextColor c) {
      int r = c.red(), g = c.green(), b = c.blue();
      return Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) < 40;
   }

   public boolean colorUsed(TextColor c, Team except) {
      for (Team t : this.teams.values()) {
         if (t != except && t.color().equals(c)) {
            return true;
         }
      }

      return false;
   }

   public boolean iconUsed(String icon, Team except) {
      for (Team t : this.teams.values()) {
         if (t != except && t.symbol().equals(icon)) {
            return true;
         }
      }

      return false;
   }

   public boolean nameUsed(String name, Team except) {
      for (Team t : this.teams.values()) {
         if (t != except && t.name().equalsIgnoreCase(name)) {
            return true;
         }
      }

      return false;
   }

   public void restyle(Team t, TextColor color, String icon, String name) {
      if (color != null) {
         t.setColor(color);
      }

      if (icon != null) {
         t.setSymbol(icon);
      }

      if (name != null) {
         t.setName(name);
      }

      this.changed();
   }

   public void join(Team t, UUID player) {
      Team old = this.teamOf(player);
      if (old != null) {
         old.members().remove(player);
         if (old.members().isEmpty()) {
            this.teams.remove(old.id());
         } else if (player.equals(old.leader())) {
            old.setLeader(old.members().iterator().next());
         }
      }

      t.members().add(player);
      this.byPlayer.put(player, t.id());
      this.nameOf(player);
      if (t.leader() == null) {
         t.setLeader(player);
      }

      this.changed();
   }

   public Team create(UUID leader) {
      if (this.teamOf(leader) != null) {
         return null;
      } else {
         Team t = this.newTeam(null, null);
         this.join(t, leader);
         t.setLeader(leader);
         return t;
      }
   }

   public Team pairPlayers(UUID a, UUID b) {
      Team t = this.newTeam(null, null);
      this.join(t, a);
      this.join(t, b);
      t.setLeader(a);
      return t;
   }

   public void invite(Team team, UUID target) {
      this.invites.put(target, team.id());
   }

   public Team accept(UUID player, int maxSize) {
      Integer id = this.invites.remove(player);
      if (id == null) {
         return null;
      } else {
         Team t = this.teams.get(id);
         if (t != null && t.size() < maxSize) {
            this.join(t, player);
            return t;
         } else {
            return null;
         }
      }
   }

   public Team pendingInvite(UUID player) {
      Integer id = this.invites.get(player);
      return id == null ? null : this.teams.get(id);
   }

   public void denyInvite(UUID player) {
      this.invites.remove(player);
   }

   public boolean hasInvite(UUID player) {
      return this.invites.containsKey(player);
   }

   public void remove(UUID player) {
      this.invites.remove(player);
      Team t = this.teamOf(player);
      if (t != null) {
         t.members().remove(player);
         this.byPlayer.remove(player);
         if (t.members().isEmpty()) {
            this.teams.remove(t.id());
         } else if (player.equals(t.leader())) {
            t.setLeader(t.members().iterator().next());
         }

         this.changed();
      }
   }

   /**
    * Elimina un equipo. Con la partida en curso (keepSolo) cada miembro queda en un equipo propio
    * para que siga contando como vivo; en el lobby quedan sin equipo.
    */
   public void disband(Team t, boolean keepSolo) {
      if (t == null || !this.teams.containsKey(t.id())) {
         return;
      }

      List<UUID> members = new ArrayList<>(t.members());
      this.teams.remove(t.id());
      this.invites.values().removeIf(id -> id == t.id());
      for (UUID u : members) {
         this.byPlayer.remove(u);
      }

      t.members().clear();
      if (keepSolo) {
         for (UUID u : members) {
            this.join(this.newTeam(null, null), u);
         }
      }

      this.changed();
   }

   /** Junta a estos jugadores en un equipo nuevo (los saca de los suyos). El primero es el líder. */
   public Team group(List<UUID> players) {
      if (players.isEmpty()) {
         return null;
      }

      Team t = this.newTeam(null, null);
      for (UUID u : players) {
         this.join(t, u);
      }

      t.setLeader(players.get(0));
      this.changed();
      return t;
   }

   /** Pasa un jugador a otro equipo (aunque esté lleno). */
   public void move(UUID player, Team to) {
      this.invites.remove(player);
      this.join(to, player);
   }

   /**
    * Mezcla solo a los que todavía no tienen equipo: primero completan equipos con lugar
    * (los más chicos primero) y el resto arma equipos nuevos. Los equipos ya hechos no se tocan.
    * Devuelve cuántos jugadores se repartieron.
    */
   public int fillRemaining(String mode, int requestedSize, List<UUID> players) {
      final int size = mode.equals("FFA") ? 1 : requestedSize;
      List<UUID> free = new ArrayList<>();
      for (UUID u : players) {
         if (this.teamOf(u) == null) {
            free.add(u);
         }
      }

      Collections.shuffle(free);
      Set<Integer> existing = new HashSet<>(this.teams.keySet());
      Team extra = null;
      for (UUID u : free) {
         Team target = this.teams
            .values()
            .stream()
            .filter(t -> existing.contains(t.id()) && t.size() < size)
            .min(Comparator.comparingInt(Team::size))
            .orElse(null);
         if (target == null) {
            if (extra == null || extra.size() >= size) {
               extra = this.newTeam(null, null);
            }

            target = extra;
         }

         this.join(target, u);
      }

      this.changed();
      return free.size();
   }

   /**
    * Randomizador seguro: reparte SOLO a los jugadores que no tienen equipo, armando equipos nuevos.
    * Los equipos ya creados (Chosen, premades, capitanes) no se tocan ni se completan.
    * En Rojo vs Azul los libres van al bando con menos jugadores. Devuelve cuántos se repartieron.
    */
   public int randomizeFree(String mode, int requestedSize, List<UUID> players) {
      final int size = mode.equals("FFA") ? 1 : Math.max(1, requestedSize);
      List<UUID> free = new ArrayList<>();
      for (UUID u : players) {
         if (this.teamOf(u) == null) {
            free.add(u);
         }
      }

      if (free.isEmpty()) {
         return 0;
      }

      Collections.shuffle(free);
      if (mode.equals("RED_VS_BLUE") && this.teams.size() >= 2) {
         for (UUID u : free) {
            Team target = this.teams.values().stream().min(Comparator.comparingInt(Team::size)).orElse(null);
            this.join(target, u);
         }
      } else if (mode.equals("RED_VS_BLUE")) {
         this.redVsBlue(free);
      } else {
         Team current = null;
         for (UUID u : free) {
            if (current == null || current.size() >= size) {
               current = this.newTeam(null, null);
            }

            this.join(current, u);
         }
      }

      this.randomized = true;
      this.changed();
      return free.size();
   }

   public void randomize(String mode, int requestedSize, List<UUID> players) {
      // En FFA cada uno juega solo (equipo de 1), sin importar el tamaño de equipo configurado
      final int size = mode.equals("FFA") ? 1 : requestedSize;

      this.clear();
      List<UUID> shuffled = new ArrayList<>(players);
      Collections.shuffle(shuffled);
      if (mode.equals("RED_VS_BLUE")) {
         this.redVsBlue(shuffled);
      } else {
         Team current = null;

         for (UUID p : shuffled) {
            if (current == null || current.size() >= size) {
               current = this.newTeam(null, null);
            }

            this.join(current, p);
         }
      }

      this.randomized = true;
      this.changed();
   }

   private void redVsBlue(List<UUID> shuffled) {
      Team red = this.newTeam(this.messages.plain("team.red"), TextColor.color(16730955));
      Team blue = this.newTeam(this.messages.plain("team.blue"), TextColor.color(4946943));

      for (int i = 0; i < shuffled.size(); i++) {
         this.join(i % 2 == 0 ? red : blue, shuffled.get(i));
      }
   }

   public void assignForStart(String mode, int requestedSize, List<UUID> players) {
      this.assignForStart(mode, requestedSize, players, true);
   }

   /**
    * @param fill en RANDOM: true = los que no tienen equipo completan los equipos ya armados;
    *             false = los equipos armados quedan como están y el resto va a equipos nuevos.
    */
   public void assignForStart(String mode, int requestedSize, List<UUID> players, boolean fill) {
      // En FFA cada uno juega solo (equipo de 1), sin importar el tamaño de equipo configurado
      final int size = mode.equals("FFA") ? 1 : requestedSize;

      List<UUID> shuffled = new ArrayList<>(players);
      Collections.shuffle(shuffled);
      // En RANDOM los equipos que se armaron antes de empezar se respetan siempre (antes se mezclaban)
      boolean premade = mode.equals("RANDOM") && this.teams.values().stream().anyMatch(t -> t.members().stream().filter(players::contains).count() >= 2);
      boolean keep = mode.equals("CHOSEN") || mode.equals("CAPTAINS") || premade || this.randomized && (mode.equals("RANDOM") || mode.equals("RED_VS_BLUE") || mode.equals("FFA"));
      if (keep) {
         for (Team t : new ArrayList<>(this.teams.values())) {
            t.members().removeIf(m -> !players.contains(m));
            if (t.members().isEmpty()) {
               this.teams.remove(t.id());
            } else if (!t.members().contains(t.leader())) {
               t.setLeader(t.members().iterator().next());
            }
         }

         this.byPlayer.keySet().removeIf(px -> !players.contains(px));
         if (premade && !fill && !this.randomized) {
            // Sin "fill": los que armaron equipo solos (1 jugador) entran al sorteo como los demás
            for (Team t : new ArrayList<>(this.teams.values())) {
               if (t.size() < 2) {
                  this.teams.remove(t.id());
                  t.members().forEach(this.byPlayer::remove);
               }
            }
         }

         this.invites.clear();
         Set<Integer> existing = new HashSet<>(this.teams.keySet());
         Team extra = null;

         for (UUID p : shuffled) {
            if (this.teamOf(p) == null) {
               Team target = this.teams
                  .values()
                  .stream()
                  .filter(tx -> existing.contains(tx.id()) && (mode.equals("RED_VS_BLUE") || mode.equals("CAPTAINS") || tx.size() < size)
                     && (!mode.equals("RANDOM") || fill || this.randomized))
                  .min(Comparator.comparingInt(Team::size))
                  .orElse(null);
               if (target == null) {
                  if (mode.equals("RANDOM")) {
                     if (extra == null || extra.size() >= size) {
                        extra = this.newTeam(null, null);
                     }

                     target = extra;
                  } else {
                     target = this.newTeam(null, null);
                  }
               }

               this.join(target, p);
            }
         }

         this.changed();
      } else {
         switch (mode) {
            case "RANDOM":
               this.clear();
               Team current = null;

               for (UUID px : shuffled) {
                  if (current == null || current.size() >= size) {
                     current = this.newTeam(null, null);
                  }

                  this.join(current, px);
               }
               break;
            case "RED_VS_BLUE":
               this.clear();
               this.redVsBlue(shuffled);
               break;
            default:
               this.clear();

               for (UUID px : shuffled) {
                  this.join(this.newTeam(null, null), px);
               }
         }

         this.changed();
      }
   }

   public Team addLateJoiner(UUID player, String mode, int size, Predicate<Team> eligible) {
      Team target = null;
      if (mode.equals("RED_VS_BLUE") || mode.equals("CAPTAINS")) {
         target = this.teams.values().stream().filter(eligible).min(Comparator.comparingInt(Team::size)).orElse(null);
      } else if (!mode.equals("FFA")) {
         target = this.teams.values().stream().filter(t -> t.size() < size).filter(eligible).min(Comparator.comparingInt(Team::size)).orElse(null);
      }

      if (target == null) {
         target = this.newTeam(null, null);
      }

      this.join(target, player);
      return target;
   }
}
