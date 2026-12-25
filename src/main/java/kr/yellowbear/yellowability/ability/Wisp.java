package kr.yellowbear.yellowability.ability;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.*;

/** 떠도는 불빛 (A): 쫓아가는 불빛 */
public class Wisp extends Ability {
    public Wisp() {
        super("wisp", "떠도는 불빛", Grade.A, Kind.ACTIVE, Effect.LASTING, Trigger.LEFT_CLICK, 16, 6,
                "적을 쫓아가는 불빛을 날림 (6초 동안)\n- 불빛 16칸 안의 가장 가까운 적을 쫓아감\n- 맞은 적: 피해 6 (한 명만)\n- 빠름 (초당 약 8칸), 벽을 통과함", null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Location at = p.getEyeLocation().add(p.getLocation().getDirection());
        Vector v = p.getLocation().getDirection().multiply(0.4);
        p.getWorld().playSound(at, Sound.ENTITY_ALLAY_AMBIENT_WITH_ITEM, 1f, 0.7f);
        activate(p, duration());
        repeat(p, 1, duration() * 20, i -> {
            LivingEntity best = null;
            double near = 17;
            for (LivingEntity t : enemies(p, at, 16)) {
                double d = t.getLocation().add(0, 1, 0).distance(at);
                if (d < near) { near = d; best = t; }
            }
            if (best != null) {
                Vector d = best.getLocation().add(0, 1, 0).toVector().subtract(at.toVector());
                if (d.lengthSquared() > 0.01) v.multiply(0.8).add(d.normalize().multiply(0.08)).normalize().multiply(0.4);
            }
            at.add(v);
            at.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, at, 3, 0.08, 0.08, 0.08, 0.005);
            if (best == null || best.getLocation().add(0, 1, 0).distance(at) > 1.2) return true;
            hurt(p, best, 6);
            at.getWorld().spawnParticle(Particle.SOUL, at, 12, 0.3, 0.3, 0.3, 0.05);
            at.getWorld().playSound(at, Sound.PARTICLE_SOUL_ESCAPE, 2f, 1f);
            deactivate(p);
            return false;
        });
        return true;
    }
}
