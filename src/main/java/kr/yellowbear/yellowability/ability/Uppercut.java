package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.Vector;

/** 철 골렘 (S, 1.4.0 옛 어퍼컷. id uppercut → irongolem): 근접 타격 시 30% 확률로 상대를 하늘로 띄움 */
public class Uppercut extends Ability {
    static final double CHANCE = 0.30; // 1.4.0: 10% → 30%
    public Uppercut() {
        super("irongolem", "철 골렘", Grade.S, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "근접 타격 시 30% 확률로 적을 높이 띄움\n- 맞은 적: 추가 피해 3", SAME);
    }

    /** 1.1.1: 직접 때린 근접 타격마다 확률 (1.4.0: 30%) (아이템 상관없음, 능력 피해에는 안 붙음) */
    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof LivingEntity target) || Math.random() >= CHANCE) return;
        e.setDamage(e.getDamage() + 3);
        org.bukkit.Bukkit.getScheduler().runTask(plugin(), () -> { if (target.isValid() && !target.isDead()) shove(p, target, new Vector(0, 1.1, 0)); });
        target.getWorld().spawnParticle(Particle.EXPLOSION, target.getLocation(), 1);
        target.getWorld().playSound(target.getLocation(), Sound.ENTITY_IRON_GOLEM_ATTACK, 1f, 0.8f);
    }
}
