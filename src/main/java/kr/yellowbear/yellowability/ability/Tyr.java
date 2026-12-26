package kr.yellowbear.yellowability.ability;

import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;

/** 티르 (SS, 1.6.0): 철괴 우클릭 = 6초 동안 내 근접 피해가 방어구를 무시함. 패시브: 왼손에 아무것도 들 수 없음 (방패 포함), 대신 근접 피해 +3 */
public class Tyr extends Ability {
    static final int SEC = 6;

    public Tyr() {
        super("tyr", "티르", Grade.SS, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 50, SEC,
                "6초 동안 내가 주는 근접 피해가 방어구를 무시함",
                "왼손에 아무것도 들 수 없음 (방패 포함), 대신 근접 피해 +3");
    }

    @Override
    public void onGain(Player p) {
        tick(5, q -> {
            ItemStack off = q.getInventory().getItemInOffHand();
            if (off == null || off.getType() == Material.AIR) return;
            q.getInventory().setItemInOffHand(null);
            for (ItemStack it : q.getInventory().addItem(off).values()) q.getWorld().dropItemNaturally(q.getLocation(), it);
        });
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        activate(p, SEC);
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.5f, 0.6f);
        return true;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        e.setDamage(e.getDamage() + 3);
        if (active(p) && e.isApplicable(EntityDamageEvent.DamageModifier.ARMOR)) e.setDamage(EntityDamageEvent.DamageModifier.ARMOR, 0);
    }

    @Override
    public void reset(Player p) { deactivate(p); }
}
