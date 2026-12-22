package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.Random;

/** 서리 (C): 때리면 가끔 느려지게 함 */
public class Frost extends Ability {
    public Frost() {
        super("frost", "서리", Grade.C, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "근접 공격 때 30% 확률로 상대에게 구속 I 2초", SAME);
    }

    private final Random rnd = new Random();

    @Override
    public void onDealt(Player p, LivingEntity target, double damage) {
        if (rnd.nextInt(10) >= 3) return;
        effect(target, PotionEffectType.SLOWNESS, 2, 1);
        target.getWorld().spawnParticle(Particle.SNOWFLAKE, target.getLocation().add(0, 1, 0), 15, 0.4, 0.6, 0.4, 0.01);
    }
}
