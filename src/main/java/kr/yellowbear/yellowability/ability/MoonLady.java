package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffectType;

/** 항아 (A, 1.6.0): 철괴 우클릭 = 내 자리를 달의 중력으로 (반경 10칸, 8초). 안의 적: 높이 떠오르고 천천히 떨어짐. 나: 높이 뜀. 공중의 적에게 근접 피해 +3. 패시브: 낙하 피해 50% 감소 */
public class MoonLady extends Ability {
    static final int SEC = 8;
    static final double R = 10;

    public MoonLady() {
        super("moonlady", "항아", Grade.A, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 35, SEC,
                "내 자리를 달의 중력으로 바꿈 (반경 10칸, 8초 동안)\n- 안의 적: 높이 떠오르고 천천히 떨어짐 (점프 강화 IV + 느린 낙하)\n- 나(안에 있을 때): 높이 뜀 (점프 강화 IV), 떨어지는 속도는 그대로\n- 공중에 있는 적에게 주는 근접 피해 +3",
                "낙하 피해 50% 감소");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Location c = p.getLocation().clone();
        activate(p, SEC);
        p.getWorld().playSound(c, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 2f, 0.5f);
        repeat(p, 10, SEC * 2, i -> {
            c.getWorld().spawnParticle(Particle.END_ROD, c.clone().add(0, 1, 0), 20, R * 0.6, 1.5, R * 0.6, 0);
            for (LivingEntity t : enemies(p, c, R)) {
                effect(t, PotionEffectType.SLOW_FALLING, 1.2, 1);
                effect(t, PotionEffectType.JUMP_BOOST, 1.2, 4);
                if (i % 4 == 0 && t.isOnGround()) shove(p, t, t.getVelocity().setY(0.6));
            }
            if (p.getWorld() == c.getWorld() && p.getLocation().distanceSquared(c) <= R * R) buff(p, PotionEffectType.JUMP_BOOST, 1.2, 4);
            return true;
        });
        return true;
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        if (active(p) && e.getEntity() instanceof LivingEntity t && !t.isOnGround() && !t.getLocation().clone().add(0, -0.3, 0).getBlock().getType().isSolid()) e.setDamage(e.getDamage() + 3);
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { if (e.getCause() == EntityDamageEvent.DamageCause.FALL) e.setDamage(e.getDamage() * 0.5); }

    @Override
    public void reset(Player p) { deactivate(p); }
}
