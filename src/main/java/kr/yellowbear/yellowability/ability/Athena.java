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

/** 아테나 (SS): 앞을 막는 방패 */
public class Athena extends Ability {
    public Athena() {
        super("athena", "아테나", Grade.SS, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 60, 5,
                "방패를 펼쳐 앞쪽 피해를 막음 (5초 동안)\n- 앞쪽 90도의 근접·투사체·능력 피해를 막음\n- 막은 투사체는 사라짐\n- 공격자: 피해 4 + 나약함 I 1초\n- 능력 피해는 막기만 하고 되갚지 않음", "받는 피해 10% 감소");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        activate(p, duration());
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_DIAMOND, 1.2f, 0.7f);
        repeat(p, 4, duration() * 5, i -> {
            double yaw = Math.toRadians(p.getLocation().getYaw());
            for (int a = -45; a <= 45; a += 9) for (double y = 0.4; y <= 1.8; y += 0.7) {
                double r = yaw + Math.toRadians(a);
                p.getWorld().spawnParticle(Particle.DUST, p.getLocation().add(-Math.sin(r) * 1.3, y, Math.cos(r) * 1.3), 1, 0, 0, 0, 0, new Particle.DustOptions(Color.YELLOW, 0.8f));
            }
            return true;
        });
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        e.setDamage(e.getDamage() * 0.9);
        if (!active(p) || !(e instanceof EntityDamageByEntityEvent h)) return;
        Entity from = h.getDamager(), by = from instanceof Projectile pr && pr.getShooter() instanceof Entity s ? s : from;
        Vector d = by.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
        double yaw = Math.toRadians(p.getLocation().getYaw());
        if (d.lengthSquared() > 0.01 && d.angle(new Vector(-Math.sin(yaw), 0, Math.cos(yaw))) > Math.toRadians(45)) return;
        e.setCancelled(true);
        vanish(e);
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1f, 1.1f);
        if (dealing() || !(by instanceof LivingEntity t) || !hostile(p, t)) return; // 기술 피해는 막기만 함 (서로 되갚기가 끝없이 이어지지 않게)
        Bukkit.getScheduler().runTask(plugin(), () -> { if (holds(p) && hurt(p, t, 4)) effect(t, PotionEffectType.WEAKNESS, 1, 1); });
    }
}
