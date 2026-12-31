package com.roccolanciotti.uhc.listener;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.team.Team;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.TranslationArgument;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerAdvancementDoneEvent;

/**
 * Logros en el chat con Anonymous o Secret Teams: el mensaje de Minecraft muestra el nombre real con el
 * color del equipo, así que se reemplaza por uno por cada jugador:
 *  - Anonymous: los vivos ven el nombre del disfraz.
 *  - Secret Teams: los vivos ven el nombre sin color ni ícono de equipo (salvo sus compañeros).
 * Los muertos, espectadores y el staff ven el nombre real.
 */
public final class AdvancementListener implements Listener {
   private final UHCPlugin plugin;

   public AdvancementListener(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   private boolean on(String id) {
      return this.plugin.scenarios() != null && this.plugin.scenarios().isEnabled(id) && this.plugin.game().state().running();
   }

   @EventHandler(priority = EventPriority.HIGH)
   public void onAdvancement(PlayerAdvancementDoneEvent e) {
      Component msg = e.message();
      boolean anon = this.on("anonymous");
      boolean secret = this.on("secret-teams");
      if (msg == null || !anon && !secret) {
         return;
      }

      Player p = e.getPlayer();
      e.message(null);
      Team t = this.plugin.teams().teamOf(p.getUniqueId());
      String disguise = anon ? this.plugin.scenarios().anonymous().disguiseName() : p.getName();
      Component realName = t != null ? t.prefix().append(Component.text(p.getName(), Team.nameColor(t))) : Component.text(p.getName());
      Component plainName = Component.text(anon ? disguise : p.getName(), NamedTextColor.WHITE);
      Component forInsiders = replaceName(msg, realName);
      Component forOthers = replaceName(msg, plainName);

      for (Player v : Bukkit.getOnlinePlayers()) {
         boolean dead = !this.plugin.game().isAlive(v.getUniqueId()) || v.getGameMode() == GameMode.SPECTATOR;
         boolean insider = dead || v.hasPermission("uhc.admin") || v.equals(p) || !anon && t != null && t.members().contains(v.getUniqueId());
         v.sendMessage(insider ? forInsiders : forOthers);
      }

      Bukkit.getConsoleSender().sendMessage(forInsiders);
   }

   /** El mensaje de logro es "chat.type.advancement.*" con el jugador como primer argumento. */
   private static Component replaceName(Component msg, Component name) {
      if (msg instanceof TranslatableComponent tc && !tc.arguments().isEmpty()) {
         List<TranslationArgument> args = new ArrayList<>(tc.arguments());
         args.set(0, TranslationArgument.component(name));
         return tc.arguments(args);
      }

      return msg;
   }
}
