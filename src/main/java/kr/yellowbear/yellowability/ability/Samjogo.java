package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.*;

/** 삼족오 (SS, 1.6.0): 철괴 우클릭 = 불까마귀 3마리가 12초 동안 맴돎. 적을 때릴 때마다 1마리가 날아가 추가 피해 4 + 불붙음 2초. 다 쓰면 끝. 패시브: 화염 피해 50% 감소 */
public class Samjogo extends Ability {
    static final int SEC = 12;
    private final Map<UUID, Integer> crows = new HashMap<>();

    public Samjogo() {
        super("samjogo", "삼족오", Grade.SS, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 40, SEC,
                "불까마귀 3마리가 내 주위를 맴돎 (12초 동안)\n- 적을 때릴 때마다 1마리가 날아가 맞힘\n- 맞은 적: 추가 피해 4 + 불붙음 2초\n- 3마리를 다 쓰면 끝남",
                "화염 피해 50% 감소");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        crows.put(p.getUniqueId(), 3);
        activate(p, SEC);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 1.2f, 1.4f);
        repeat(p, 2, SEC * 10, i -> {
            int n = crows.getOrDefault(p.getUniqueId(), 0);
            if (n <= 0 || !active(p)) { crows.remove(p.getUniqueId()); return false; }
            Location c = p.getLocation().add(0, 1.6, 0);
            for (int k = 0; k < n; k++) {
                double a = i * 0.35 + Math.PI * 2 * k / 3;
                p.getWorld().spawnParticle(Particle.FLAME, c.getX() + Math.cos(a) * 1.1, c.getY() + 0.2 * Math.sin(i * 0.5 + k), c.getZ() + Math.sin(a) * 1.1, 2, 0.05, 0.05, 0.05, 0);
            }
            return true;
        });
        return true;
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        int n = crows.getOrDefault(p.getUniqueId(), 0);
        if (n <= 0 || !active(p) || !(e.getEntity() instanceof LivingEntity t) || !hostile(p, t)) return;
        crows.put(p.getUniqueId(), n - 1);
        Bukkit.getScheduler().runTask(plugin(), () -> {
            if (!t.isValid() || t.isDead()) return;
            hurt(p, t, 4);
            t.setFireTicks(Math.max(t.getFireTicks(), 40));
            t.getWorld().spawnParticle(Particle.FLAME, t.getLocation().add(0, 1, 0), 25, 0.3, 0.5, 0.3, 0.05);
            t.getWorld().playSound(t.getLocation(), Sound.ENTITY_PARROT_HURT, 1.2f, 0.6f);
        });
        if (n - 1 <= 0) deactivate(p);
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        switch (e.getCause()) { case FIRE, FIRE_TICK, LAVA, HOT_FLOOR -> e.setDamage(e.getDamage() * 0.5); default -> {} }
    }

    @Override
    public void reset(Player p) { crows.remove(p.getUniqueId()); deactivate(p); }
}
