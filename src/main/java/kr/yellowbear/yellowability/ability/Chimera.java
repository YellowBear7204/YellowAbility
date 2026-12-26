package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.Vector;

/** 키메라 (A, 1.6.0): 철괴 우클릭 = 3초 동안 앞으로 불을 내뿜음 (6칸), 0.5초마다 피해 2 + 불붙음. 패시브: 화염 피해 50% 감소 */
public class Chimera extends Ability {
    static final int SEC = 3;

    public Chimera() {
        super("chimera", "키메라", Grade.A, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 25, SEC,
                "3초 동안 앞으로 불을 내뿜음 (6칸)\n- 0.5초마다 피해 2 + 불붙음",
                "화염 피해 50% 감소");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        activate(p, SEC);
        repeat(p, 2, SEC * 10, i -> {
            Vector d = p.getEyeLocation().getDirection();
            for (double s = 1; s <= 6; s += 0.7) p.getWorld().spawnParticle(Particle.FLAME, p.getEyeLocation().add(d.clone().multiply(s)), 2, 0.15 * s / 3, 0.15 * s / 3, 0.15 * s / 3, 0.01);
            if (i % 5 == 0) {
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 0.8f, 0.8f);
                for (LivingEntity t : cone(p, 6, 40)) { t.setNoDamageTicks(0); if (sting(p, t, 2)) t.setFireTicks(Math.max(t.getFireTicks(), 60)); } // 1.6.0: 안 밀침 (밀려서 불길 밖으로 나가지 않게)
            }
            return true;
        });
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        switch (e.getCause()) { case FIRE, FIRE_TICK, LAVA, HOT_FLOOR, CAMPFIRE -> e.setDamage(e.getDamage() * 0.5); default -> { } }
    }

    @Override
    public void reset(Player p) { deactivate(p); }
}
