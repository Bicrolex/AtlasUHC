package com.roccolanciotti.uhc.settings;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.gui.OptionFormat;
import com.roccolanciotti.uhc.util.Messages;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.scheduler.BukkitTask;

public final class SettingsManager {
   private final UHCPlugin plugin;
   private GameSettings defaults;
   private GameSettings current;
   private final Map<Option, BukkitTask> pendingAnnounce = new HashMap<>();

   public SettingsManager(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   public void load() {
      this.reloadDefaults();
      this.current = this.defaults.copy();
   }

   public void reloadDefaults() {
      this.defaults = GameSettings.load(this.plugin.getConfig().getConfigurationSection("game"));
   }

   public GameSettings defaults() {
      return this.defaults;
   }

   public GameSettings current() {
      return this.current;
   }

   public void resetToDefaults() {
      this.cancelAnnouncements();
      this.current = this.defaults.copy();
   }

   public void replace(GameSettings settings) {
      this.cancelAnnouncements();
      this.current = settings;
   }

   public String change(Option o, CommandSender by, Function<GameSettings, String> mutation) {
      Object before = this.current.snapshot(o);
      String error = mutation.apply(this.current);
      if (error == null) {
         error = this.plugin.game().checkChange(o);
      }

      if (error != null) {
         this.current.restore(o, before);
         return error;
      } else {
         if (!Objects.equals(before, this.current.get(o))) {
            this.plugin.game().afterChange(o, by);
         }

         return null;
      }
   }

   public void announceLater(Option o) {
      BukkitTask old = this.pendingAnnounce.remove(o);
      if (old != null) {
         old.cancel();
      }

      this.pendingAnnounce.put(o, Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
         this.pendingAnnounce.remove(o);
         Messages m = this.plugin.messages();
         m.broadcast("config.changed-broadcast", "option", m.plain(o.messageKey() + ".name"), "value", OptionFormat.value(m, this.current, o));
      }, 40L));
   }

   private void cancelAnnouncements() {
      this.pendingAnnounce.values().forEach(BukkitTask::cancel);
      this.pendingAnnounce.clear();
   }
}
