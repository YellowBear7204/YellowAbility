package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.GameListener;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 야누스 (SS, 1.6.0): 철괴 우클릭 = 3초 전의 체력으로 되돌아감 (그때가 더 낮았으면 낮아짐). 패시브: 등 뒤에서 받는 피해 30% 감소 */
public class Janus extends Ability {
    record Mark(long at, double hp) {}
    private final Map<UUID, Deque<Mark>> past = new HashMap<>();

    public Janus() {
        super("janus", "야누스", Grade.A, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 40, 0,
                "3초 전의 체력으로 되돌아감\n- 그때 체력이 지금보다 낮았다면 그대로 낮아짐",
                "등 뒤에서 받는 피해 30% 감소 (뒤에도 얼굴이 있음)");
    }

    @Override
    public void onGain(Player p) {
        tick(2, q -> {
            Deque<Mark> d = past.computeIfAbsent(q.getUniqueId(), k -> new ArrayDeque<>());
            long now = System.currentTimeMillis();
            d.addLast(new Mark(now, q.getHealth()));
            while (d.size() > 2 && d.peekFirst().at() < now - 3200) d.pollFirst();
        });
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Deque<Mark> d = past.get(p.getUniqueId());
        if (d == null || d.isEmpty()) return fail(p, "아직 되돌아갈 기록이 없어요");
        long want = System.currentTimeMillis() - 3000;
        Mark best = d.peekFirst();
        for (Mark m : d) if (Math.abs(m.at() - want) < Math.abs(best.at() - want)) best = m;
        double to = Math.max(0.5, Math.min(maxHealth(p), best.hp()));
        if (to > p.getHealth() && Fx.noHeal(p)) to = p.getHealth(); // 1.6.5: 회복 불가일 때는 올라가지 않음
        p.setHealth(to);
        p.getWorld().spawnParticle(Particle.REVERSE_PORTAL, p.getLocation().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0.05);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1f, 1.6f);
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (!(e instanceof EntityDamageByEntityEvent b)) return;
        Entity from = b.getDamager() instanceof Projectile pr ? pr : GameListener.attacker(b.getDamager());
        if (from == null) from = b.getDamager();
        if (behind(p, from.getLocation())) e.setDamage(e.getDamage() * 0.7);
    }

    @Override
    public void reset(Player p) { past.remove(p.getUniqueId()); }
}
