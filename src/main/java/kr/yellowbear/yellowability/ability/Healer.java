package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.List;

/** 치유사 (B): 자신과 아군 회복 */
public class Healer extends Ability {
    public Healer() {
        super("healer", "치유사", Grade.C, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 30, 0,
                "나와 6칸 안의 아군 체력 6 회복\n- 개인전에서는 나만 회복\n- 모두 체력이 가득하면 못 씀", "음식을 먹으면 체력 2 추가 회복");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        List<Player> l = friends(p, 6);
        if (l.stream().allMatch(q -> q.getHealth() >= maxHealth(q))) return fail(p, "회복할 사람이 없어요");
        for (Player q : l) {
            heal(q, 6);
            q.getWorld().spawnParticle(Particle.HEART, q.getLocation().add(0, 1.5, 0), 8, 0.5, 0.5, 0.5, 0);
        }
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.5f, 1.2f);
        return true;
    }

    @Override
    public void onEat(Player p) { heal(p, 2); }
}
