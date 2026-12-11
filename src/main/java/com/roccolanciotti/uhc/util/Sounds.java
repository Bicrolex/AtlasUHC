package com.roccolanciotti.uhc.util;

import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.kyori.adventure.key.InvalidKeyException;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.sound.Sound.Source;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.java.JavaPlugin;

public final class Sounds {
   public static final String PVP = "pvp";
   public static final String MEETUP = "meetup";
   public static final String DEATH = "death";
   public static final String WIN = "win";
   private static final Map<String, String> DEFAULTS = Map.of(
      "pvp", "block.beacon.activate", "meetup", "block.beacon.activate", "death", "block.conduit.deactivate", "win", "ui.toast.challenge_complete"
   );
   private static final Set<String> WARNED = new HashSet<>();

   private Sounds() {
   }

   public static void play(JavaPlugin plugin, String event) {
      ConfigurationSection s = plugin.getConfig().getConfigurationSection("sounds." + event);
      if (s == null || s.getBoolean("enabled", true)) {
         String name = s == null ? DEFAULTS.get(event) : s.getString("sound", DEFAULTS.get(event));
         float volume = s == null ? 1.0F : (float)s.getDouble("volume", 1.0);
         float pitch = s == null ? 1.0F : (float)s.getDouble("pitch", 1.0);
         if (name != null && !name.isBlank()) {
            try {
               Key key = Key.key(name.trim().toLowerCase(Locale.ROOT));
               Sound sound = Sound.sound(key, Source.MASTER, volume, pitch);
               Bukkit.getServer().playSound(sound);
            } catch (InvalidKeyException var8) {
               if (WARNED.add(event)) {
                  plugin.getLogger()
                     .warning("Sonido inválido en sounds." + event + ": " + name + " (usar el formato de Minecraft, por ejemplo block.beacon.activate)");
               }
            }
         }
      }
   }
}
