package kr.yellowbear.yellowability.ability;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** 쌍검 (A, 1.6.0): 양손에 검을 들면 근접 타격마다 왼손 검 피해의 40% 추가 */
public class DualWield extends Ability {
    public DualWield() {
        super("dualwield", "쌍검", Grade.A, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "양손에 검을 들면 왼손 검도 함께 벰\n- 근접 타격마다 왼손 검 피해의 40% 추가", SAME);
    }

    @Override
    public List<ItemStack> giveItems() { return new ArrayList<>(List.of(new ItemStack(Material.IRON_SWORD))); }

    static double sword(Material m) {
        return switch (m) { case WOODEN_SWORD, GOLDEN_SWORD -> 4; case STONE_SWORD -> 5; case IRON_SWORD -> 6; case DIAMOND_SWORD -> 7; case NETHERITE_SWORD -> 8; default -> 0; };
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        if (sword(p.getInventory().getItemInMainHand().getType()) <= 0) return;
        double off = sword(p.getInventory().getItemInOffHand().getType());
        if (off > 0) e.setDamage(e.getDamage() + off * 0.4);
    }
}
