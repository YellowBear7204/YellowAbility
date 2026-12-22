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

/** 위기 본능 (F): 위험할 때 빨라짐 */
public class Instinct extends Ability {
    public Instinct() {
        super("instinct", "위기 본능", Grade.F, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "체력이 절반 이하인 동안 신속 II", SAME);
    }

    @Override
    public void onSecond(Player p, long sec) {
        if (p.getHealth() <= maxHealth(p) / 2) buff(p, PotionEffectType.SPEED, 1.5, 2);
    }
}
