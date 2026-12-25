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

/** 허수아비 (A): 가짜를 세우고 숨음 */
public class Decoy extends Ability {
    public Decoy() {
        super("scarecrow", "허수아비", Grade.B, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 30, 6,
                "나와 똑같이 차려입은 허수아비를 세움 (6초 동안)\n- 허수아비는 피해를 받지 않음\n- 나: 2초 동안 적에게 안 보임", null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Location at = p.getLocation();
        track(p, at.getWorld().spawn(at, ArmorStand.class, s -> {
            s.setBasePlate(false); s.setArms(true); s.setInvulnerable(true); s.setPersistent(false);
            var from = p.getInventory(); var to = s.getEquipment();
            ItemStack head = from.getHelmet();
            if (head == null || head.getType().isAir()) {
                head = new ItemStack(Material.PLAYER_HEAD);
                var m = (org.bukkit.inventory.meta.SkullMeta) head.getItemMeta();
                m.setOwningPlayer(p); head.setItemMeta(m);
            }
            to.setHelmet(head.clone()); to.setChestplate(from.getChestplate()); to.setLeggings(from.getLeggings()); to.setBoots(from.getBoots());
            to.setItemInMainHand(from.getItemInMainHand().clone());
            for (var slot : List.of(org.bukkit.inventory.EquipmentSlot.HEAD, org.bukkit.inventory.EquipmentSlot.CHEST, org.bukkit.inventory.EquipmentSlot.LEGS, org.bukkit.inventory.EquipmentSlot.FEET, org.bukkit.inventory.EquipmentSlot.HAND, org.bukkit.inventory.EquipmentSlot.OFF_HAND))
                for (var lock : ArmorStand.LockType.values()) s.addEquipmentLock(slot, lock); // 장비를 빼 가지 못하게
            Bukkit.getScheduler().runTaskLater(plugin(), s::remove, duration() * 20L);
        }));
        for (Player q : p.getWorld().getPlayers()) if (q != p && !plugin().game().allies(p, q)) q.hidePlayer(plugin(), p);
        p.getWorld().spawnParticle(Particle.POOF, at.clone().add(0, 1, 0), 25, 0.4, 0.7, 0.4, 0.05);
        p.getWorld().playSound(at, Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1f, 1f);
        Bukkit.getScheduler().runTaskLater(plugin(), () -> show(p), 40L); // 1.3.1: 나가거나 죽어도 2초 뒤 반드시 다시 보이게
        return true;
    }

    private void show(Player p) { for (Player q : Bukkit.getOnlinePlayers()) if (q != p) q.showPlayer(plugin(), p); }

    @Override
    public void reset(Player p) { show(p); }
}
