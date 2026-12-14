package com.roccolanciotti.uhc.scenario.impl;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.scenario.ScenarioCategory;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class Anonymous extends Scenario {
   private final Map<UUID, Set<ProfileProperty>> savedProperties = new ConcurrentHashMap<>();

   public Anonymous(UHCPlugin plugin) {
      super(plugin, "anonymous", Material.NAME_TAG);
   }

   @Override
   public ScenarioCategory category() {
      return ScenarioCategory.CHAOS;
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   public String disguiseName() {
      String raw = this.settings().getString("disguise-name", "Jugador");
      if (raw != null && !raw.isBlank()) {
         return raw.length() > 16 ? raw.substring(0, 16) : raw;
      } else {
         return "Jugador";
      }
   }

   public String disguiseSkin() {
      String raw = this.settings().getString("disguise-skin", "Steve");
      return raw != null && !raw.isBlank() ? raw.trim() : "Steve";
   }

   public boolean hideTeammates() {
      return this.settings().getBoolean("hide-teammates", false);
   }

   // ---- Skin del disfraz: negra con un "?" en la cara ----
   private volatile ProfileProperty fallbackTexture;
   private static final String DEFAULT_SKIN_VALUE = "ewogICJ0aW1lc3RhbXAiIDogMTczNTk1MDcwMTY5MSwKICAicHJvZmlsZUlkIiA6ICI5MWYwNGZlOTBmMzY0M2I1OGYyMGUzMzc1Zjg2ZDM5ZSIsCiAgInByb2ZpbGVOYW1lIiA6ICJTdG9ybVN0b3JteSIsCiAgInNpZ25hdHVyZVJlcXVpcmVkIiA6IHRydWUsCiAgInRleHR1cmVzIiA6IHsKICAgICJTS0lOIiA6IHsKICAgICAgInVybCIgOiAiaHR0cDovL3RleHR1cmVzLm1pbmVjcmFmdC5uZXQvdGV4dHVyZS9kNmZhNGRkMDExYTBlMjJmY2M1OTk3N2E3ZGIwZjAxNDY0MjgwYjZjNDZkY2FkNDliY2NhNGUwYTJiZjI5ZWEwIiwKICAgICAgIm1ldGFkYXRhIiA6IHsKICAgICAgICAibW9kZWwiIDogInNsaW0iCiAgICAgIH0KICAgIH0KICB9Cn0=";
   private static final String DEFAULT_SKIN_SIGNATURE = "nGgchLG+sjyjvodDUgK2TCJugnovMNz65C7W2iDkmgXbAfIaEilXJyHowOig4DlYeNMuDzzWdBhpBy0H7LNXxJal/h8d+fbWsFsCTidFHdPN6oSZX9JPynnmkQ+9lUq55S+W8bbAdTGh0SnyIxFhGi+ksGoYnuSU8GsJNDlFWC+H8tiduf2GuFKTnG2GwM/MfQWdb7/hPngTGQaTqlu7fvCKsPCSBGHqmkkWC5NpWdg+ez9/2hWXTw3ej+TErOAEZwCIsSNp2LiEcwlbx1YrjzwlMU1ydfOkfUwRIDumIN5tLRE/bekZ3py4+70H7xcyBoTcBwjYmk4suP5g79fiyE4BbZY4bv3CNALf94mcOCYQhvu6JfRNplzxintKMelVGtFZF6FPdbdN7Lf/F066B33mjlv72Vk19CcCQPyt0YxvHhNrwnzhLvc8+c16kjU1jm5TZsuBihHtQgeV7XJ5OT1DaxNJLnrW/QD2JMWqb3JEN7OVAsAaOcGDsKvL3PaFTRSnj29lwMUAPjcqvS9kKgxv9aQKPaIQZGwoWifo7v7JTMQgdJeT+eLySN2WlmSU5HSgA8XGOlEKknmrfuJ35pD03Otj4LpF8heJ8PpeOwQHSrAtrw8lcqfYcoqlXTYwc6TvempKBv2999HFmOqFkeIVer6/OrWEBvJ+1tHs6kk=";
   private volatile boolean fallbackLoading;

   /** Textura puesta en config.yml (anonymous.skin-value / skin-signature), sacada de mineskin.org. */
   private ProfileProperty configuredTexture() {
      String value = this.plugin.getConfig().getString("anonymous.skin-value", "");
      String sig = this.plugin.getConfig().getString("anonymous.skin-signature", "");
      if (value == null || value.isBlank() || sig == null || sig.isBlank()) {
         // skin por defecto del plugin: negra con un "?" en la cara
         value = DEFAULT_SKIN_VALUE;
         sig = DEFAULT_SKIN_SIGNATURE;
      }
      return value != null && !value.isBlank() && sig != null && !sig.isBlank() ? new ProfileProperty("textures", value.trim(), sig.trim()) : null;
   }

   /** Si no hay textura en la config, se usa la skin de una cuenta (por defecto MHF_Question, el "?" de Mojang). */
   private ProfileProperty disguiseTexture() {
      ProfileProperty configured = this.configuredTexture();
      if (configured != null) {
         return configured;
      }

      if (this.fallbackTexture == null && !this.fallbackLoading) {
         this.fallbackLoading = true;
         String account = this.plugin.getConfig().getString("anonymous.skin-account", "MHF_Question");
         Bukkit.getScheduler().runTaskAsynchronously(this.plugin, () -> {
            try {
               PlayerProfile pp = Bukkit.createProfile(account);
               if (pp.complete(true)) {
                  for (ProfileProperty prop : pp.getProperties()) {
                     if (prop.getName().equals("textures") && prop.isSigned()) {
                        this.fallbackTexture = prop;
                        break;
                     }
                  }
               }
            } catch (Throwable t) {
               this.plugin.getLogger().warning("Anonymous: no se pudo cargar la skin de " + account + ": " + t.getMessage());
            }

            Bukkit.getScheduler().runTask(this.plugin, () -> {
               this.fallbackLoading = false;
               if (this.fallbackTexture != null && this.enabled()) {
                  this.disguiseAllLiving();
               }
            });
         });
      }

      return this.fallbackTexture;
   }

   private boolean useSkinsRestorer() {
      return this.configuredTexture() == null
         && this.plugin.skinsRestorer() != null
         && this.plugin.skinsRestorer().isAvailable()
         && !this.settings().getString("disguise-skin", "Steve").equalsIgnoreCase("Steve");
   }

   public void disguisePlayer(Player p) {
      if (p != null && p.isOnline()) {
         ProfileProperty tex = this.useSkinsRestorer() ? null : this.disguiseTexture();
         if (tex != null) {
            PlayerProfile profile = p.getPlayerProfile();
            ProfileProperty current = profile.getProperties().stream().filter(pr -> pr.getName().equals("textures")).findFirst().orElse(null);
            if (current != null && current.getValue().equals(tex.getValue())) {
               return; // ya tiene el disfraz
            }

            this.savedProperties.putIfAbsent(p.getUniqueId(), new HashSet<>(profile.getProperties()));
            profile.removeProperty("textures");
            profile.setProperty(tex);
            p.setPlayerProfile(profile);
            this.refreshPlayerVisibility(p);
            return;
         }

         if (this.useSkinsRestorer()) {
            this.plugin.skinsRestorer().applySkinAsync(p, this.disguiseSkin());
         } else {
            PlayerProfile profile = p.getPlayerProfile();
            if (profile.hasProperty("textures")) {
               this.savedProperties.putIfAbsent(p.getUniqueId(), new HashSet<>(profile.getProperties()));
               profile.removeProperty("textures");
               p.setPlayerProfile(profile);
               this.refreshPlayerVisibility(p);
            }
         }
      }
   }

   public void undisguisePlayer(Player p) {
      if (p != null && p.isOnline()) {
         if (this.plugin.skinsRestorer() != null && this.plugin.skinsRestorer().isAvailable()) {
            this.plugin.skinsRestorer().restoreSkin(p);
         }

         Set<ProfileProperty> original = this.savedProperties.remove(p.getUniqueId());
         if (original != null) {
            PlayerProfile profile = p.getPlayerProfile();
            profile.clearProperties();
            profile.setProperties(original);
            p.setPlayerProfile(profile);
            this.refreshPlayerVisibility(p);
         }
      }
   }

   private void refreshPlayerVisibility(Player p) {
      for (Player other : Bukkit.getOnlinePlayers()) {
         if (!other.equals(p)) {
            if (other.canSee(p)) {
               other.hidePlayer(this.plugin, p);
               other.showPlayer(this.plugin, p);
            }

            if (p.canSee(other)) {
               p.hidePlayer(this.plugin, other);
               p.showPlayer(this.plugin, other);
            }
         }
      }

      if (this.plugin.hud() != null) {
         this.plugin.hud().forceRefreshAnonymous();
      }
   }

   public void disguiseAllLiving() {
      boolean running = this.plugin.game().state().running();
      List<Player> toDisguise = new ArrayList<>();

      for (Player p : Bukkit.getOnlinePlayers()) {
         boolean shouldDisguise;
         if (p.getGameMode() == GameMode.SPECTATOR) {
            shouldDisguise = false;
         } else if (running) {
            shouldDisguise = this.plugin.game().isAlive(p.getUniqueId());
         } else {
            shouldDisguise = true;
         }

         if (shouldDisguise) {
            toDisguise.add(p);
         } else {
            this.undisguisePlayer(p);
         }
      }

      if (this.useSkinsRestorer()) {
         this.plugin.skinsRestorer().applySkinToAllAsync(toDisguise, this.disguiseSkin());
      } else {
         for (Player p : toDisguise) {
            this.disguisePlayer(p);
         }
      }
   }

   @Override
   public void onEnable() {
      this.disguiseAllLiving();
      if (this.plugin.hud() != null) {
         this.plugin.hud().forceRefreshAnonymous();
      }
   }

   @Override
   public void onDisable() {
      for (Player p : Bukkit.getOnlinePlayers()) {
         this.undisguisePlayer(p);
      }

      this.savedProperties.clear();
      if (this.plugin.hud() != null) {
         this.plugin.hud().forceRefreshAnonymous();
      }
   }

   @Override
   public void reset() {
      for (Player p : Bukkit.getOnlinePlayers()) {
         this.undisguisePlayer(p);
      }

      this.savedProperties.clear();
   }

   @EventHandler(
      priority = EventPriority.MONITOR
   )
   public void onJoin(PlayerJoinEvent e) {
      if (this.enabled()) {
         Bukkit.getScheduler().runTask(this.plugin, () -> {
            Player p = e.getPlayer();
            if (p.isOnline()) {
               boolean running = this.plugin.game().state().running();
               boolean alive = this.plugin.game().isAlive(p.getUniqueId());
               if (p.getGameMode() == GameMode.SPECTATOR || !alive && running) {
                  this.undisguisePlayer(p);
               } else {
                  this.disguisePlayer(p);
               }
            }
         });
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR
   )
   public void onQuit(PlayerQuitEvent e) {
      this.undisguisePlayer(e.getPlayer());
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onDeath(PlayerDeathEvent e) {
      if (this.inGame(e.getEntity().getWorld())) {
         this.undisguisePlayer(e.getEntity());
         if (e.deathMessage() != null) {
            e.deathMessage(this.plugin.messages().get("anonymous.death-message", "player", this.disguiseName()));
         }
      }
   }
}
