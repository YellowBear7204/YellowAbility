package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

/** 만티코어 (A, 1.6.0): 철괴 우클릭 = 등 뒤로 독가시 (8칸, 90도), 맞은 적 피해 4 + 독 II 4초 */
public class Manticore extends Ability {
    public Manticore() {
        super("manticore", "만티코어", Grade.A, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 18, 0,
                "등 뒤로 독가시를 쏨 (8칸, 90도)\n- 맞은 적: 피해 4 + 독 II 4초",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        var back = p.getEyeLocation().getDirection().setY(0).multiply(-1);
        if (back.lengthSquared() < 0.01) back = new org.bukkit.util.Vector(0, 0, 1);
        back.normalize();
        for (double s = 1; s <= 8; s += 1) p.getWorld().spawnParticle(Particle.ITEM_SLIME, p.getLocation().add(0, 1, 0).add(back.clone().multiply(s)), 4, s * 0.25, 0.2, s * 0.25, 0);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ARROW_SHOOT, 1.5f, 0.6f);
        for (LivingEntity t : cone(p, back, 8, 90)) if (hurt(p, t, 4)) effect(t, PotionEffectType.POISON, 4, 2);
        return true;
    }
}
