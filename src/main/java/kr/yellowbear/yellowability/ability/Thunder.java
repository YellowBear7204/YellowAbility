package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** 뇌제 (SS): 철괴 좌클릭으로 바라보는 곳에 번개 */
public class Thunder extends Ability {
    public Thunder() {
        super("thunderemperor", "뇌제", Grade.SS, Kind.ACTIVE, Effect.INSTANT, Trigger.LEFT_CLICK, 30,
                "바라보는 곳에 번개를 떨어뜨림 (최대 30칸)\n- 앞뒤·양옆·위아래 3칸 안의 적: 피해 10 + 구속 II 2초\n- 적을 겨누면 그 적에게 바로 떨어짐",
                "번개 피해 70% 감소\n- 마크 번개와 다른 능력의 번개 모두");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Location at;
        target = aim(p, target, 30); // 적의 몸을 겨누면 그 뒤 바닥이 아니라 적에게
        if (target != null) at = target.getLocation();
        else {
            Block b = p.getTargetBlockExact(30);
            at = b != null ? b.getLocation().add(0.5, 1, 0.5)
                    : p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(30));
        }
        p.getWorld().strikeLightningEffect(at);
        for (Entity e : p.getWorld().getNearbyEntities(at, 3, 3, 3)) {
            if (!(e instanceof LivingEntity le) || !hurtLightning(p, le, 10)) continue;
            le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 1));
        }
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.LIGHTNING || lightning()) e.setDamage(e.getDamage() * 0.3); // 70% 감소
    }
}
