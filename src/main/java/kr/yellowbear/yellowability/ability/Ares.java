package kr.yellowbear.yellowability.ability;

import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.entity.*;

/** 아레스 (S): 1.3.7 패시브로 바꿈. 검으로 때리면 피해 +4, 다른 플레이어 처치 시 체력 4 회복 */
public class Ares extends Ability {
    public Ares() {
        super("ares", "아레스", Grade.S, Kind.PASSIVE, Effect.AUTO, null, 0, Material.IRON_SWORD,
                "검으로 때리면 피해 +4, 다른 플레이어를 처치하면 체력 4 회복", SAME);
    }

    private static boolean sword(Material m) { return m != null && m.name().endsWith("_SWORD"); }

    @Override
    public boolean usesItem(Material m) { return sword(m); }

    @Override
    public String itemName() { return "검"; }

    @Override
    public java.util.List<org.bukkit.inventory.ItemStack> giveItems() {
        return new java.util.ArrayList<>(java.util.List.of(new org.bukkit.inventory.ItemStack(Material.IRON_SWORD, 1)));
    }

    /** 직접 검으로 때린 근접 타격만 (능력 피해에는 안 붙음) */
    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        if (sword(p.getInventory().getItemInMainHand().getType())) e.setDamage(e.getDamage() + 4);
    }

    @Override
    public void onKill(Player p, Player victim) { heal(p, 4); }
}
