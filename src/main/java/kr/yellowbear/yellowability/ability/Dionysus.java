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

/** 디오니소스 (B): 취하게 하기 */
public class Dionysus extends Ability {
    public Dionysus() {
        super("dionysus", "디오니소스", Grade.B, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 30, 6,
                "8칸 안의 적을 취하게 함 (6초 동안)\n- 적: 멀미 7초 + 구속 I\n- 적: 0.5초마다 아무 쪽으로 비틀거림\n- 나: 재생 I 6초", "독과 멀미에 걸리지 않음");
    }

    private final Random rnd = new Random();

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        List<LivingEntity> l = enemies(p, 8);
        for (LivingEntity t : l) { effect(t, PotionEffectType.NAUSEA, duration() + 1, 1); effect(t, PotionEffectType.SLOWNESS, duration(), 1); }
        buff(p, PotionEffectType.REGENERATION, duration(), 1);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WITCH_DRINK, 1.2f, 0.8f);
        repeat(p, 10, duration() * 2, i -> {
            for (LivingEntity t : l) {
                if (t.isDead() || t.getWorld() != p.getWorld() || !hostile(p, t)) continue;
                double a = rnd.nextDouble() * Math.PI * 2;
                shove(p, t, new Vector(Math.cos(a) * 0.28, t.isOnGround() ? 0.1 : t.getVelocity().getY(), Math.sin(a) * 0.28));
                t.getWorld().spawnParticle(Particle.DUST, t.getEyeLocation(), 8, 0.4, 0.3, 0.4, 0, new Particle.DustOptions(Color.PURPLE, 1f));
            }
            return true;
        });
        return true;
    }

    @Override
    public Set<PotionEffectType> immune() { return Set.of(PotionEffectType.POISON, PotionEffectType.NAUSEA); }
}
