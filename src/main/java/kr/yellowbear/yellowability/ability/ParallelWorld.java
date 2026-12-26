package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.*;

/**
 * 평행세계 (GOD, 1.6.0): 철괴 우클릭 = 바라보는 적(15칸)과 단둘이 다른 세계 (12초). 자리는 그대로, 다른 플레이어와 서로 안 보임 (관전자는 봄).
 * 둘은 서로에게만 피해를 주고받음 (자기장·낙하 등은 그대로). 나: 근접 피해 +2. 둘 중 한 명이 죽으면 끝
 */
public class ParallelWorld extends Ability {
    static final int SEC = 12;
    record Pair(UUID a, UUID b, long until) {}
    static final Map<UUID, Pair> IN = new HashMap<>();
    private static boolean listening;

    public ParallelWorld() {
        super("parallelworld", "평행세계", Grade.GOD, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 90, SEC,
                "바라보는 적과 단둘이 다른 세계로 들어감 (최대 15칸, 12초 동안)\n- 자리는 그대로, 다른 플레이어와 서로 안 보임\n- 둘은 서로에게만 피해를 주고받음\n- 나: 그동안 근접 피해 +2\n- 둘 중 한 명이 죽으면 바로 끝남",
                null);
    }

    static Pair pairOf(Entity e) { Pair p = IN.get(e.getUniqueId()); return p != null && p.until() > System.currentTimeMillis() ? p : null; }
    static boolean apart(Entity x, Entity y) {
        if (IN.isEmpty() || x == y) return false;
        Pair a = x instanceof Player ? pairOf(x) : null, b = y instanceof Player ? pairOf(y) : null;
        if (a == null && b == null) return false;
        return a != b;
    }

    @Override
    public void onGain(Player p) {
        if (listening) return;
        listening = true;
        Fx.onClear(() -> { for (Pair x : new HashSet<>(IN.values())) close(x); IN.clear(); });
        Bukkit.getPluginManager().registerEvents(new Listener() {
            @EventHandler(priority = EventPriority.LOWEST)
            public void onHit(EntityDamageByEntityEvent e) {
                if (IN.isEmpty()) return;
                Entity d = e.getDamager();
                if (d instanceof Projectile pr && pr.getShooter() instanceof Entity s) d = s;
                if (apart(d, e.getEntity())) e.setCancelled(true);
            }
            @EventHandler public void onDeath(PlayerDeathEvent e) { Pair x = IN.get(e.getEntity().getUniqueId()); if (x != null) close(x); }
            @EventHandler public void onQuit(PlayerQuitEvent e) { Pair x = IN.get(e.getPlayer().getUniqueId()); if (x != null) close(x); }
            @EventHandler public void onJoin(PlayerJoinEvent e) { for (Pair x : IN.values()) for (UUID u : List.of(x.a(), x.b())) { Player q = Bukkit.getPlayer(u); if (q != null && q != e.getPlayer()) { q.hidePlayer(plugin(), e.getPlayer()); e.getPlayer().hidePlayer(plugin(), q); } } }
        }, plugin());
        tick(10, q -> {
            Pair x = IN.get(q.getUniqueId());
            if (x == null) return;
            if (x.until() <= System.currentTimeMillis()) { close(x); return; }
            Player o = Bukkit.getPlayer(x.a().equals(q.getUniqueId()) ? x.b() : x.a());
            if (o == null || o.isDead() || (plugin().game().running() && !plugin().game().isAlive(o))) { close(x); return; }
            q.spawnParticle(Particle.PORTAL, q.getLocation().add(0, 1, 0), 6, 0.4, 0.6, 0.4, 0.3);
            hideFrom(q, x); hideFrom(o, x);
        });
    }

    static void hideFrom(Player q, Pair x) {
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (other == q || other.getUniqueId().equals(x.a()) || other.getUniqueId().equals(x.b())) continue;
            boolean spec = other.getGameMode() == GameMode.SPECTATOR && !Ghost.phasing(other);
            if (!spec) { other.hidePlayer(plugin0(), q); q.hidePlayer(plugin0(), other); }
            else { other.showPlayer(plugin0(), q); }
        }
    }

    static kr.yellowbear.yellowability.YellowAbility plugin0() { return kr.yellowbear.yellowability.YellowAbility.get(); }

    static void close(Pair x) {
        if (IN.get(x.a()) == x) IN.remove(x.a());
        if (IN.get(x.b()) == x) IN.remove(x.b());
        for (UUID u : List.of(x.a(), x.b())) {
            Player q = Bukkit.getPlayer(u);
            if (q == null) continue;
            for (Player other : Bukkit.getOnlinePlayers()) {
                if (other == q) continue;
                if (IN.get(other.getUniqueId()) == null) { other.showPlayer(plugin0(), q); q.showPlayer(plugin0(), other); }
            }
            q.playSound(q.getLocation(), Sound.BLOCK_PORTAL_TRAVEL, 0.3f, 1.6f);
        }
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        if (IN.containsKey(p.getUniqueId())) return false;
        LivingEntity t = aim(p, target, 15);
        if (!(t instanceof Player q)) return fail(p, "바라보는 적 플레이어가 없어요");
        if (IN.containsKey(q.getUniqueId())) return fail(p, "그 적은 이미 다른 세계에 있어요");
        Pair x = new Pair(p.getUniqueId(), q.getUniqueId(), System.currentTimeMillis() + SEC * 1000L);
        IN.put(p.getUniqueId(), x); IN.put(q.getUniqueId(), x);
        hideFrom(p, x); hideFrom(q, x);
        for (Player z : List.of(p, q)) { z.playSound(z.getLocation(), Sound.BLOCK_END_PORTAL_SPAWN, 0.6f, 1.4f); Msg.bar(z, "§5다른 세계로 들어왔어요. 둘만 서로 보여요 (" + SEC + "초)"); }
        Bukkit.getScheduler().runTaskLater(plugin(), () -> { if (IN.get(p.getUniqueId()) == x) close(x); }, SEC * 20L);
        return true;
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        Pair x = pairOf(p);
        if (x != null && x.a().equals(p.getUniqueId()) && x.b().equals(e.getEntity().getUniqueId())) e.setDamage(e.getDamage() + 2);
    }

    @Override
    public void reset(Player p) { Pair x = IN.get(p.getUniqueId()); if (x != null && x.a().equals(p.getUniqueId())) close(x); }
}
