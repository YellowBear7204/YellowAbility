package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 아서 왕 (L, 1.6.0): 철괴 우클릭 = 검을 꽂아 주변 6칸을 8초 동안 성역으로. 성역 안의 나: 근접 피해 +4, 받는 피해 30% 감소. 성역 밖으로 나가면 끝남 */
public class Arthur extends Ability {
    static final int SEC = 8;
    static final double R = 6;
    private final Map<UUID, Location> zone = new HashMap<>();

    public Arthur() {
        super("arthur", "아서 왕", Grade.L, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 60, SEC,
                "검을 땅에 꽂아 주변 6칸을 성역으로 만듦 (8초 동안)\n- 성역 안의 나: 근접 피해 +4, 받는 피해 30% 감소\n- 성역 밖으로 나가면 끝남",
                null);
    }

    boolean inside(Player p) {
        Location c = zone.get(p.getUniqueId());
        return c != null && active(p) && c.getWorld() == p.getWorld() && c.distanceSquared(p.getLocation()) <= R * R;
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Location c = p.getLocation().clone();
        zone.put(p.getUniqueId(), c);
        activate(p, SEC);
        p.getWorld().playSound(c, Sound.BLOCK_ANVIL_PLACE, 1f, 1.4f);
        repeat(p, 5, SEC * 4, i -> {
            if (!inside(p)) { deactivate(p); zone.remove(p.getUniqueId()); return false; }
            for (int k = 0; k < 36; k++) { double a = Math.PI * 2 * k / 36; c.getWorld().spawnParticle(Particle.END_ROD, c.getX() + Math.cos(a) * R, c.getY() + 0.1, c.getZ() + Math.sin(a) * R, 1, 0, 0, 0, 0); }
            c.getWorld().spawnParticle(Particle.ENCHANT, c.clone().add(0, 1, 0), 6, 0.2, 0.5, 0.2, 0.5);
            return true;
        });
        return true;
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { if (inside(p)) e.setDamage(e.getDamage() + 4); }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { if (inside(p)) e.setDamage(e.getDamage() * 0.7); }

    @Override
    public void reset(Player p) { deactivate(p); zone.remove(p.getUniqueId()); }
}
