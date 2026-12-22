package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.List;
import java.util.Set;

/** 빙결 (SS): 바라보는 적 하나를 얼림 */
public class IceBind extends Ability {
    public IceBind() {
        super("freeze", "빙결", Grade.SS, Kind.ACTIVE, Effect.INSTANT, Trigger.LEFT_CLICK, 35, 0,
                "바라보는 적(최대 20칸)을 3초 동안 얼려 그 자리에 꼼짝 못 하게 하고(고개 돌리기·능력 사용만 됨, 일반 공격·활 쏘기는 막힘) 피해 4. 직접 때려도 발동", "구속에 걸리지 않음");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 20);
        if (t == null) t = aim(p, null, 20, 1.2); // 움직이는 상대는 조금 빗나가게 겨눠도 인정
        if (t == null) return fail(p, "20칸 안에 바라보는 적이 없어요");
        hurt(p, t, 4);
        if (!t.isDead()) Freezer.freezeIce(p, List.of(t), 60);
        t.getWorld().spawnParticle(Particle.SNOWFLAKE, t.getLocation().add(0, 1, 0), 60, 0.5, 0.9, 0.5, 0.02);
        t.getWorld().spawnParticle(Particle.BLOCK, t.getLocation().add(0, 1, 0), 40, 0.4, 0.8, 0.4, 0, org.bukkit.Material.ICE.createBlockData());
        t.getWorld().playSound(t.getLocation(), Sound.BLOCK_GLASS_BREAK, 1f, 0.6f);
        return true;
    }

    @Override
    public Set<PotionEffectType> immune() { return Set.of(PotionEffectType.SLOWNESS); }

    @Override
    public void reset(Player p) { Freezer.release(p); }
}
