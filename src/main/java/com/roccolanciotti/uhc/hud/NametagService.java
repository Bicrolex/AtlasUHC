package com.roccolanciotti.uhc.hud;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.team.Team;
import com.roccolanciotti.uhc.util.HudHelper;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Team.OptionStatus;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

/**
 * Nombres sobre la cabeza con colores hex.
 *
 * Minecraft solo deja 16 colores para el nombre del scoreboard. Para los equipos cuyo color no es
 * uno de esos 16, HudService esconde el nombre normal (solo para los que lo verían de color) y acá se
 * muestra un TextDisplay que sigue al jugador, con el ícono, el nick del color exacto y la vida debajo.
 * La visibilidad copia la regla del nombre normal de cada espectador (ALWAYS / FOR_OTHER_TEAMS / NEVER).
 */
public final class NametagService implements Listener {
   private final UHCPlugin plugin;
   /** Por jugador: [0] = con vida debajo, [1] = sin vida. */
   private final Map<UUID, TextDisplay[]> displays = new HashMap<>();
   private final Map<UUID, Component[]> lastText = new HashMap<>();
   /** Qué display ve cada espectador de cada jugador: clave viewer|target → 0, 1 o -1. */
   private final Map<String, Integer> shown = new HashMap<>();
   private final Map<UUID, Boolean> lastSneak = new HashMap<>();
   private BukkitTask task;

   public NametagService(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   public static boolean enabled(UHCPlugin plugin) {
      return plugin.getConfig().getBoolean("teams.hex-nametags", true);
   }

   /** true si Minecraft puede mostrar este color tal cual en el nombre (es uno de los 16). */
   public static boolean isVanillaColor(TextColor c) {
      return c == null || NamedTextColor.namedColor(c.value()) != null;
   }

   /** Si el nombre sobre la cabeza va con el color del equipo (y no blanco). */
   public static boolean nameUsesTeamColor() {
      try {
         return Team.colorNames() || Team.colorNametag();
      } catch (Throwable t) {
         return false;
      }
   }

   public void start() {
      Bukkit.getPluginManager().registerEvents(this, this.plugin);
      this.task = Bukkit.getScheduler().runTaskTimer(this.plugin, this::tick, 20L, 1L);
   }

   public void stop() {
      if (this.task != null) {
         this.task.cancel();
         this.task = null;
      }

      for (UUID u : new ArrayList<>(this.displays.keySet())) {
         this.remove(u);
      }
   }

   private void remove(UUID u) {
      TextDisplay[] d = this.displays.remove(u);
      if (d != null) {
         for (TextDisplay td : d) {
            if (td != null && td.isValid()) {
               td.remove();
            }
         }
      }

      this.lastText.remove(u);
      this.lastSneak.remove(u);
      this.shown.keySet().removeIf(k -> k.endsWith("|" + u));
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent e) {
      UUID u = e.getPlayer().getUniqueId();
      this.remove(u);
      this.shown.keySet().removeIf(k -> k.startsWith(u + "|"));
   }

   private TextDisplay spawn(Player target) {
      Location l = target.getLocation();
      return target.getWorld().spawn(l, TextDisplay.class, td -> {
         td.setPersistent(false);
         td.setVisibleByDefault(false);
         td.setBillboard(Display.Billboard.CENTER);
         td.setSeeThrough(true);
         td.setShadowed(false);
         td.setDefaultBackground(true);
         td.setTeleportDuration(2);
         td.setViewRange(1.0F);
         td.setTransformation(new Transformation(new Vector3f(0.0F, 0.0F, 0.0F), new AxisAngle4f(), new Vector3f(1.0F, 1.0F, 1.0F), new AxisAngle4f()));
      });
   }

   private void tick() {
      if (!enabled(this.plugin) || !nameUsesTeamColor()) {
         if (!this.displays.isEmpty()) {
            for (UUID u : new ArrayList<>(this.displays.keySet())) {
               this.remove(u);
            }
         }

         return;
      }

      HudService hud = this.plugin.hud();
      Set<UUID> keep = new HashSet<>();
      for (Player target : Bukkit.getOnlinePlayers()) {
         Team t = this.plugin.teams().teamOf(target.getUniqueId());
         if (t == null || isVanillaColor(t.color()) || target.getGameMode() == GameMode.SPECTATOR || target.isDead()) {
            continue;
         }

         String teamKey = "uhc_t" + t.id();
         // ¿alguien lo tiene que ver con el display? (si nadie, no se crea nada)
         boolean anyViewer = false;
         for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer != target && hud.customTagVis(viewer.getUniqueId(), teamKey) != null) {
               anyViewer = true;
               break;
            }
         }

         if (!anyViewer) {
            continue;
         }

         keep.add(target.getUniqueId());
         TextDisplay[] d = this.displays.get(target.getUniqueId());
         if (d == null || d[0] == null || !d[0].isValid() || d[1] == null || !d[1].isValid()) {
            this.remove(target.getUniqueId());
            d = new TextDisplay[]{this.spawn(target), this.spawn(target)};
            this.displays.put(target.getUniqueId(), d);
         }

         // texto
         Component name = t.prefix().append(Component.text(target.getName(), t.color()));
         Component hp = Component.text(HudHelper.displayHealth(target) + " ", NamedTextColor.WHITE)
            .append(this.plugin.messages().get("hud.below-name"));
         Component withHp = name.append(Component.newline()).append(hp);
         Component[] last = this.lastText.get(target.getUniqueId());
         if (last == null || !Objects.equals(last[0], withHp) || !Objects.equals(last[1], name)) {
            // el display de dos líneas crece hacia arriba: el nombre queda a la misma altura que el de una línea
            d[0].text(withHp);
            d[1].text(name);
            this.lastText.put(target.getUniqueId(), new Component[]{withHp, name});
         }

         // agachado: como el nombre normal, más tenue y sin verse a través de paredes
         boolean sneak = target.isSneaking();
         if (!Objects.equals(this.lastSneak.get(target.getUniqueId()), sneak)) {
            for (TextDisplay td : d) {
               td.setSeeThrough(!sneak);
               td.setTextOpacity((byte)(sneak ? 0x60 : -1));
            }

            this.lastSneak.put(target.getUniqueId(), sneak);
         }

         // posición: arriba de la cabeza, siguiendo al jugador
         Location to = target.getLocation().add(0.0, target.getHeight() + 0.25, 0.0);
         to.setYaw(0.0F);
         to.setPitch(0.0F);
         for (TextDisplay td : d) {
            if (td.getWorld() != to.getWorld()) {
               td.teleport(to);
            } else if (td.getLocation().distanceSquared(to) > 1.0E-4) {
               td.teleport(to);
            }
         }

         // a quién se le muestra cada uno
         boolean invisible = target.hasPotionEffect(PotionEffectType.INVISIBILITY);
         for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer == target) {
               continue;
            }

            int want = -1;
            OptionStatus vis = hud.customTagVis(viewer.getUniqueId(), teamKey);
            if (vis != null && viewer.getWorld() == target.getWorld() && viewer.canSee(target)) {
               boolean sameTeam = t.members().contains(viewer.getUniqueId());
               boolean allowed = switch (vis) {
                  case ALWAYS -> true;
                  case FOR_OTHER_TEAMS -> !sameTeam;
                  case FOR_OWN_TEAM -> sameTeam;
                  default -> false;
               };
               if (allowed && (!invisible || sameTeam || viewer.getGameMode() == GameMode.SPECTATOR)) {
                  want = hud.healthShown(viewer.getUniqueId()) ? 0 : 1;
               }
            }

            String key = viewer.getUniqueId() + "|" + target.getUniqueId();
            Integer cur = this.shown.get(key);
            if (cur == null || cur != want) {
               for (int i = 0; i < 2; i++) {
                  if (i == want) {
                     viewer.showEntity(this.plugin, d[i]);
                  } else {
                     viewer.hideEntity(this.plugin, d[i]);
                  }
               }

               this.shown.put(key, want);
            }
         }
      }

      for (UUID u : new ArrayList<>(this.displays.keySet())) {
         if (!keep.contains(u)) {
            this.remove(u);
         }
      }
   }
}
