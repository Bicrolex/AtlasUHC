package com.roccolanciotti.uhc.game;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.util.SafeLocations;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Predicate;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;

public final class ScatterService {
   private final UHCPlugin plugin;

   public ScatterService(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   public void scatter(World world, double cx, double cz, double half, int minDistance, List<List<Player>> groups, Consumer<Player> onArrive, Runnable done) {
      Deque<List<Player>> queue = new ArrayDeque<>(groups);
      List<Location> used = new ArrayList<>();
      int parallel = Math.max(1, this.plugin.getConfig().getInt("scatter.parallel", 4));
      int attempts = Math.max(5, this.plugin.getConfig().getInt("scatter.attempts", 40));
      AtomicInteger workers = new AtomicInteger(Math.min(parallel, Math.max(1, queue.size())));
      if (queue.isEmpty()) {
         done.run();
      } else {
         for (int i = 0; i < workers.get(); i++) {
            this.next(world, cx, cz, half, minDistance, attempts, queue, used, onArrive, () -> {
               if (workers.decrementAndGet() == 0) {
                  done.run();
               }
            });
         }
      }
   }

   private void next(
      World world,
      double cx,
      double cz,
      double half,
      int minDistance,
      int attempts,
      Deque<List<Player>> queue,
      List<Location> used,
      Consumer<Player> onArrive,
      Runnable workerDone
   ) {
      List<Player> group = queue.poll();
      if (group == null) {
         workerDone.run();
      } else {
         this.find(world, cx, cz, half, minDistance, attempts, used)
            .thenAccept(
               loc -> {
                  Location target = loc != null ? loc : world.getSpawnLocation();
                  used.add(target);
                  List<CompletableFuture<Boolean>> tps = new ArrayList<>();

                  for (Player p : group) {
                     if (p.isOnline()) {
                        tps.add(p.teleportAsync(target, TeleportCause.PLUGIN).thenApply(ok -> {
                           this.plugin.getServer().getScheduler().runTask(this.plugin, () -> onArrive.accept(p));
                           return (Boolean)ok;
                        }));
                     }
                  }

                  CompletableFuture.allOf(tps.toArray(new CompletableFuture[0]))
                     .whenComplete(
                        (v, e) -> this.plugin
                           .getServer()
                           .getScheduler()
                           .runTask(this.plugin, () -> this.next(world, cx, cz, half, minDistance, attempts, queue, used, onArrive, workerDone))
                     );
               }
            );
      }
   }

   private CompletableFuture<Location> find(World world, double cx, double cz, double half, int minDistance, int attempts, List<Location> used) {
      return SafeLocations.randomSafe(world, cx, cz, half, attempts, farFrom(used, minDistance))
         .thenCompose(
            l -> l == null && minDistance > 0
               ? SafeLocations.randomSafe(world, cx, cz, half, attempts, farFrom(used, minDistance / 2))
               : CompletableFuture.completedFuture(l)
         )
         .thenCompose(l -> l != null ? CompletableFuture.completedFuture(l) : SafeLocations.randomSafeOrPlatform(world, cx, cz, half, attempts));
   }

   private static Predicate<Location> farFrom(List<Location> used, int distance) {
      double d2 = (double)distance * distance;
      return candidate -> {
         for (Location u : used) {
            double dx = u.getX() - candidate.getX();
            double dz = u.getZ() - candidate.getZ();
            if (dx * dx + dz * dz < d2) {
               return false;
            }
         }

         return true;
      };
   }
}
