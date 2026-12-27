package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/**
 * 타나토스 (GOD, 1.6.0): 철괴 우클릭 = 바라보는 적에게 죽음 선고 (20칸). 10초 뒤 그 적의 체력이 8 이하면 즉사, 아니면 피해 8.
 * 선고받은 적 머리 위에 남은 시간. 패시브: 플레이어를 처치하면 체력 6 회복
 */
public class Thanatos extends Ability {
    static final int RANGE = 20, WAIT = 10;
    static final double LINE = 8, HURT = 8;

    public Thanatos() {
        super("thanatos", "타나토스", Grade.GOD, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 90, 0,
                "바라보는 적에게 죽음을 선고함 (최대 " + RANGE + "칸)\n- 10초 뒤 그 적의 체력이 8 이하면 즉사, 아니면 피해 8\n- 선고받은 적 머리 위에 남은 시간이 보임\n- 그 전에 내가 죽거나 능력을 잃으면 선고가 풀림",
                "플레이어를 처치하면 체력 6 회복");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, RANGE);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        p.getWorld().playSound(t.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 2f, 0.6f);
        ArmorStand tag = track(p, t.getWorld().spawn(t.getLocation().add(0, t.getHeight() + 0.5, 0), ArmorStand.class, s -> {
            s.setMarker(true); s.setInvisible(true); s.setGravity(false); s.setPersistent(false); s.setInvulnerable(true);
            s.setCustomNameVisible(true); s.setCustomName("§4☠ " + WAIT);
        }));
        org.bukkit.Bukkit.getScheduler().runTaskLater(plugin(), tag::remove, WAIT * 20 + 10L); // 내가 먼저 죽어도 표시가 남지 않게
        repeat(p, 1, WAIT * 20 + 1, i -> {
            if (!t.isValid() || t.isDead() || (t instanceof Player q && !plugin().game().isAlive(q) && plugin().game().running())) { tag.remove(); return false; }
            tag.teleport(t.getLocation().add(0, t.getHeight() + 0.5, 0));
            if (i % 20 == 0) tag.setCustomName("§4☠ " + (WAIT - i / 20));
            if (i < WAIT * 20) return true;
            tag.remove();
            t.getWorld().spawnParticle(Particle.SOUL, t.getLocation().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0.03);
            t.getWorld().playSound(t.getLocation(), Sound.ENTITY_WITHER_DEATH, 0.6f, 1.5f);
            if (t.getHealth() <= LINE) { t.setAbsorptionAmount(0); hurtPierce(p, t, t.getHealth() + 1000); }
            else hurt(p, t, HURT);
            return false;
        });
        return true;
    }

    @Override
    public void onKill(Player p, Player victim) { heal(p, 6); }
}
