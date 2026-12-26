package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.util.Vector;

/** 쿠훌린 (L, 1.6.0): 철괴 우클릭 = 바라보는 적(25칸)에게 반드시 맞는 창 (게 볼그). 1.5초 뒤 벽이 있어도 돌아서 맞음, 피해 12 */
public class Cuchulainn extends Ability {
    static final int RANGE = 25, DELAY = 30;
    static final double HURT = 12;

    public Cuchulainn() {
        super("cuchulainn", "쿠훌린", Grade.SS, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 50, 0,
                "바라보는 적에게 반드시 맞는 창을 던짐 (최대 " + RANGE + "칸)\n- 1.5초 뒤 벽이 있어도 돌아서 맞음\n- 피해 12",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, RANGE);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        Location from = p.getEyeLocation().clone();
        p.getWorld().playSound(from, Sound.ITEM_TRIDENT_THROW, 1.5f, 0.7f);
        Vector side = from.getDirection().crossProduct(new Vector(0, 1, 0));
        if (side.lengthSquared() < 0.01) side = new Vector(1, 0, 0);
        Vector bend = side.normalize().multiply(4).setY(3);
        // 내가 먼저 죽어도 창은 날아감
        int[] i = {0};
        org.bukkit.scheduler.BukkitTask[] task = new org.bukkit.scheduler.BukkitTask[1];
        task[0] = org.bukkit.Bukkit.getScheduler().runTaskTimer(plugin(), () -> {
            int n = ++i[0];
            if (!t.isValid() || t.isDead() || t.getWorld() != from.getWorld()) { task[0].cancel(); return; }
            double k = n / (double) DELAY;
            Vector a = from.toVector(), b = t.getLocation().add(0, t.getHeight() * 0.6, 0).toVector();
            Vector mid = a.clone().add(b).multiply(0.5).add(bend);
            Vector at = a.clone().multiply((1 - k) * (1 - k)).add(mid.clone().multiply(2 * k * (1 - k))).add(b.clone().multiply(k * k)); // 휘어 날아가는 길
            from.getWorld().spawnParticle(Particle.DUST, at.toLocation(from.getWorld()), 4, 0.05, 0.05, 0.05, 0, new Particle.DustOptions(org.bukkit.Color.fromRGB(180, 20, 40), 1.4f), true);
            if (n < DELAY) return;
            task[0].cancel();
            t.getWorld().playSound(t.getLocation(), Sound.ITEM_TRIDENT_HIT, 1.5f, 0.6f);
            t.getWorld().spawnParticle(Particle.CRIT, t.getLocation().add(0, 1, 0), 20, 0.3, 0.6, 0.3, 0.2);
            if (p.isOnline()) hurt(p, t, HURT);
        }, 1L, 1L);
        return true;
    }
}
