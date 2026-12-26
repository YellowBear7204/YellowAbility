package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/** 시바 (S, 1.6.0): 철괴 우클릭 = 4초 동안 파괴의 춤 (4칸 안): 0.5초마다 피해 1.5, 끝날 때 피해 4. 춤추는 동안 받는 피해 30% 감소 */
public class Shiva extends Ability {
    static final int SEC = 4;

    public Shiva() {
        super("shiva", "시바", Grade.S, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 35, SEC,
                "4초 동안 파괴의 춤을 춤 (4칸 안)\n- 0.5초마다 피해 1.5, 끝날 때 피해 4\n- 춤추는 동안 받는 피해 30% 감소 (움직일 수 있음)",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        activate(p, SEC);
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_3, 1.2f, 1.2f);
        repeat(p, 10, SEC * 2 + 1, i -> {
            if (i == 0) return true;
            for (int k = 0; k < 16; k++) { double a = Math.PI * 2 * k / 16 + i; p.getWorld().spawnParticle(Particle.FLAME, p.getLocation().add(Math.cos(a) * 3, 0.3, Math.sin(a) * 3), 1, 0, 0, 0, 0); }
            boolean last = i == SEC * 2;
            for (LivingEntity t : enemies(p, 4)) { t.setNoDamageTicks(0); if (last) hurt(p, t, 4); else sting(p, t, 1.5); } // 1.6.0: 춤 도중 피해는 안 밀침 (밀려서 4칸 밖으로 나가 버리지 않게)
            if (last) { p.getWorld().playSound(p.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1f, 1.4f); deactivate(p); }
            return !last;
        });
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { if (active(p)) e.setDamage(e.getDamage() * 0.7); }

    @Override
    public void reset(Player p) { deactivate(p); }
}
