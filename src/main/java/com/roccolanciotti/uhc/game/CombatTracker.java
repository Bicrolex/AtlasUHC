package com.roccolanciotti.uhc.game;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class CombatTracker {
   private final Map<UUID, CombatTracker.Hit> lastHit = new HashMap<>();
   private final Map<UUID, Long> lastCombat = new HashMap<>();

   public void hit(UUID victim, UUID attacker) {
      long now = System.currentTimeMillis();
      this.lastHit.put(victim, new CombatTracker.Hit(attacker, now));
      this.lastHit.put(attacker, new CombatTracker.Hit(victim, now));
      this.lastCombat.put(victim, now);
      this.lastCombat.put(attacker, now);
   }

   public UUID lastAttacker(UUID victim, int windowSeconds) {
      CombatTracker.Hit h = this.lastHit.get(victim);
      return h != null && System.currentTimeMillis() - h.time() <= windowSeconds * 1000L ? h.attacker() : null;
   }

   public boolean inCombat(UUID player, int windowSeconds) {
      Long t = this.lastCombat.get(player);
      return t != null && windowSeconds > 0 && System.currentTimeMillis() - t <= windowSeconds * 1000L;
   }

   public void clear(UUID player) {
      this.lastHit.remove(player);
      this.lastCombat.remove(player);
   }

   public void clearAll() {
      this.lastHit.clear();
      this.lastCombat.clear();
   }

   private record Hit(UUID attacker, long time) {
   }
}
