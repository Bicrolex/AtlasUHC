package com.roccolanciotti.uhc.team;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

public final class Team {
   private final int id;
   private volatile String name;
   private volatile TextColor color;
   private volatile String symbol;
   private final Set<UUID> members = Collections.synchronizedSet(new LinkedHashSet<>());
   private volatile UUID leader;

   public Team(int id, String name, TextColor color, String symbol) {
      this.id = id;
      this.name = name;
      this.color = color;
      this.symbol = symbol;
   }

   public int id() {
      return this.id;
   }

   public String name() {
      return this.name;
   }

   public TextColor color() {
      return this.color;
   }

   /**
    * Si el color del equipo pinta también el nombre de los jugadores (config.yml » teams.color-name).
    * Por defecto no: el color va solo en el ícono.
    */
   public static boolean colorNames() {
      try {
         return org.bukkit.plugin.java.JavaPlugin.getPlugin(com.roccolanciotti.uhc.UHCPlugin.class).getConfig().getBoolean("teams.color-name", false);
      } catch (Throwable t) {
         return false;
      }
   }

   /** Color del nombre del jugador (blanco salvo que teams.color-name esté activado). */
   public static TextColor nameColor(Team t) {
      return t != null && colorNames() ? t.color() : NamedTextColor.WHITE;
   }

   /**
    * Color del equipo del scoreboard. Minecraft usa este color para el brillo (glowing):
    * con PermaGlow activo se usa el color del equipo para que cada uno brille con el color de su team.
    */
   /** Color del nombre en el tabulador: el del equipo (teams.color-tab: false = blanco). */
   public static TextColor tabColor(Team t) {
      try {
         if (t != null && org.bukkit.plugin.java.JavaPlugin.getPlugin(com.roccolanciotti.uhc.UHCPlugin.class).getConfig().getBoolean("teams.color-tab", true)) {
            return t.color();
         }
      } catch (Throwable ignored) {
      }

      return nameColor(t);
   }

   public NamedTextColor nametagColor() {
      return colorNames() || colorNametag() || glowTeamColor() ? NamedTextColor.nearestTo(this.color) : NamedTextColor.WHITE;
   }

   /** Nombre sobre la cabeza con el color del equipo (teams.color-nametag). */
   public static boolean colorNametag() {
      try {
         return org.bukkit.plugin.java.JavaPlugin.getPlugin(com.roccolanciotti.uhc.UHCPlugin.class).getConfig().getBoolean("teams.color-nametag", true);
      } catch (Throwable t) {
         return false;
      }
   }

   /** En FFA cada jugador también tiene su color (e ícono) en el tab y sobre la cabeza (teams.ffa-colors). */
   public static boolean ffaColors() {
      try {
         return org.bukkit.plugin.java.JavaPlugin.getPlugin(com.roccolanciotti.uhc.UHCPlugin.class).getConfig().getBoolean("teams.ffa-colors", true);
      } catch (Throwable t) {
         return false;
      }
   }

   public static boolean glowTeamColor() {
      try {
         com.roccolanciotti.uhc.UHCPlugin plugin = org.bukkit.plugin.java.JavaPlugin.getPlugin(com.roccolanciotti.uhc.UHCPlugin.class);
         return plugin.getConfig().getBoolean("teams.glow-team-color", true)
            && plugin.game().state().running()
            && plugin.scenarios().isEnabled("permaglow");
      } catch (Throwable t) {
         return false;
      }
   }

   public String symbol() {
      return this.symbol;
   }

   public Component prefix() {
      if (colorNames()) {
         return Component.text("[" + this.symbol + "] ", this.color);
      } else {
         return Component.text("[", NamedTextColor.GRAY)
            .append(Component.text(this.symbol, this.color))
            .append(Component.text("] ", NamedTextColor.GRAY));
      }
   }

   public String miniTag() {
      String hex = this.color.asHexString();
      String safeName = this.name.replace("<", "\\<");
      return colorNames()
         ? "<" + hex + ">[" + this.symbol + "] " + safeName + "</" + hex + ">"
         : "<gray>[</gray><" + hex + ">" + this.symbol + "</" + hex + "><gray>]</gray> <white>" + safeName + "</white>";
   }

   public void setName(String name) {
      this.name = name;
   }

   public void setColor(TextColor color) {
      this.color = color;
   }

   public void setSymbol(String symbol) {
      this.symbol = symbol;
   }

   public Set<UUID> members() {
      return this.members;
   }

   public UUID leader() {
      return this.leader;
   }

   public void setLeader(UUID leader) {
      this.leader = leader;
   }

   public int size() {
      return this.members.size();
   }
}
