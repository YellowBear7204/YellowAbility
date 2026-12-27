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

/** 회복 깃발 (C): 회복 구역 */
public class RallyFlag extends Ability {
    public RallyFlag() {
        super("healingflag", "회복 깃발", Grade.C, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 40, 8,
                "제자리에 회복 구역을 만듦 (8초 동안)\n- 4칸 안의 모든 플레이어가 1초마다 체력 1 회복\n- 적도 함께 회복됨", null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Location c = p.getLocation();
        c.getWorld().playSound(c, Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.5f);
        repeat(p, 10, duration() * 2, i -> {
            for (int a = 0; a < 24; a++) c.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, c.clone().add(Math.cos(a * Math.PI / 12) * 4, 0.2, Math.sin(a * Math.PI / 12) * 4), 1, 0, 0, 0, 0);
            if (i % 2 == 1) for (Player q : c.getWorld().getPlayers()) if (q.getGameMode() != org.bukkit.GameMode.SPECTATOR && !q.isDead() && !spared(p, q) && q.getLocation().distance(c) <= 4) heal(q, 1);
            return true;
        });
        return true;
    }
}
