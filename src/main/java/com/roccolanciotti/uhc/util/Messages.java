package com.roccolanciotti.uhc.util;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public final class Messages {
   private final JavaPlugin plugin;
   private YamlConfiguration file;
   private YamlConfiguration fallback;

   public Messages(JavaPlugin plugin) {
      this.plugin = plugin;
   }

   public void load(String language) {
      for (String lang : List.of("es", "en")) {
         String name = "messages_" + lang + ".yml";
         File f = new File(this.plugin.getDataFolder(), name);
         if (!f.exists()) {
            this.plugin.saveResource(name, false);
         } else {
            this.upgrade(f, name);
         }
      }

      String langx = "en".equalsIgnoreCase(language) ? "en" : "es";
      this.file = YamlConfiguration.loadConfiguration(new File(this.plugin.getDataFolder(), "messages_" + langx + ".yml"));
      InputStream stream = this.plugin.getResource("messages_" + langx + ".yml");
      this.fallback = stream == null ? new YamlConfiguration() : YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
   }

   private void upgrade(File f, String name) {
      InputStream stream = this.plugin.getResource(name);
      if (stream != null) {
         int want = YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8)).getInt("messages-version", 1);
         int have = YamlConfiguration.loadConfiguration(f).getInt("messages-version", 1);
         if (have < want) {
            File backup = new File(f.getParentFile(), name + ".v" + have + ".bak");
            if (backup.exists() && !backup.delete()) {
               this.plugin.getLogger().warning("No se pudo reemplazar la copia " + backup.getName());
            }

            if (!f.renameTo(backup)) {
               this.plugin.getLogger().warning("No se pudo actualizar " + name + ": se siguen usando los textos viejos.");
            } else {
               this.plugin.saveResource(name, true);
               this.plugin
                  .getLogger()
                  .warning(
                     name
                        + " se actualizó a la versión "
                        + want
                        + " de los mensajes; la copia anterior quedó en "
                        + backup.getName()
                        + " (si lo habías personalizado, pasá tus cambios al archivo nuevo)."
                  );
            }
         }
      }
   }

   public String raw(String key) {
      String v = this.file.getString(key);
      if (v == null) {
         v = this.fallback.getString(key);
      }

      return v == null ? key : v;
   }

   public List<String> rawList(String key) {
      List<String> v = this.file.getStringList(key);
      if (v.isEmpty()) {
         v = this.fallback.getStringList(key);
      }

      return v;
   }

   public String fill(String template, String... placeholders) {
      String s = Text.legacyToMini(template);

      for (int i = 0; i + 1 < placeholders.length; i += 2) {
         s = s.replace("{" + placeholders[i] + "}", Text.escape(placeholders[i + 1]));
      }

      return s;
   }

   public String fillRich(String template, String... placeholders) {
      String s = Text.legacyToMini(template);

      for (int i = 0; i + 1 < placeholders.length; i += 2) {
         s = s.replace("{" + placeholders[i] + "}", Text.legacyToMini(placeholders[i + 1]));
      }

      return s;
   }

   public Component get(String key, String... placeholders) {
      return Text.parse(this.fill(this.raw(key), placeholders));
   }

   public Component item(String key, String... placeholders) {
      return Text.item(this.fill(this.raw(key), placeholders));
   }

   public List<Component> itemLines(String key, String... placeholders) {
      List<Component> out = new ArrayList<>();

      for (String line : this.rawList(key)) {
         out.add(Text.item(this.fill(line, placeholders)));
      }

      return out;
   }

   public String plain(String key, String... placeholders) {
      return PlainTextComponentSerializer.plainText().serialize(this.get(key, placeholders));
   }

   public Component prefixed(String key, String... placeholders) {
      return Text.parse(this.fill(this.raw("prefix"), placeholders)).append(this.get(key, placeholders));
   }

   public void send(Audience to, String key, String... placeholders) {
      to.sendMessage(this.prefixed(key, placeholders));
   }

   public void action(Audience to, String key, String... placeholders) {
      if (to instanceof org.bukkit.entity.Player p) {
         com.roccolanciotti.uhc.hud.HeadLocator.actionBarUsed(p.getUniqueId());
      }

      to.sendActionBar(this.get(key, placeholders));
   }

   /** Mensaje en la barra de acción a todos (no ensucia el chat). */
   public void actionAll(String key, String... placeholders) {
      Component c = this.get(key, placeholders);
      for (org.bukkit.entity.Player p : Bukkit.getOnlinePlayers()) {
         com.roccolanciotti.uhc.hud.HeadLocator.actionBarUsed(p.getUniqueId());
         p.sendActionBar(c);
      }
   }

   public void broadcast(String key, String... placeholders) {
      Bukkit.getServer().sendMessage(this.prefixed(key, placeholders));
   }
}
