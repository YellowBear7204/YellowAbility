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

/** 숨쉬기 운동 (C): 안 맞으면 회복 */
public class Resting extends Ability {
    public Resting() {
        super("breathingexercise", "숨쉬기 운동", Grade.F, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "피해를 받지 않으면 체력을 회복함\n- 6초 동안 피해가 없으면 2초마다 체력 1", SAME);
    }

    private final Map<UUID, Long> hurtAt = new HashMap<>();

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { hurtAt.put(p.getUniqueId(), System.currentTimeMillis()); }

    @Override
    public void onSecond(Player p, long sec) {
        if (sec % 2 == 0 && System.currentTimeMillis() - hurtAt.getOrDefault(p.getUniqueId(), 0L) >= 6000) heal(p, 1);
    }

    @Override
    public void forget(UUID u) { super.forget(u); hurtAt.remove(u); }
}
