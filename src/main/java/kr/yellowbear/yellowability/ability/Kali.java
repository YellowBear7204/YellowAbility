package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.ArrayList;
import java.util.List;

/** 칼리 (GOD, 1.6.0): 철괴 우클릭 = 15칸 안에서 체력 6 이하인 적을 모두 처형 (방어구·흡수 무시, 대상이 없으면 못 씀). 패시브: 플레이어를 처치하면 체력 4 회복 */
public class Kali extends Ability {
    static final double R = 15, LOW = 6;

    public Kali() {
        super("kali", "칼리", Grade.GOD, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 80, 0,
                "15칸 안에서 체력 6 이하인 적을 모두 처형함\n- 방어구·흡수 체력 무시\n- 처형할 적이 없으면 쓸 수 없음 (쿨타임 안 돎)",
                "플레이어를 처치하면 체력 4 회복");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        List<LivingEntity> low = new ArrayList<>();
        for (LivingEntity t : enemies(p, R)) if (t.getHealth() <= LOW) low.add(t);
        if (low.isEmpty()) return fail(p, "처형할 적이 없어요 (체력 6 이하)");
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WITHER_SHOOT, 1f, 0.5f);
        for (LivingEntity t : low) {
            t.setAbsorptionAmount(0);
            t.getWorld().spawnParticle(Particle.SWEEP_ATTACK, t.getLocation().add(0, 1, 0), 3, 0.3, 0.3, 0.3, 0);
            t.getWorld().spawnParticle(Particle.DAMAGE_INDICATOR, t.getLocation().add(0, 1, 0), 15, 0.3, 0.5, 0.3, 0.1);
            hurtPierce(p, t, t.getHealth() + 1000);
        }
        return true;
    }

    @Override
    public void onKill(Player p, Player victim) { heal(p, 4); }
}
