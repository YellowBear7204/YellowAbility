package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 아펩 (GOD, 1.6.0): 철괴 우클릭 = 바라보는 적을 삼킴 (10칸, 4초). 삼켜진 적: 모습이 사라지고 아무것도 못 함, 다른 피해는 안 받음,
 * 1초마다 피해 3 (방어구 무시), 뱉어진 뒤 독 II 5초. 패시브: 독에 안 걸림
 */
public class Apep extends Ability {
    static final int RANGE = 10, SEC = 4;
    static final double HURT = 3;
    /** 삼켜진 대상 → 삼킨 사람 */
    static final Map<UUID, UUID> INSIDE = new HashMap<>();
    private static boolean listening;

    public Apep() {
        super("apep", "아펩", Grade.GOD, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 90, SEC,
                "바라보는 적을 삼킴 (최대 " + RANGE + "칸, 4초 동안)\n- 삼켜진 적: 모습이 사라지고 아무것도 못 함, 다른 피해는 받지 않음\n- 1초마다 피해 3 (방어구 무시)\n- 뱉어진 뒤 독 II 5초",
                "독에 걸리지 않음");
    }

    @Override
    public Set<PotionEffectType> immune() { return Set.of(PotionEffectType.POISON); }

    @Override
    public void onGain(Player p) {
        if (listening) return;
        listening = true;
        Bukkit.getPluginManager().registerEvents(new Belly(), plugin());
        Fx.onClear(() -> { for (UUID u : new java.util.ArrayList<>(INSIDE.keySet())) if (Bukkit.getEntity(u) instanceof LivingEntity t) spit(t, null); INSIDE.clear(); });
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, RANGE);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        if (INSIDE.containsKey(t.getUniqueId())) return fail(p, "이미 삼켜진 적이에요");
        INSIDE.put(t.getUniqueId(), p.getUniqueId());
        Fx.safe(t, SEC + 0.5);
        Fx.root(t, SEC);
        Fx.disarm(t, SEC);
        Fx.seal(t, SEC);
        hide(t, true);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 1f, 1.4f);
        t.getWorld().spawnParticle(Particle.SQUID_INK, t.getLocation().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0.05);
        org.bukkit.Bukkit.getScheduler().runTaskLater(plugin(), () -> { if (INSIDE.containsKey(t.getUniqueId()) && t.isValid()) spit(t, null); }, SEC * 20 + 5L); // 내가 먼저 죽어도 뱉음
        repeat(p, 1, SEC * 20 + 1, i -> {
            if (!t.isValid() || t.isDead() || !INSIDE.containsKey(t.getUniqueId())) { letGo(t); return false; }
            boolean gone0 = !p.isValid() || p.isDead() || !plugin().abilities().has(p, this);
            if (!gone0 && i > 0 && i % 20 == 0) {
                Fx.unsafe(t);
                try { hurtPierce(p, t, HURT); } finally { if (!t.isDead() && i < SEC * 20) Fx.safe(t, SEC + 0.5 - i / 20.0); }
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_GENERIC_EAT, 1f, 0.6f);
                if (t.isDead()) { letGo(t); return false; }
            }
            boolean gone = !p.isValid() || p.isDead() || !plugin().abilities().has(p, this);
            if (gone0 || gone || i >= SEC * 20) { spit(t, p.isValid() ? p : null); return false; }
            Location in = p.getLocation().clone();
            in.setYaw(t.getLocation().getYaw()); in.setPitch(t.getLocation().getPitch());
            if (t.getWorld() != p.getWorld() || t.getLocation().distanceSquared(in) > 0.01) t.teleport(in);
            t.setFallDistance(0);
            return true;
        }, () -> { if (INSIDE.containsKey(t.getUniqueId()) && t.isValid()) spit(t, p.isValid() && !p.isDead() ? p : null); }); // 1.6.1: 내가 죽거나 능력을 잃으면 바로 뱉음
        return true;
    }

    /** 앞쪽 빈 곳으로 뱉음 */
    /** 1.6.3: 삼킨 적이 안에서 죽으면 묶임·무장 해제·봉인도 풀어 줌 (예전엔 되살아나도 묶여 있었음) */
    private void letGo(LivingEntity t) {
        INSIDE.remove(t.getUniqueId());
        Fx.unsafe(t); Fx.unroot(t); Fx.release(t);
        if (t instanceof Player q) plugin().abilities().silence(q, 0);
        hide(t, false);
    }

    private void spit(LivingEntity t, Player by) {
        INSIDE.remove(t.getUniqueId());
        Fx.unsafe(t); Fx.unroot(t); Fx.release(t);
        if (t instanceof Player q) plugin().abilities().silence(q, 0);
        hide(t, false);
        if (by != null) {
            Location out = by.getLocation().clone().add(by.getLocation().getDirection().setY(0).normalize().multiply(1.5));
            out.setYaw(t.getLocation().getYaw()); out.setPitch(t.getLocation().getPitch());
            t.teleport(Fx.free(out));
            by.getWorld().playSound(by.getLocation(), Sound.ENTITY_LLAMA_SPIT, 1.2f, 0.6f);
        } else t.teleport(Fx.free(t.getLocation()));
        effect(t, PotionEffectType.POISON, 5, 2);
    }

    private void hide(LivingEntity t, boolean hide) {
        if (t instanceof Player q) { if (hide) Vis.hideAll(q, "apep"); else Vis.showAll(q, "apep"); } // 1.6.1: 숨김은 Vis 에서 함께 셈 (관전자·새로 들어온 사람 포함)
        else t.setInvisible(hide);
    }

    static boolean inside(org.bukkit.entity.Entity e) { return !INSIDE.isEmpty() && INSIDE.containsKey(e.getUniqueId()); }

    final class Belly implements Listener {
        @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
        public void onUse(PlayerInteractEvent e) { if (inside(e.getPlayer())) e.setCancelled(true); }
        @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
        public void onBreak(BlockBreakEvent e) { if (inside(e.getPlayer())) e.setCancelled(true); }
        @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
        public void onPlace(BlockPlaceEvent e) { if (inside(e.getPlayer())) e.setCancelled(true); }
        @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
        public void onDrop(PlayerDropItemEvent e) { if (inside(e.getPlayer())) e.setCancelled(true); }
        @EventHandler
        public void onJoin(org.bukkit.event.player.PlayerJoinEvent e) { } // 1.6.1: Vis 가 처리
        @EventHandler
        public void onQuit(org.bukkit.event.player.PlayerQuitEvent e) {
            if (inside(e.getPlayer())) spit(e.getPlayer(), null);
        }
    }
}
