package com.roccolanciotti.uhc.listener;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameManager;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.team.Team;
import com.roccolanciotti.uhc.util.ChatPrompt;
import com.roccolanciotti.uhc.util.Messages;
import com.roccolanciotti.uhc.util.Text;
import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

public final class ChatListener implements Listener {
   private final UHCPlugin plugin;
   private final Set<UUID> teamChannel = ConcurrentHashMap.newKeySet();

   public ChatListener(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   public boolean inTeamChannel(UUID u) {
      return this.teamChannel.contains(u);
   }

   public boolean toggle(Player p) {
      if (this.teamChannel.remove(p.getUniqueId())) {
         return false;
      } else {
         this.teamChannel.add(p.getUniqueId());
         return true;
      }
   }

   public void setTeamChannel(Player p, boolean team) {
      if (team) {
         this.teamChannel.add(p.getUniqueId());
      } else {
         this.teamChannel.remove(p.getUniqueId());
      }
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent e) {
      ChatPrompt.forget(e.getPlayer().getUniqueId());
   }

   @EventHandler(
      priority = EventPriority.LOW,
      ignoreCancelled = true
   )
   public void onChat(AsyncChatEvent e) {
      Player p = e.getPlayer();
      String text = PlainTextComponentSerializer.plainText().serialize(e.message());
      if (ChatPrompt.handle(this.plugin, p, text, () -> this.plugin.messages().send(p, "prompt.cancelled"))) {
         e.setCancelled(true);
      } else {
         String candidateAnswer = text.startsWith("!") && text.length() > 1 ? text.substring(1).trim() : text;
         if (this.plugin.scenarios() != null && this.plugin.scenarios().isEnabled("calculator")) {
            this.plugin.scenarios().calculator().checkChatAnswer(p, candidateAnswer);
         }

         boolean team = this.teamChannel.contains(p.getUniqueId());
         if (team && text.startsWith("!") && text.length() > 1) {
            team = false;
            text = text.substring(1).trim();
            e.message(Component.text(text));
         }

         if (team) {
            Team t = this.plugin.teams().teamOf(p.getUniqueId());
            if (t != null && t.size() >= 2) {
               e.setCancelled(true);
               String message = text;
               Bukkit.getScheduler().runTask(this.plugin, () -> this.sendTeam(p, message));
               return;
            }

            this.teamChannel.remove(p.getUniqueId());
            this.plugin.messages().send(p, "chat.team-gone");
         }

         this.applyTeamRenderer(e, p);
         this.applyAnonymousRenderer(e);
         this.isolateSpectators(e, p);
      }
   }

   /** Chat global: icono y color del equipo delante del nombre. */
   private void applyTeamRenderer(AsyncChatEvent e, Player p) {
      boolean anonymous = this.plugin.scenarios() != null && this.plugin.scenarios().isEnabled("anonymous") && this.plugin.game().state().running();
      Team t = anonymous ? null : this.plugin.teams().teamOf(p.getUniqueId());
      if (t != null) {
         Component prefix = t.prefix();
         net.kyori.adventure.text.format.TextColor color = t.color();
         boolean secret = this.plugin.scenarios() != null && this.plugin.scenarios().isEnabled("secret-teams") && this.plugin.game().state().running();
         ChatRenderer base = e.renderer();
         e.renderer((source, displayName, message, viewer) -> {
            // Secret Teams: solo los compañeros, los muertos y el staff ven el color y el ícono del equipo
            if (secret && viewer instanceof Player vp && !vp.equals(p) && !t.members().contains(vp.getUniqueId()) && !vp.hasPermission("uhc.admin")
               && this.plugin.game().isAliveAsync(vp.getUniqueId()) && vp.getGameMode() != GameMode.SPECTATOR) {
               return base.render(source, displayName.color(net.kyori.adventure.text.format.NamedTextColor.WHITE), message, viewer);
            }

            return base.render(source, prefix.append(displayName.colorIfAbsent(color)), message, viewer);
         });
      }
   }

   private void applyAnonymousRenderer(AsyncChatEvent e) {
      if (this.plugin.scenarios() != null && this.plugin.scenarios().isEnabled("anonymous") && this.plugin.game().state().running()) {
         String disguise = this.plugin.scenarios().anonymous().disguiseName();
         // nombre plano: sin hover ni "insertion" que muestren el nombre real o el UUID
         Component disguisedComp = Component.text(disguise);
         ChatRenderer base = e.renderer();
         e.renderer((source, displayName, message, viewer) -> {
            if (viewer instanceof Player vp) {
               boolean isDead = !this.plugin.game().isAliveAsync(vp.getUniqueId()) || vp.getGameMode() == GameMode.SPECTATOR;
               if (isDead) {
                  return base.render(source, displayName, message, viewer);
               }
            }

            return base.render(source, disguisedComp, message, viewer);
         });
      }
   }

   private void isolateSpectators(AsyncChatEvent e, Player p) {
      GameManager g = this.plugin.game();
      if (g.state().running() && !p.hasPermission("uhc.admin") && !g.isAliveAsync(p.getUniqueId()) && g.settings().bool(Options.SPECTATOR_CHAT)) {
         e.viewers().removeIf(a -> a instanceof Player v && g.isAliveAsync(v.getUniqueId()) && !v.hasPermission("uhc.admin"));
         Component tag = this.plugin.messages().get("chat.spectator-tag");
         ChatRenderer base = e.renderer();
         // chat de muertos/espectadores: separado de los vivos y todo en gris
         e.renderer((source, displayName, message, viewer) -> tag.append(
            base.render(source, Component.text(PlainTextComponentSerializer.plainText().serialize(displayName), net.kyori.adventure.text.format.NamedTextColor.GRAY),
               message.color(net.kyori.adventure.text.format.NamedTextColor.GRAY), viewer)
               .colorIfAbsent(net.kyori.adventure.text.format.NamedTextColor.GRAY)));
      }
   }

   public void sendTeam(Player p, String text) {
      Messages m = this.plugin.messages();
      Team t = this.plugin.teams().teamOf(p.getUniqueId());
      if (t != null && t.size() >= 2) {
         boolean anonTeam = this.plugin.scenarios() != null
            && this.plugin.scenarios().isEnabled("anonymous")
            && this.plugin.game().state().running()
            && this.plugin.scenarios().anonymous().hideTeammates();
         String shownName = anonTeam ? this.plugin.scenarios().anonymous().disguiseName() : p.getName();
         Component line = Text.parse(m.fill(m.raw("team.chat-format").replace("{tag}", t.miniTag()), "player", shownName, "message", text));
         Component spy = Text.parse(m.fill(m.raw("team.chat-spy").replace("{tag}", t.miniTag()), "player", p.getName(), "message", text));

         for (Player other : Bukkit.getOnlinePlayers()) {
            if (t.members().contains(other.getUniqueId())) {
               other.sendMessage(line);
            } else if (other.hasPermission("uhc.admin")
               && this.plugin.data().alert(other.getUniqueId(), "teamchat", this.plugin.getConfig().getBoolean("alerts.team-chat-enabled-by-default", false))) {
               other.sendMessage(spy);
            }
         }

         Audience console = Bukkit.getConsoleSender();
         console.sendMessage(spy);
      } else {
         m.send(p, "team.no-team");
      }
   }

   /**
    * Manda una línea ya armada al equipo (para /tl). {player} se reemplaza por el nombre
    * (o el disfraz de Anonymous). El staff con la alerta de chat de equipo la ve como [Spy].
    */
   public void sendTeamLine(Player p, String template) {
      Messages m = this.plugin.messages();
      Team t = this.plugin.teams().teamOf(p.getUniqueId());
      if (t != null && t.size() >= 2) {
         boolean anonTeam = this.plugin.scenarios() != null
            && this.plugin.scenarios().isEnabled("anonymous")
            && this.plugin.game().state().running()
            && this.plugin.scenarios().anonymous().hideTeammates();
         String shownName = anonTeam ? this.plugin.scenarios().anonymous().disguiseName() : p.getName();
         Component line = Text.parse(m.fill(template.replace("{tag}", t.miniTag()), "player", shownName));
         Component spy = Text.parse("<dark_gray>[Spy]</dark_gray> " + m.fill(template.replace("{tag}", t.miniTag()), "player", p.getName()));
         for (Player other : Bukkit.getOnlinePlayers()) {
            if (t.members().contains(other.getUniqueId())) {
               other.sendMessage(line);
            } else if (other.hasPermission("uhc.admin")
               && this.plugin.data().alert(other.getUniqueId(), "teamchat", this.plugin.getConfig().getBoolean("alerts.team-chat-enabled-by-default", false))) {
               other.sendMessage(spy);
            }
         }

         Bukkit.getConsoleSender().sendMessage(spy);
      } else {
         m.send(p, "team.no-team");
      }
   }
}
