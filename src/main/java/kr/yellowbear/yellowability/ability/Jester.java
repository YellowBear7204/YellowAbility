package kr.yellowbear.yellowability.ability;

import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 광대 (A, 1.6.0): 철괴 우클릭 = 12칸 안 적들의 핫바 9칸을 무작위로 뒤섞음 (물건은 안 없어짐) + 멀미 2초 */
public class Jester extends Ability {
    public Jester() {
        super("jester", "광대", Grade.A, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 35, 0,
                "12칸 안 적들의 핫바 9칸을 무작위로 뒤섞음\n- 물건이 없어지지는 않음\n- 적: 멀미 2초",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_VILLAGER_CELEBRATE, 1.5f, 1.4f);
        for (LivingEntity t : enemies(p, 12)) {
            if (!(t instanceof Player q) || !plugin().game().canHarm(p, q)) continue;
            List<ItemStack> bar = new ArrayList<>();
            for (int i = 0; i < 9; i++) bar.add(q.getInventory().getItem(i));
            Collections.shuffle(bar);
            for (int i = 0; i < 9; i++) q.getInventory().setItem(i, bar.get(i));
            effect(q, PotionEffectType.NAUSEA, 2, 1);
            q.playSound(q.getLocation(), Sound.ENTITY_VILLAGER_YES, 1f, 1.6f);
        }
        return true;
    }
}
