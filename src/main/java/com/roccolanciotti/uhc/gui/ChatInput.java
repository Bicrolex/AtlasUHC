package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.util.Text;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Pedir un valor por el chat (como el otro plugin): se cierra el menú, el jugador escribe
 * el valor (o "cancel") y se vuelve a abrir el menú. El mensaje no se manda al chat.
 * El handler devuelve null si el valor sirvió, o el mensaje de error para mostrar.
 */
public final class ChatInput implements Listener {
   private static final long TIMEOUT_MS = 60000L;
   private static ChatInput instance;
   private final UHCPlugin plugin;
   private final Map<UUID, Pending> pending = new ConcurrentHashMap<>();

   private record Pending(Function<String, String> handler, Menu reopen, long expires) {
   }

   public ChatInput(UHCPlugin plugin) {
      this.plugin = plugin;
      instance = this;
   }

   public static void request(Player p, String prompt, Menu reopen, Function<String, String> handler) {
      if (instance == null) {
         return;
      }

      instance.pending.put(p.getUniqueId(), new Pending(handler, reopen, System.currentTimeMillis() + TIMEOUT_MS));
      p.closeInventory();
      p.sendMessage(Text.parse(instance.plugin.messages().raw("prefix") + prompt));
   }

   @EventHandler(priority = EventPriority.LOWEST)
   public void onChat(AsyncChatEvent e) {
      Player p = e.getPlayer();
      Pending req = this.pending.remove(p.getUniqueId());
      if (req == null) {
         return;
      }

      e.setCancelled(true);
      String text = PlainTextComponentSerializer.plainText().serialize(e.message()).trim();
      String prefix = this.plugin.messages().raw("prefix");
      Bukkit.getScheduler().runTask(this.plugin, () -> {
         if (System.currentTimeMillis() > req.expires()) {
            p.sendMessage(Text.parse(prefix + "<red>El tiempo para la operación ha expirado."));
         } else if (text.equalsIgnoreCase("cancel") || text.equalsIgnoreCase("cancelar")) {
            p.sendMessage(Text.parse(prefix + "<red>La operación ha sido cancelada."));
         } else {
            String error;
            try {
               error = req.handler().apply(text);
            } catch (Throwable ex) {
               error = "<red>El resultado introducido es inválido.";
            }

            if (error != null) {
               p.sendMessage(Text.parse(prefix + error));
            }
         }

         if (req.reopen() != null && p.isOnline()) {
            req.reopen().open();
         }
      });
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent e) {
      this.pending.remove(e.getPlayer().getUniqueId());
   }

   /** "3600", "1h", "60m", "90s", "1h30m" -> segundos; -1 si no se entiende. */
   public static long parseTime(String raw) {
      String s = raw.trim().toLowerCase(Locale.ROOT).replace(" ", "");
      if (s.matches("\\d+")) {
         return Long.parseLong(s);
      }

      if (!s.matches("(\\d+[hms])+")) {
         return -1L;
      }

      long total = 0L;
      java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+)([hms])").matcher(s);
      while (m.find()) {
         long n = Long.parseLong(m.group(1));
         total += switch (m.group(2)) {
            case "h" -> n * 3600L;
            case "m" -> n * 60L;
            default -> n;
         };
      }

      return total;
   }
}
