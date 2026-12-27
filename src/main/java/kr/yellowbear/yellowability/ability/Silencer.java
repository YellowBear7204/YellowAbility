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

/** 침묵 (S): 1.3.7 철괴 우클릭으로 자신을 뺀 모든 플레이어 기술 봉인 */
public class Silencer extends Ability {
    public Silencer() {
        super("silence", "침묵", Grade.S, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 40, 5,
                "나를 뺀 모두가 능력 기술을 못 씀 (5초 동안)\n- 같은 팀 포함, 거리 무관\n- 무적 시간인 사람·다른 월드에 있는 사람은 빠짐\n- 패시브는 그대로 적용됨", null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        int n = 0;
        for (Player t : p.getWorld().getPlayers()) {
            if (t == p || t.isDead() || t.getGameMode() == org.bukkit.GameMode.SPECTATOR || !plugin().game().fighting(t) || plugin().game().invincible(t) || spared(p, t)) continue; // 같은 팀 포함, 거리 무관. 1.6.1: 무적 시간인 사람은 빠짐
            plugin().abilities().silence(t, duration());
            kr.yellowbear.yellowability.Msg.bar(t, "§5침묵! " + duration() + "초 동안 능력을 쓸 수 없어요");
            t.getWorld().spawnParticle(Particle.WITCH, t.getLocation().add(0, 2, 0), 25, 0.3, 0.2, 0.3, 0);
            t.playSound(t.getLocation(), Sound.ENTITY_ILLUSIONER_CAST_SPELL, 1f, 0.6f);
            n++;
        }
        if (n == 0) return fail(p, "침묵시킬 플레이어가 없어요");
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ILLUSIONER_CAST_SPELL, 1f, 0.6f);
        return true;
    }
}
