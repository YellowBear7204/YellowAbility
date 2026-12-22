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

/** 데메테르 (S): 덩굴 속박 */
public class Demeter extends Ability {
    public Demeter() {
        super("demeter", "데메테르", Grade.S, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 35, 5,
                "주변 8칸 적을 덩굴로 3초 동안 묶음(이동·점프 불가) + 자신은 재생 II 5초", "풀·잎·농작물 위에 서 있으면 재생 I");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        List<LivingEntity> l = enemies(p, 8);
        Freezer.freeze(p, l, 60);
        buff(p, PotionEffectType.REGENERATION, duration(), 2);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_AZALEA_LEAVES_PLACE, 1.5f, 0.6f);
        repeat(p, 4, 15, i -> {
            for (LivingEntity t : l) if (!t.isDead()) for (int a = 0; a < 8; a++)
                t.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, t.getLocation().add(Math.cos(a * Math.PI / 4 + i * 0.4) * 0.7, (i % 5) * 0.4, Math.sin(a * Math.PI / 4 + i * 0.4) * 0.7), 1, 0, 0, 0, 0);
            return true;
        });
        return true;
    }

    @Override
    public void onSecond(Player p, long sec) {
        Block at = p.getLocation().getBlock(), under = p.getLocation().subtract(0, 0.2, 0).getBlock();
        Material m = under.getType();
        if (!(m == Material.GRASS_BLOCK || m == Material.MOSS_BLOCK || m == Material.FARMLAND || m == Material.SHORT_GRASS || m == Material.TALL_GRASS || Tag.LEAVES.isTagged(m) || Tag.CROPS.isTagged(at.getType()))) return;
        var now = p.getPotionEffect(PotionEffectType.REGENERATION);
        if (now == null || now.getDuration() < 5) buff(p, PotionEffectType.REGENERATION, 5.2, 1); // 매초 새로 걸면 회복이 너무 자주 되므로 끝날 때만
    }

    @Override
    public void reset(Player p) { Freezer.release(p); }
}
