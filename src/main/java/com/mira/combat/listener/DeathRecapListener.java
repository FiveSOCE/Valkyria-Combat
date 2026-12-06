package com.mira.combat.listener;

import com.mira.combat.MiraCombatPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerQuitEvent;
import java.util.*;

public final class DeathRecapListener implements Listener {
    private final MiraCombatPlugin plugin;
    private final Map<UUID, Deque<Hit>> incoming = new HashMap<>();
    private final Map<UUID, Deque<Hit>> outgoing = new HashMap<>();
    private final Map<UUID, Deque<Recap>> history = new HashMap<>();
    private static final long WINDOW = 120_000L;
    private record Hit(long time, UUID opponent, String source, double damage) {}
    private record Recap(String killer, String cause, String weapon, double health, double received, double dealt, long seconds, Map<String, Double> sources) {}
    public DeathRecapListener(MiraCombatPlugin plugin) { this.plugin = plugin; }
    private void add(Map<UUID, Deque<Hit>> map, UUID id, Hit hit) {
        Deque<Hit> hits = map.computeIfAbsent(id, ignored -> new ArrayDeque<>());
        trim(hits, hit.time());
        hits.addLast(hit);
        while (hits.size() > 512) hits.removeFirst();
    }
    private void trim(Deque<Hit> hits, long now) {
        while (!hits.isEmpty() && now - hits.peekFirst().time() > WINDOW) hits.removeFirst();
    }
    public void cleanup() {
        long now = System.currentTimeMillis();
        for (var map : List.of(incoming, outgoing)) {
            map.values().forEach(hits -> trim(hits, now));
            map.values().removeIf(Deque::isEmpty);
        }
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void damage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player victim) || event.getFinalDamage() <= 0 || !Double.isFinite(event.getFinalDamage())) return;
        Player attacker = null;
        if (event instanceof EntityDamageByEntityEvent by) {
            if (by.getDamager() instanceof Player p) attacker = p;
            else if (by.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Player p) attacker = p;
        }
        long now = System.currentTimeMillis();
        String source = event.getCause().name() + (attacker == null ? "" : " (" + attacker.getName() + ")");
        add(incoming, victim.getUniqueId(), new Hit(now, attacker == null ? null : attacker.getUniqueId(), source, event.getFinalDamage()));
        if (attacker != null && !attacker.equals(victim))
            add(outgoing, attacker.getUniqueId(), new Hit(now, victim.getUniqueId(), source, event.getFinalDamage()));
    }
    @EventHandler(priority = EventPriority.MONITOR)
    public void death(PlayerDeathEvent event) {
        Player victim = event.getEntity(), killer = victim.getKiller();
        long now = System.currentTimeMillis();
        Deque<Hit> hits = incoming.remove(victim.getUniqueId());
        if (hits == null) hits = new ArrayDeque<>();
        trim(hits, now);
        Deque<Hit> dealt = outgoing.remove(victim.getUniqueId());
        if (dealt == null) dealt = new ArrayDeque<>();
        trim(dealt, now);
        Map<String, Double> sources = new LinkedHashMap<>();
        for (Hit hit : hits) sources.merge(hit.source(), hit.damage(), Double::sum);
        UUID killerId = killer == null ? null : killer.getUniqueId();
        double returned = killerId == null ? 0 : dealt.stream().filter(h -> killerId.equals(h.opponent())).mapToDouble(Hit::damage).sum();
        long start = hits.isEmpty() ? now : hits.peekFirst().time();
        if (killerId != null) for (Hit hit : dealt) if (killerId.equals(hit.opponent())) start = Math.min(start, hit.time());
        String cause = victim.getLastDamageCause() == null ? "UNKNOWN" : victim.getLastDamageCause().getCause().name();
        String weapon = killer == null ? "Unknown" : killer.getInventory().getItemInMainHand().getType().name();
        Recap recap = new Recap(killer == null ? "None" : killer.getName(), cause, weapon, killer == null ? 0 : killer.getHealth(), hits.stream().mapToDouble(Hit::damage).sum(), returned, (now-start)/1000, Map.copyOf(sources));
        Deque<Recap> recaps = history.computeIfAbsent(victim.getUniqueId(), ignored -> new ArrayDeque<>());
        recaps.addFirst(recap);
        while (recaps.size() > 5) recaps.removeLast();
        victim.sendMessage(Component.text("Click to view death recap", NamedTextColor.GOLD).clickEvent(ClickEvent.runCommand("/deathrecap")));
    }
    public boolean command(org.bukkit.command.CommandSender sender, org.bukkit.command.Command cmd, String label, String[] args) {
        if (!(sender instanceof Player player)) return true;
        var recaps = history.get(player.getUniqueId());
        if (recaps == null || recaps.isEmpty()) { player.sendMessage(Component.text("No death recap in this session.")); return true; }
        int index = 0;
        try { if (args.length > 0) index = Integer.parseInt(args[0])-1; } catch (NumberFormatException ignored) {}
        if (index < 0 || index >= recaps.size()) { player.sendMessage(Component.text("Use /deathrecap [1-5]")); return true; }
        Recap r = new ArrayList<>(recaps).get(index);
        player.sendMessage(Component.text("DEATH RECAP", NamedTextColor.RED));
        player.sendMessage(Component.text("Killer: " + r.killer() + " | Cause: " + r.cause()));
        player.sendMessage(Component.text("Killer's held item at death: " + r.weapon() + " | Health: " + fmt(r.health()) + " HP"));
        player.sendMessage(Component.text("Recent damage received: " + fmt(r.received()) + " | Damage dealt to killer: " + fmt(r.dealt())));
        player.sendMessage(Component.text("Recorded combat window: " + r.seconds() + "s"));
        r.sources().forEach((source, damage) -> player.sendMessage(Component.text(source + ": " + fmt(damage))));
        return true;
    }
    private static String fmt(double n) { return String.format(Locale.ROOT, "%.1f", n); }
    @EventHandler public void quit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        incoming.remove(id); outgoing.remove(id); history.remove(id);
    }
}
