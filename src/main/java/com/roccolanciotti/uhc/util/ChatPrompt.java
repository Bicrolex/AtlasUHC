package com.roccolanciotti.uhc.util;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class ChatPrompt {
   private static final Map<UUID, Consumer<String>> PENDING = new ConcurrentHashMap<>();
   private static final List<String> CANCEL = List.of("cancel", "cancelar", "-");

   private ChatPrompt() {
   }

   public static void ask(Player p, Consumer<String> onAnswer) {
      PENDING.put(p.getUniqueId(), onAnswer);
   }

   public static boolean handle(JavaPlugin plugin, Player p, String text, Runnable onCancel) {
      Consumer<String> c = PENDING.remove(p.getUniqueId());
      if (c == null) {
         return false;
      } else {
         String answer = text.trim();
         Bukkit.getScheduler().runTask(plugin, () -> {
            if (CANCEL.contains(answer.toLowerCase(Locale.ROOT))) {
               onCancel.run();
            } else {
               c.accept(answer);
            }
         });
         return true;
      }
   }

   public static void forget(UUID u) {
      PENDING.remove(u);
   }
}
