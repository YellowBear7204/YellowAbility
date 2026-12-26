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

/** 꼬마 포탑 (S): 자동으로 쏘는 포탑 */
public class LittleTurret extends Ability {
    public LittleTurret() {
        super("miniturret", "꼬마 포탑", Grade.S, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 40, 10,
                "서 있는 곳에 포탑을 세움 (10초 동안)\n- 1초마다 12칸 안의 가장 가까운 적을 쏨\n- 맞은 적: 피해 3 (밀려나지 않음)\n- 벽 너머의 적은 쏘지 않음\n- 포탑은 부서지지 않음", null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Location at = p.getLocation();
        at.setPitch(0);
        ArmorStand s = track(p, at.getWorld().spawn(at, ArmorStand.class, a -> {
            a.setSmall(true);
            a.setBasePlate(false);
            a.setInvulnerable(true);
            a.setPersistent(false);
            a.setCustomName("§e" + p.getName() + "의 포탑");
            a.setCustomNameVisible(true);
            a.getEquipment().setHelmet(new ItemStack(Material.DISPENSER));
            for (var lock : ArmorStand.LockType.values()) a.addEquipmentLock(org.bukkit.inventory.EquipmentSlot.HEAD, lock);
        }));
        at.getWorld().playSound(at, Sound.BLOCK_ANVIL_PLACE, 0.7f, 1.6f);
        repeat(p, 20, duration() + 1, i -> { // 1.6.3: 주인이 죽거나 능력을 잃어도 남지 않게 (onStop)
            if (i == duration() || !s.isValid()) { s.remove(); return false; }
            Location from = s.getLocation().add(0, 0.9, 0);
            LivingEntity best = null;
            double near = 13;
            for (LivingEntity t : enemies(p, from, 12)) {
                double d = t.getLocation().distance(from);
                if (d < near && s.hasLineOfSight(t)) { near = d; best = t; }
            }
            if (best == null) return true;
            Vector v = best.getLocation().add(0, best.getHeight() / 2, 0).toVector().subtract(from.toVector());
            s.teleport(s.getLocation().setDirection(v.clone().setY(0).add(new Vector(0.0001, 0, 0))));
            for (double k = 0.5; k < v.length(); k += 0.6) from.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, from.clone().add(v.clone().normalize().multiply(k)), 1, 0, 0, 0, 0);
            from.getWorld().playSound(from, Sound.BLOCK_DISPENSER_LAUNCH, 1f, 1.4f);
            sting(p, best, 3);
            return true;
        }, s::remove);
        return true;
    }
}
