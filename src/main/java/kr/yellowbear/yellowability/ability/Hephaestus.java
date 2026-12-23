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

/** 헤파이스토스 (A): 수리와 불붙은 무기 */
public class Hephaestus extends Ability {
    public Hephaestus() {
        super("hephaestus", "헤파이스토스", Grade.B, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 40, 10,
                "가방의 무기와 입은 갑옷의 내구도를 모두 고치고, 10초 동안 근접 공격한 적에게 불 3초", "불·용암 피해를 받지 않음");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        for (ItemStack it : p.getInventory().getContents()) {
            if (it == null || !(it.getItemMeta() instanceof org.bukkit.inventory.meta.Damageable m) || !m.hasDamage()) continue;
            m.setDamage(0);
            it.setItemMeta(m);
        }
        activate(p, duration());
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_ANVIL_USE, 1f, 1f);
        p.getWorld().spawnParticle(Particle.LAVA, p.getLocation().add(0, 1, 0), 15, 0.4, 0.5, 0.4, 0);
        repeat(p, 5, duration() * 4, i -> { p.getWorld().spawnParticle(Particle.SMALL_FLAME, p.getLocation().add(0, 1, 0), 4, 0.4, 0.5, 0.4, 0.01); return true; });
        return true;
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { if (active(p)) e.getEntity().setFireTicks(Math.max(e.getEntity().getFireTicks(), 60)); }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        switch (e.getCause()) { case FIRE, FIRE_TICK, LAVA, HOT_FLOOR -> { e.setCancelled(true); p.setFireTicks(0); } default -> {} }
    }
}
