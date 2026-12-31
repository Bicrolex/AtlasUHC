package com.roccolanciotti.uhc.command;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.util.Text;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * /anuncio <mensaje>: anuncio del staff en el chat. Formato, sonido y título opcional en config.yml » announce.
 * Admite colores MiniMessage en el mensaje (<red>, <gold>, <b>...).
 */
public final class AnnounceCommand implements TabExecutor {
   private final UHCPlugin plugin;

   public AnnounceCommand(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   @Override
   public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
      if (!sender.hasPermission("uhc.admin")) {
         this.plugin.messages().send(sender, "no-permission");
         return true;
      }

      if (args.length == 0) {
         sender.sendMessage(Text.parse(this.plugin.messages().raw("prefix") + "<red>Uso: /anuncio <mensaje>"));
         return true;
      }

      String message = String.join(" ", args);
      var cfg = this.plugin.getConfig();
      List<String> lines = cfg.getStringList("announce.format");
      if (lines.isEmpty()) {
         lines = List.of("", "<gold><b>» ANUNCIO «</b></gold>", "<white>{message}", "<gray>— {player}", "");
      }

      String who = sender instanceof Player p ? p.getName() : "Staff";
      for (String line : lines) {
         Bukkit.broadcast(Text.parse(line.replace("{message}", message).replace("{player}", who)));
      }

      String soundId = cfg.getString("announce.sound", "minecraft:block.note_block.pling");
      Sound sound = null;
      if (soundId != null && !soundId.isBlank() && !soundId.equalsIgnoreCase("none")) {
         try {
            sound = Sound.sound(Key.key(soundId.toLowerCase(Locale.ROOT)), Sound.Source.MASTER, (float)cfg.getDouble("announce.volume", 1.0),
               (float)cfg.getDouble("announce.pitch", 1.0));
         } catch (Exception ex) {
            sender.sendMessage(Text.parse(this.plugin.messages().raw("prefix") + "<red>Sonido inválido en config.yml (announce.sound): " + soundId));
         }
      }

      boolean title = cfg.getBoolean("announce.title", false);
      for (Player p : Bukkit.getOnlinePlayers()) {
         if (sound != null) {
            p.playSound(sound, Sound.Emitter.self());
         }

         if (title) {
            p.showTitle(Title.title(Text.parse(cfg.getString("announce.title-text", "<gold><b>ANUNCIO")), Text.parse(message)));
         }
      }

      return true;
   }

   @Override
   public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
      return List.of();
   }
}
