package kr.yellowbear.yellowability.ability;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/** 가고일 (A, 1.6.0): 철괴 우클릭 = 4초 동안 석상 (이동·공격 불가, 받는 피해 80% 감소, 1초마다 체력 1 회복) */
public class Gargoyle extends Ability {
    static final int SEC = 4;

    public Gargoyle() {
        super("gargoyle", "가고일", Grade.A, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 30, SEC,
                "4초 동안 석상이 됨\n- 이동·공격 불가, 받는 피해 80% 감소\n- 그동안 1초마다 체력 1 회복",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        activate(p, SEC);
        Fx.as("gargoyle", () -> { Fx.root(p, SEC); Fx.disarm(p, SEC); }); // 1.6.6
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_STONE_PLACE, 1.5f, 0.6f);
        repeat(p, 20, SEC + 1, i -> {
            p.getWorld().spawnParticle(Particle.BLOCK, p.getLocation().add(0, 1, 0), 12, 0.3, 0.6, 0.3, Material.STONE.createBlockData());
            if (i > 0) heal(p, 1);
            return i < SEC;
        });
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { if (active(p) && e.getCause() != EntityDamageEvent.DamageCause.VOID && e.getCause() != EntityDamageEvent.DamageCause.KILL) e.setDamage(e.getDamage() * 0.2); }

    @Override
    public void reset(Player p) { Fx.clearFrom(p, "gargoyle"); deactivate(p); } // 1.6.7: 회수 때는 active 기록이 먼저 지워져 있어서 조건 없이 가고일 것만 풂 (다른 능력이 건 묶임은 그대로)
}
