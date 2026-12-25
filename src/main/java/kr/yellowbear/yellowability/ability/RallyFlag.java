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
                "서 있는 곳에 8초 동안 회복 구역(반경 4칸)을 만들어, 안에 있는 모든 플레이어(적 포함)가 1초마다 체력 1 회복", null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Location c = p.getLocation();
        c.getWorld().playSound(c, Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.5f);
        repeat(p, 10, duration() * 2, i -> {
            for (int a = 0; a < 24; a++) c.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, c.clone().add(Math.cos(a * Math.PI / 12) * 4, 0.2, Math.sin(a * Math.PI / 12) * 4), 1, 0, 0, 0, 0);
            if (i % 2 == 1) for (Player q : c.getWorld().getPlayers()) if (q.getGameMode() != org.bukkit.GameMode.SPECTATOR && !q.isDead() && q.getLocation().distance(c) <= 4) heal(q, 1);
            return true;
        });
        return true;
    }
}
