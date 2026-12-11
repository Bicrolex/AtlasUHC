package com.roccolanciotti.uhc.hud;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.settings.GameSettings;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.team.Team;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.object.ObjectContents;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * Locator bar con cabezas, mostrada en la zona de la boss bar (arriba de la pantalla).
 * Cada cabeza se ubica según hacia dónde mirás (campo de visión de 120°) con precisión de
 * 4 píxeles y se actualiza cada 2 ticks (solo manda paquete si algo cambió).
 * Muestra solo a los compañeros de equipo o a todos, según la opción "locator-targets".
 * Los que quedan fuera de la vista se marcan con ◀ / ▶ en los costados.
 */
public final class HeadLocator {
   /** Ancho de la barra en "unidades" (un espacio = 4 px). */
   private static final int WIDTH = 64;
   /** Una cabeza ocupa ~2 unidades (8 px). */
   private static final int HEAD = 2;
   private static final double HALF_FOV = 60.0;
   private final UHCPlugin plugin;
   private final Map<UUID, BossBar> bars = new ConcurrentHashMap<>();
   private final Map<UUID, Component> last = new ConcurrentHashMap<>();

   public HeadLocator(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   /** Compatibilidad: antes compartía la barra de acción; ahora usa la boss bar y no hace falta. */
   public static void actionBarUsed(UUID id) {
   }

   /** true = barra con cabezas del plugin (y la de vanilla apagada). */
   public static boolean headsMode(GameSettings s) {
      return s.bool(Options.LOCATOR_BAR) && s.choice(Options.LOCATOR_STYLE).equals("HEADS");
   }

   public void start() {
      Bukkit.getScheduler().runTaskTimer(this.plugin, this::tick, 40L, 2L);
   }

   private void hide(Player p) {
      BossBar bar = this.bars.remove(p.getUniqueId());
      this.last.remove(p.getUniqueId());
      if (bar != null) {
         p.hideBossBar(bar);
      }
   }

   private void tick() {
      GameSettings s = this.plugin.game().settings();
      boolean active = headsMode(s) && this.plugin.game().state().playing();
      // Limpia barras de jugadores desconectados
      Iterator<UUID> it = this.bars.keySet().iterator();
      while (it.hasNext()) {
         UUID id = it.next();
         if (Bukkit.getPlayer(id) == null) {
            it.remove();
            this.last.remove(id);
         }
      }

      boolean teamOnly = !s.choice(Options.LOCATOR_TARGETS).equals("ALL");
      for (Player viewer : Bukkit.getOnlinePlayers()) {
         Component title = null;
         if (active && this.plugin.game().isAlive(viewer.getUniqueId()) && this.plugin.worlds().isUhcWorld(viewer.getWorld())) {
            title = this.render(viewer, teamOnly);
         }

         if (title == null) {
            this.hide(viewer);
            continue;
         }

         BossBar bar = this.bars.get(viewer.getUniqueId());
         if (bar == null) {
            bar = BossBar.bossBar(title, 0.0F, BossBar.Color.WHITE, BossBar.Overlay.PROGRESS);
            this.bars.put(viewer.getUniqueId(), bar);
            this.last.put(viewer.getUniqueId(), title);
            viewer.showBossBar(bar);
         } else if (!title.equals(this.last.get(viewer.getUniqueId()))) {
            bar.name(title);
            this.last.put(viewer.getUniqueId(), title);
         }
      }
   }

   private record Mark(int pos, double dist, UUID id) {
   }

   private Component render(Player viewer, boolean teamOnly) {
      Team team = this.plugin.teams().teamOf(viewer.getUniqueId());
      if (teamOnly && (team == null || team.size() < 2)) {
         return null;
      }

      List<Mark> marks = new ArrayList<>();
      boolean left = false;
      boolean right = false;
      boolean any = false;
      Location eye = viewer.getLocation();
      double yaw = eye.getYaw();
      for (Player target : viewer.getWorld().getPlayers()) {
         if (target.equals(viewer) || !this.plugin.game().isAlive(target.getUniqueId())) {
            continue;
         }

         if (teamOnly && !team.members().contains(target.getUniqueId())) {
            continue;
         }

         Location to = target.getLocation();
         double dx = to.getX() - eye.getX();
         double dz = to.getZ() - eye.getZ();
         double dist = Math.sqrt(dx * dx + dz * dz);
         if (dist < 0.5) {
            continue;
         }

         double angle = Math.toDegrees(Math.atan2(-dx, dz));
         double delta = ((angle - yaw) % 360.0 + 540.0) % 360.0 - 180.0;
         any = true;
         if (delta < -HALF_FOV) {
            left = true;
            continue;
         }

         if (delta > HALF_FOV) {
            right = true;
            continue;
         }

         int pos = (int)Math.round((delta + HALF_FOV) / (2 * HALF_FOV) * (WIDTH - HEAD));
         marks.add(new Mark(Math.max(0, Math.min(WIDTH - HEAD, pos)), dist, target.getUniqueId()));
      }

      if (!any) {
         return null;
      }

      // Los más lejanos primero: si se pisan, el más cercano queda a la derecha y visible
      marks.sort((a, b) -> a.pos != b.pos ? Integer.compare(a.pos, b.pos) : Double.compare(b.dist, a.dist));
      Component out = Component.text(left ? "◀ " : "   ", NamedTextColor.GRAY);
      int cursor = 0;
      for (Mark m : marks) {
         if (m.pos > cursor) {
            out = out.append(Component.text(" ".repeat(m.pos - cursor)));
            cursor = m.pos;
         }

         out = out.append(Component.object(ObjectContents.playerHead(m.id)));
         cursor += HEAD;
      }

      if (cursor < WIDTH) {
         out = out.append(Component.text(" ".repeat(WIDTH - cursor)));
      }

      return out.append(Component.text(right ? " ▶" : "   ", NamedTextColor.GRAY));
   }
}
