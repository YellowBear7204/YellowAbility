package kr.yellowbear.yellowability.ability;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 혈폭 (B, 1.6.0): 철괴 우클릭 = 체력 4를 내고 6칸 안의 모든 적에게 피해 5 (방어구 무시), 체력 4 이하면 못 씀 */
public class BloodBurst extends Ability {
    public BloodBurst() {
        super("bloodburst", "혈폭", Grade.B, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 25, 0,
                "체력 4를 내고 6칸 안의 모든 적에게 피해 5\n- 방어구 무시\n- 체력 4 이하면 쓸 수 없음",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        if (p.getHealth() <= 4) return fail(p, "체력이 4보다 많아야 써요");
        p.setHealth(p.getHealth() - 4);
        p.getWorld().spawnParticle(Particle.BLOCK, p.getLocation().add(0, 1, 0), 60, 3, 0.5, 3, Material.REDSTONE_BLOCK.createBlockData());
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 2f, 0.6f);
        for (LivingEntity t : enemies(p, 6)) hurtPierce(p, t, 5);
        return true;
    }
}
