package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** 방패병 (B, 1.6.0): 방패로 근접 공격을 막으면 공격자를 밀쳐 냄. 도끼에 맞아도 방패가 내려가지 않음 (방패 1) */
public class ShieldBearer extends Ability {
    public ShieldBearer() {
        super("shieldbearer", "방패병", Grade.B, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "방패로 근접 공격을 막으면 공격자를 밀쳐 냄\n- 도끼에 맞아도 방패가 내려가지 않음", SAME);
    }

    @Override
    public List<ItemStack> giveItems() { return new ArrayList<>(List.of(new ItemStack(Material.SHIELD))); }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (!p.isBlocking() || !(e instanceof EntityDamageByEntityEvent b) || e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        var a = b.getDamager();
        if (!(a instanceof org.bukkit.entity.LivingEntity l)) return;
        shove(p, a, a.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0).normalize().multiply(1.1).setY(0.35));
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1f, 0.7f);
        boolean axe = l.getEquipment() != null && l.getEquipment().getItemInMainHand().getType().name().endsWith("_AXE");
        if (axe) Bukkit.getScheduler().runTask(plugin(), () -> { if (p.getCooldown(Material.SHIELD) > 0 && p.getCooldown(Material.SHIELD) <= 100) p.setCooldown(Material.SHIELD, 0); });
    }
}
