package kr.yellowbear.yellowability.ability;

import org.bukkit.Material;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** 관통 (B, 1.6.0): 내 화살이 방패에 막히지 않고, 적을 뚫고 지나가 뒤의 적도 맞힘 (최대 3명) */
public class Piercing extends Ability {
    public Piercing() {
        super("piercing", "관통", Grade.B, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "내 화살이 방패에 막히지 않음\n- 적을 뚫고 지나가 뒤의 적도 맞힘 (최대 3명)", SAME);
    }

    @Override
    public List<ItemStack> giveItems() { return new ArrayList<>(List.of(new ItemStack(Material.BOW), new ItemStack(Material.ARROW, 64))); }

    @Override
    public void onShoot(Player p, EntityShootBowEvent e) { if (e.getProjectile() instanceof AbstractArrow a) a.setPierceLevel(Math.max(a.getPierceLevel(), 2)); }

    @SuppressWarnings("deprecation")
    @Override
    public void onShotDamage(Player p, Projectile proj, EntityDamageByEntityEvent e) {
        if (e.isApplicable(EntityDamageEvent.DamageModifier.BLOCKING) && e.getDamage(EntityDamageEvent.DamageModifier.BLOCKING) != 0)
            e.setDamage(EntityDamageEvent.DamageModifier.BLOCKING, 0);
    }
}
