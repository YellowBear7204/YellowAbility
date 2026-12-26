package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/** 테스카틀리포카 (GOD, 1.6.0): 철괴 우클릭 = 10초 동안 내가 받는 피해를 30칸 안의 가장 가까운 적이 대신 받음 (공허·/kill 제외) */
public class Tezcatlipoca extends Ability {
    static final int SEC = 10;
    static final double R = 30;
    private static boolean passing;

    public Tezcatlipoca() {
        super("tezcatlipoca", "테스카틀리포카", Grade.GOD, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 100, SEC,
                "10초 동안 내가 받는 피해를 가장 가까운 적 플레이어가 대신 받음 (연기 거울)\n- 30칸 안에 적 플레이어가 없으면 내가 그대로 받음\n- 공허·/kill 피해는 넘기지 못함",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        activate(p, SEC);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1.5f, 0.5f);
        repeat(p, 10, SEC * 2, i -> { if (!active(p)) return false; p.getWorld().spawnParticle(Particle.LARGE_SMOKE, p.getLocation().add(0, 1, 0), 4, 0.3, 0.5, 0.3, 0.01); return true; });
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (!active(p) || passing || e.getCause() == EntityDamageEvent.DamageCause.VOID || e.getCause() == EntityDamageEvent.DamageCause.KILL) return;
        LivingEntity near = null;
        double best = R + 1;
        for (LivingEntity t : enemies(p, R)) if (t instanceof Player) { double d = t.getLocation().distance(p.getLocation()); if (d < best) { best = d; near = t; } }
        if (near == null) return;
        double dmg = e.getDamage();
        e.setCancelled(true);
        passing = true;
        try { sting(p, near, dmg); } finally { passing = false; }
        near.getWorld().spawnParticle(Particle.LARGE_SMOKE, near.getLocation().add(0, 1, 0), 12, 0.3, 0.5, 0.3, 0.02);
    }

    @Override
    public void reset(Player p) { deactivate(p); }
}
