package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/**
 * 손오공 (GOD, 1.6.0): 철괴 우클릭 = 나와 똑같이 생긴 분신 3체 (10초). 분신은 가장 가까운 적을 쫓아가 때림 (피해 4), 한 대 맞으면 연기와 함께 사라짐.
 * 패시브: 낙하 피해 없음 + 근접 공격 거리 +1칸 (여의봉)
 */
public class Wukong extends Ability {
    static final int SEC = 10, COUNT = 3;
    static final double HIT = 4;
    static final String REACH = "wukong_reach", TAG = "ya_wukong";
    private static boolean listening;

    public Wukong() {
        super("wukong", "손오공", Grade.L, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 75, SEC,
                "나와 똑같이 생긴 분신 3체를 부름 (10초 동안)\n- 분신: 가장 가까운 적을 쫓아가 때림 (피해 4, 보통 난이도 기준, 난이도에 따라 달라짐)\n- 분신은 한 대 맞으면 연기와 함께 사라짐",
                "낙하 피해 없음 + 근접 공격 거리 +1칸 (여의봉)");
    }

    @Override
    public void onGain(Player p) {
        Attrs.add(p, Attribute.PLAYER_ENTITY_INTERACTION_RANGE, REACH, 1, AttributeModifier.Operation.ADD_NUMBER);
        if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Poof(), plugin()); }
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { if (e.getCause() == EntityDamageEvent.DamageCause.FALL) e.setCancelled(true); }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_EVOKER_CAST_SPELL, 1.2f, 1.4f);
        for (int i = 0; i < COUNT; i++) {
            double a = Math.PI * 2 * i / COUNT;
            Location at = Fx.free(p.getLocation().clone().add(Math.cos(a) * 1.5, 0, Math.sin(a) * 1.5));
            at.setYaw(p.getLocation().getYaw());
            Zombie z = Minions.likeness(this, p, at, p, p.getName(), 20, HIT, SEC);
            z.addScoreboardTag(TAG);
            at.getWorld().spawnParticle(Particle.CLOUD, at.clone().add(0, 1, 0), 15, 0.3, 0.6, 0.3, 0.02);
        }
        return true;
    }

    @Override
    public void reset(Player p) { Attrs.remove(p, Attribute.PLAYER_ENTITY_INTERACTION_RANGE, REACH); }

    static final class Poof implements Listener {
        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onHit(EntityDamageEvent e) {
            if (!e.getEntity().getScoreboardTags().contains(TAG)) return;
            e.setCancelled(true);
            if (!(e instanceof EntityDamageByEntityEvent)) return; // 불·낙하 등으로는 안 사라짐
            Location l = e.getEntity().getLocation().add(0, 1, 0);
            l.getWorld().spawnParticle(Particle.CLOUD, l, 25, 0.3, 0.6, 0.3, 0.05);
            l.getWorld().playSound(l, Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1f, 1.2f);
            e.getEntity().remove();
        }
    }
}
