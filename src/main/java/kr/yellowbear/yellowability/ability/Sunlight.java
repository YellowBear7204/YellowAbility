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

/** 광합성 (F): 햇빛으로 회복 */
public class Sunlight extends Ability {
    public Sunlight() {
        super("photosynthesis", "광합성", Grade.F, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "낮에 햇빛을 받으면 체력을 회복함\n- 4초마다 체력 1 회복\n- 하늘이 보이는 곳에서만 됨\n- 밤이거나 비가 오면 꺼짐", SAME);
    }

    @Override
    public void onSecond(Player p, long sec) {
        long time = p.getWorld().getTime();
        if (sec % 4 != 0 || night(time) || p.getWorld().hasStorm()) return;
        if (p.getEyeLocation().getBlock().getLightFromSky() < 15 || p.getHealth() >= maxHealth(p)) return;
        heal(p, 1);
        p.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, p.getLocation().add(0, 2, 0), 3, 0.3, 0.2, 0.3, 0);
    }
}
