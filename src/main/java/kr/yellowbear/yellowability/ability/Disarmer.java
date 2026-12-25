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

/** 무장 해제 (B): 손에 든 물건을 가방으로 */
public class Disarmer extends Ability {
    public Disarmer() {
        super("disarm", "무장 해제", Grade.C, Kind.ACTIVE, Effect.INSTANT, Trigger.HIT, 25, 0,
                "철괴로 때린 적이 손에 든 물건을 가방에 넣음\n- 맞은 적: 추가 피해 2\n- 가방 속 무작위 칸의 물건과 자리를 바꿈\n- 물건은 사라지지 않음\n- 플레이어에게만 통함", null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        if (!(target instanceof Player t)) return fail(p, "플레이어에게만 쓸 수 있어요");
        var inv = t.getInventory();
        int from = inv.getHeldItemSlot(), to = 9 + new Random().nextInt(27);
        ItemStack held = inv.getItem(from), other = inv.getItem(to);
        inv.setItem(to, held); // 물건은 잃지 않고 자리만 바뀜
        inv.setItem(from, other);
        bonus(p, t, hit, 2);
        kr.yellowbear.yellowability.Msg.bar(t, "§c손에 든 물건이 가방 속으로 들어갔어요!");
        t.getWorld().playSound(t.getLocation(), Sound.ENTITY_ITEM_BREAK, 1f, 1.2f);
        return true;
    }
}
