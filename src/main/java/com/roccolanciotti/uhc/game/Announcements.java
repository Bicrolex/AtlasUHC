package com.roccolanciotti.uhc.game;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.util.Messages;
import com.roccolanciotti.uhc.util.Text;
import java.time.Duration;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import net.kyori.adventure.title.Title.Times;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

/**
 * Anuncios grandes de la partida (PvP, meetup, cierre del borde y ganador): mensaje en el chat y título en pantalla.
 * Se editan o desactivan desde /uhc anuncios (se guardan en config.yml » announcements).
 * Texto vacío = el texto predeterminado del archivo de mensajes.
 */
public final class Announcements {
   public static final List<String> EVENTS = List.of("pvp", "meetup", "border-closed", "win");

   private Announcements() {
   }

   private static UHCPlugin plugin() {
      return org.bukkit.plugin.java.JavaPlugin.getPlugin(UHCPlugin.class);
   }

   private static ConfigurationSection section(String event) {
      ConfigurationSection root = plugin().getConfig().getConfigurationSection("announcements");
      if (root == null) {
         root = plugin().getConfig().createSection("announcements");
      }

      ConfigurationSection s = root.getConfigurationSection(event);
      return s != null ? s : root.createSection(event);
   }

   public static boolean enabled() {
      return plugin().getConfig().getBoolean("announcements.enabled", true);
   }

   public static boolean chatOn(String event) {
      return enabled() && section(event).getBoolean("chat", true);
   }

   public static boolean titleOn(String event) {
      return enabled() && section(event).getBoolean("title", true);
   }

   public static String text(String event, String field) {
      return section(event).getString(field, "");
   }

   public static int titleSeconds(String event) {
      return Math.max(1, Math.min(30, section(event).getInt("title-seconds", event.equals("win") ? 8 : 3)));
   }

   public static void set(String event, String field, Object value) {
      section(event).set(field, value);
      plugin().saveConfig();
   }

   /** Clave del texto predeterminado de cada parte. */
   public static String defaultKey(String event, String field, boolean team) {
      return switch (field) {
         case "chat-text" -> switch (event) {
            case "pvp" -> "announce.pvp-enabled";
            case "meetup" -> "announce.meetup";
            case "border-closed" -> "border.closed";
            default -> team ? "win.team" : "win.solo";
         };
         case "title-text" -> event.equals("win") ? "title.winner" : "announce-title." + event;
         default -> event.equals("win") ? (team ? "title.winner-sub-team" : "title.winner-sub") : "announce-title." + event + "-sub";
      };
   }

   /** Texto (MiniMessage) que se va a usar: el personalizado o el predeterminado. */
   public static String resolved(String event, String field, boolean team) {
      String custom = text(event, field);
      if (custom != null && custom.trim().equals("-")) {
         return "";
      }

      return custom != null && !custom.isBlank() ? custom : plugin().messages().raw(defaultKey(event, field, team));
   }

   /** Dispara el anuncio para todos. placeholders: pares clave/valor ({players}, {team}, {winner}...). */
   public static void fire(String event, boolean team, String... placeholders) {
      UHCPlugin plugin = plugin();
      Messages m = plugin.messages();
      if (chatOn(event) && !resolved(event, "chat-text", team).isBlank()) {
         Component prefix = Text.parse(m.fill(m.raw("prefix")));
         Bukkit.getServer().sendMessage(prefix.append(Text.parse(m.fill(resolved(event, "chat-text", team), placeholders))));
      }

      if (titleOn(event)) {
         Title t = title(event, team, placeholders);
         for (Player p : Bukkit.getOnlinePlayers()) {
            p.showTitle(t);
         }
      }
   }

   public static Title title(String event, boolean team, String... placeholders) {
      Messages m = plugin().messages();
      return Title.title(
         Text.parse(m.fill(resolved(event, "title-text", team), placeholders)),
         Text.parse(m.fill(resolved(event, "subtitle-text", team), placeholders)),
         Times.times(Duration.ofMillis(400L), Duration.ofSeconds(titleSeconds(event)), Duration.ofMillis(1000L))
      );
   }

   /** Vista previa solo para quien está editando. */
   public static void preview(Player p, String event) {
      Messages m = plugin().messages();
      String[] ph = sample(p, event);
      boolean team = event.equals("win");
      p.sendMessage(Text.parse(m.fill(m.raw("prefix"))).append(Text.parse(m.fill(resolved(event, "chat-text", team), ph))));
      p.showTitle(title(event, team, ph));
   }

   private static String[] sample(Player p, String event) {
      return event.equals("win")
         ? new String[]{"team", "Los Mejores", "players", p.getName() + ", Steve", "winner", "Los Mejores", "kills", "7"}
         : new String[]{};
   }
}
