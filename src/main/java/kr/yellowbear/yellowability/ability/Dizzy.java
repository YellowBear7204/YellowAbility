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

/** 어질어질 (C): 뒤돌게 만들기 */
public class Dizzy extends Ability {
    public Dizzy() {
        super("dizzy", "어질어질", Grade.C, Kind.ACTIVE, Effect.INSTANT, Trigger.HIT, 15, 0,
                "철괴로 때린 적을 뒤돌아보게 만듦\n- 맞은 적: 추가 피해 2 + 멀미 5초", null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        bonus(p, target, hit, 2);
        effect(target, PotionEffectType.NAUSEA, 5, 1);
        Bukkit.getScheduler().runTask(plugin(), () -> {
            if (target.isDead() || !hostile(p, target)) return;
            Location l = target.getLocation();
            l.setYaw(l.getYaw() + 180);
            Vector v = target.getVelocity();
            target.teleport(l);
            shove(p, target, v);
        });
        target.getWorld().spawnParticle(Particle.ENCHANT, target.getEyeLocation(), 30, 0.4, 0.3, 0.4, 0.5);
        target.getWorld().playSound(target.getLocation(), Sound.ENTITY_PUFFER_FISH_BLOW_UP, 1f, 1.3f);
        return true;
    }
}
