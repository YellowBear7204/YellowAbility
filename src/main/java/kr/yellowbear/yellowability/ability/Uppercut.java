package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.Vector;

/** 어퍼컷 (S): 철괴로 타격하면 상대를 하늘로 띄움 */
public class Uppercut extends Ability {
    public Uppercut() {
        super("uppercut", "어퍼컷", Grade.S, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "근접 타격 시 5~10% 확률로 맞은 상대를 높이 띄우고 추가 피해 3", SAME);
    }

    /** 직접 때린 근접 타격마다 5~10% 사이에서 새로 뽑은 확률 (아이템 상관없음, 능력 피해에는 안 붙음) */
    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof LivingEntity target) || Math.random() >= 0.05 + Math.random() * 0.05) return;
        e.setDamage(e.getDamage() + 3);
        org.bukkit.Bukkit.getScheduler().runTask(plugin(), () -> { if (target.isValid() && !target.isDead()) target.setVelocity(new Vector(0, 1.1, 0)); });
        target.getWorld().spawnParticle(Particle.EXPLOSION, target.getLocation(), 1);
        target.getWorld().playSound(target.getLocation(), Sound.ENTITY_IRON_GOLEM_ATTACK, 1f, 0.8f);
    }
}
