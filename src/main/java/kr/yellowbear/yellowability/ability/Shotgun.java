package kr.yellowbear.yellowability.ability;

import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.util.Vector;

import java.util.Random;

/** 산탄총 (S, 1.3.0): 끝까지 당겨 쏘면 화살 10발이 퍼짐 */
public class Shotgun extends Ability {
    static final int PELLETS = 10;        // 나가는 화살 수 (쏜 화살 포함)
    static final double SPREAD = 7;       // 퍼지는 각도 (도, 가운데에서 최대)
    static final double PELLET_DAMAGE = 3; // 한 발 피해 (10발 다 맞으면 30, 1.3.1: 1.5 → 3)
    static final String TAG = "ya_pellet";

    private final Random rnd = new Random();

    public Shotgun() {
        super("shotgun", "산탄총", Grade.S, Kind.ACTIVE, Effect.INSTANT, Trigger.BOW_SHOOT, 10, 0,
                "활을 끝까지 당겨 쏘면 화살 10발이 퍼짐\n- 맞은 적: 한 발마다 피해 3\n- 여러 발이 함께 맞을 수 있음\n- 화살은 1개만 씀, 추가 화살은 주울 수 없음\n- 덜 당기면 보통 화살 (쿨타임 없음)", null);
    }

    @Override
    public boolean useBow(Player p, EntityShootBowEvent e) {
        if (!(e.getProjectile() instanceof AbstractArrow a) || !a.isCritical()) return false; // 끝까지 당긴 화살만 (덜 당기면 쿨타임 없이 보통 화살)
        Vector v = a.getVelocity();
        pellet(p, a);
        for (int i = 1; i < PELLETS; i++) {
            Vector d = v.clone().rotateAroundY(Math.toRadians((rnd.nextDouble() * 2 - 1) * SPREAD));
            Vector side = d.clone().crossProduct(new Vector(0, 1, 0));
            if (side.lengthSquared() > 1e-6) d.rotateAroundAxis(side.normalize(), Math.toRadians((rnd.nextDouble() * 2 - 1) * SPREAD));
            Arrow x = track(p, p.launchProjectile(Arrow.class, d));
            x.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
            x.setCritical(true);
            pellet(p, x);
            org.bukkit.Bukkit.getScheduler().runTaskLater(plugin(), () -> { if (x.isValid()) x.remove(); }, 200L);
        }
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 0.6f, 1.8f);
        return true;
    }

    private void pellet(Player p, AbstractArrow x) {
        x.setMetadata(TAG, new FixedMetadataValue(plugin(), true));
        x.setMetadata("ya_skill", new FixedMetadataValue(plugin(), id));
    }

    /** 맞기 바로 전: 방금 다른 화살에 맞아 생긴 무적 시간을 없애 여러 발이 같이 들어가게 */
    @Override
    public void onLand(Player p, Projectile proj, ProjectileHitEvent e) {
        if (e.getHitEntity() instanceof LivingEntity t && hostile(p, t)) t.setNoDamageTicks(0);
    }

    @Override
    public void onShotDamage(Player p, Projectile proj, EntityDamageByEntityEvent e) {
        if (proj.hasMetadata(TAG)) e.setDamage(PELLET_DAMAGE);
    }
}
