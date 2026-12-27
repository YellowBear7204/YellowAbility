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

/** 종말의 종소리 (GOD): 모든 적 플레이어의 남은 체력 절반 */
public class LastBell extends Ability {
    public LastBell() {
        super("doomsdaybell", "종말의 종소리", Grade.GOD, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 100, 3, // 1.3.2: 쿨 120 → 100
                "3초 뒤 모든 적의 남은 체력을 절반으로\n- 적: 남은 체력 절반 + 구속 II 3초\n- 같은 월드의 적 플레이어 모두 (거리 상관없음)\n- 종소리는 3초 동안 모두에게 들림\n- 이것만으로 쓰러지지는 않음\n- 종이 울리는 3초 안에 내가 죽으면 효과 없음", null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        repeat(p, 20, duration() + 1, i -> {
            Location c = p.getLocation();
            for (Player q : Bukkit.getOnlinePlayers()) q.playSound(q.getLocation(), Sound.BLOCK_BELL_USE, 1.5f, 0.5f); // 모든 플레이어가 자기 자리에서 들음
            for (int a = 0; a < 40; a++) c.getWorld().spawnParticle(Particle.SCULK_SOUL, c.clone().add(Math.cos(a * Math.PI / 20) * (5 + i * 5), 0.5, Math.sin(a * Math.PI / 20) * (5 + i * 5)), 1, 0, 0, 0, 0);
            if (i < duration()) return true;
            for (Player q : Bukkit.getOnlinePlayers()) q.playSound(q.getLocation(), Sound.BLOCK_BELL_RESONATE, 1.5f, 0.6f);
            for (Player t : Bukkit.getOnlinePlayers()) {
                if (t.getWorld() != p.getWorld() || !hostile(p, t)) continue; // 자신·아군·관전자 제외, 거리는 상관없음
                t.setHealth(Math.max(Math.min(1, t.getHealth()), t.getHealth() / 2));
                t.playHurtAnimation(0);
                effect(t, PotionEffectType.SLOWNESS, 3, 2);
            }
            return false;
        });
        return true;
    }
}
