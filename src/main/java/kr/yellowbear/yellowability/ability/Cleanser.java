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

/** 정화 (C): 나쁜 효과 없애기 */
public class Cleanser extends Ability {
    public Cleanser() {
        super("cleanse", "정화", Grade.C, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 25, 4,
                "불과 나쁜 효과를 없애고 체력 3 회복\n- 없애는 효과: 구속·나약함·독·시듦\n- 실명·어둠·멀미·공중 부양·채굴 피로·허기\n- 나: 4초 동안 불·이 효과들에 안 걸림\n- 못 풂: 얼음 여왕 얼림, 크로노스 정지\n- 데메테르 덩굴도 못 풂", null);
    }

    private static final Set<PotionEffectType> BAD = Set.of(PotionEffectType.SLOWNESS, PotionEffectType.WEAKNESS, PotionEffectType.POISON, PotionEffectType.WITHER, PotionEffectType.BLINDNESS,
            PotionEffectType.DARKNESS, PotionEffectType.NAUSEA, PotionEffectType.LEVITATION, PotionEffectType.MINING_FATIGUE, PotionEffectType.HUNGER);

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        heal(p, 3);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BREWING_STAND_BREW, 1f, 1.6f);
        repeat(p, 2, duration() * 10, i -> {
            p.setFireTicks(0);
            BAD.forEach(p::removePotionEffect);
            if (i % 5 == 0) p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 1, 0), 6, 0.4, 0.7, 0.4, 0.01);
            return true;
        });
        return true;
    }
}
