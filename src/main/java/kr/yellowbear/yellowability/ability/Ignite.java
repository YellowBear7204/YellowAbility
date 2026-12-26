package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 발화 (B, 1.6.0): 철괴 우클릭 = 바라보는 적(12칸)에게 불붙음 5초 */
public class Ignite extends Ability {
    public Ignite() {
        super("ignite", "발화", Grade.B, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 15, 0,
                "바라보는 적에게 불을 붙임 (최대 12칸)\n- 불붙음 5초",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 12);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        t.setFireTicks(Math.max(t.getFireTicks(), 100));
        t.getWorld().spawnParticle(Particle.FLAME, t.getLocation().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0.02);
        t.getWorld().playSound(t.getLocation(), Sound.ITEM_FLINTANDSTEEL_USE, 1.5f, 1f);
        return true;
    }
}
