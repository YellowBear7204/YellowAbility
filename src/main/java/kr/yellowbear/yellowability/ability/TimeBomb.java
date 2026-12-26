package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.GameListener;
import kr.yellowbear.yellowability.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 시한폭탄 (S, 1.6.0): 철괴로 때린 적에게 폭탄 (5초 뒤 폭발: 붙은 사람과 3칸 안 모두 피해 10, 나도 포함). 붙은 사람이 다른 플레이어를 때리면 옮겨감 */
public class TimeBomb extends Ability {
    static final int SEC = 5;
    static final double R = 3, HURT = 10;
    record Bomb(UUID owner, long id) {}
    /** 폭탄이 붙은 대상 → 폭탄 */
    static final Map<UUID, Bomb> ON = new HashMap<>();
    private static boolean listening;

    public TimeBomb() {
        super("timebomb", "시한폭탄", Grade.S, Kind.ACTIVE, Effect.INSTANT, Trigger.HIT, 35, 0,
                "철괴로 때린 적에게 폭탄을 붙임 (5초 뒤 폭발)\n- 폭발: 3칸 안의 적에게 피해 10 (나도 맞음)\n- 폭탄이 붙은 사람이 다른 플레이어를 때리면 폭탄이 옮겨감",
                null);
    }

    @Override
    public void onGain(Player p) { if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Pass(), plugin()); Fx.onClear(ON::clear); } }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        if (target == null || !hostile(p, target)) return false;
        long id = System.nanoTime();
        ON.put(target.getUniqueId(), new Bomb(p.getUniqueId(), id));
        target.getWorld().playSound(target.getLocation(), Sound.ENTITY_TNT_PRIMED, 1.5f, 1f);
        if (target instanceof Player q) Msg.bar(q, "§c폭탄이 붙었어요! 다른 플레이어를 때려 넘기세요 (" + SEC + "초)");
        int[] n = {0};
        org.bukkit.scheduler.BukkitTask[] task = new org.bukkit.scheduler.BukkitTask[1];
        task[0] = Bukkit.getScheduler().runTaskTimer(plugin(), () -> {
            int i = n[0]++;
            UUID holder = null;
            for (var en : ON.entrySet()) if (en.getValue().id() == id) holder = en.getKey();
            if (holder == null || !(Bukkit.getEntity(holder) instanceof LivingEntity h) || h.isDead()) { if (holder != null) ON.remove(holder); task[0].cancel(); return; }
            h.getWorld().spawnParticle(Particle.SMOKE, h.getLocation().add(0, 2.1, 0), 2, 0.05, 0.05, 0.05, 0.01);
            if (i % 20 == 0) h.getWorld().playSound(h.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1.5f, 1.2f + i / 100f);
            if (i < SEC * 20) return;
            task[0].cancel();
            ON.remove(holder);
            blow(p, h);
        }, 0L, 1L);
        return true;
    }

    /** 1.6.4: 나에게 들어가는 폭발도 난이도와 상관없이 정한 피해 그대로 (핵폭탄과 같게, 예전에는 쉬움 6·어려움 15) */
    private static double selfHurt(Player p) {
        double d = HURT;
        switch (p.getWorld().getDifficulty()) { case EASY -> d = Math.max(d, (d - 1) * 2); case HARD -> d = d / 1.5; default -> { } }
        return d;
    }

    private void blow(Player owner, LivingEntity h) {
        Location c = h.getLocation();
        c.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, c, 1);
        c.getWorld().playSound(c, Sound.ENTITY_GENERIC_EXPLODE, 2f, 1f);
        for (Entity e : c.getWorld().getNearbyEntities(c, R, R, R)) {
            if (!(e instanceof LivingEntity t) || t.getLocation().distanceSquared(c) > R * R && t != h) continue;
            if (t == owner) { if (owner.isOnline() && !owner.isDead() && !Fx.untouchable(owner)) { owner.setNoDamageTicks(0); owner.damage(selfHurt(owner), org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.PLAYER_EXPLOSION).withCausingEntity(owner).withDirectEntity(owner).build()); } }
            else if (owner.isOnline()) hurtExplosion(owner, t, HURT);
        }
    }

    static final class Pass implements Listener {
        @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
        public void onHit(EntityDamageByEntityEvent e) {
            if (ON.isEmpty() || !(e.getEntity() instanceof Player to)) return;
            Player from = GameListener.attacker(e.getDamager());
            if (from == null || from == to || !(e.getDamager() instanceof Player)) return;
            Bomb b = ON.remove(from.getUniqueId());
            if (b == null) return;
            ON.put(to.getUniqueId(), b);
            Msg.bar(from, "§a폭탄을 넘겼어요");
            Msg.bar(to, "§c폭탄이 옮겨 붙었어요!");
            to.getWorld().playSound(to.getLocation(), Sound.ENTITY_TNT_PRIMED, 1f, 1.4f);
        }
    }
}
