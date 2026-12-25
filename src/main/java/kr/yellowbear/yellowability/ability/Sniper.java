package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.util.Vector;

/** 저격수 (L): 끝까지 당긴 화살이 곧게 날아감 */
public class Sniper extends Ability {
    public Sniper() {
        super("sniper", "저격수", Grade.L, Kind.ACTIVE, Effect.INSTANT, Trigger.BOW_SHOOT, 10, 0,
                "활을 끝까지 당겨 쏘면 저격 화살이 나감\n- 맞은 적: 피해 13, 머리면 헤드샷 피해 17\n- 떨어지지 않고 아주 빠르게 날아감 (약 200칸)\n- 덜 당기면 일반 화살", "활 피해 20% 증가");
    }

    @Override
    public boolean useBow(Player p, EntityShootBowEvent e) {
        // 1.21.1 의 getForce() 는 0~3 (끝까지 당기면 3). 90% 이상 당겼을 때만
        if (e.getForce() < 2.7 || !(e.getProjectile() instanceof AbstractArrow a)) return false;
        a.setMetadata("ya_snipe", new org.bukkit.metadata.FixedMetadataValue(plugin(), true));
        track(p, a);
        a.setGravity(false);
        a.setCritical(false);
        a.setVelocity(p.getEyeLocation().getDirection().multiply(8)); // 1.3.6: 한 틱에 5칸 → 8칸 (초당 100칸 → 160칸)
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1f, 0.7f);
        Location[] last = {a.getLocation()};
        repeat(p, 1, 40, i -> {
            Location now = a.getLocation();
            Vector step = now.toVector().subtract(last[0].toVector());
            for (double d = 0; d < step.length(); d += 0.5)
                now.getWorld().spawnParticle(Particle.CRIT, last[0].clone().add(step.clone().normalize().multiply(d)), 1, 0, 0, 0, 0);
            last[0] = now;
            if (a.isInBlock() || !a.isValid() && i > 1) return false;
            if (i == 25) a.remove(); // 아무것도 안 맞고 끝없이 날아가지 않게 (약 200칸, 전과 같은 거리)
            return true;
        });
        return true;
    }

    @Override
    public void onShotDamage(Player p, Projectile proj, EntityDamageByEntityEvent e) {
        if (proj.hasMetadata("ya_snipe")) {
            boolean head = e.getEntity() instanceof org.bukkit.entity.LivingEntity t && proj.getLocation().getY() >= t.getEyeLocation().getY() - 0.3; // 눈높이 조금 아래부터 머리 (웅크리기·수영도 실제 눈높이로)
            e.setDamage(head ? 17 : 13);
            if (head) { p.sendMessage("§c헤드샷! §f" + e.getEntity().getName() + " §7(17)"); p.playSound(p.getLocation(), Sound.ENTITY_ARROW_HIT_PLAYER, 1f, 1.6f); }
        }
        else if (proj instanceof AbstractArrow) e.setDamage(e.getDamage() * 1.2);
    }
}
