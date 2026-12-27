package kr.yellowbear.yellowability.ability;

import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

/** 호루스 (SS, 1.6.0): 철괴 우클릭 = 10초 동안 모든 적 플레이어가 나에게만 보이는 표시로 보임 + 내 근접·화살 피해 +3. 패시브: 20칸 안 투명한 적이 입자로 보임 */
public class Horus extends Ability {
    static final int SEC = 10;

    public Horus() {
        super("horus", "호루스", Grade.SS, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 55, SEC,
                "10초 동안 모든 적 플레이어가 노란 입자 표시로 보임 (나에게만)\n- 그동안 내 근접·화살 피해 +3",
                "20칸 안의 투명한 적이 입자로 보임");
    }

    @Override
    public void onGain(Player p) {
        tick(10, q -> { for (LivingEntity t : enemies(q, 20)) if (t.hasPotionEffect(PotionEffectType.INVISIBILITY)) Fx.glowFor(q, t, 0.7); });
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        activate(p, SEC);
        for (Player q : enemyPlayers(p)) Fx.glowFor(p, q, SEC);
        p.playSound(p.getLocation(), Sound.ENTITY_PHANTOM_FLAP, 1f, 0.6f);
        return true;
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { if (active(p)) e.setDamage(e.getDamage() + 3); }

    @Override
    public void onShotDamage(Player p, Projectile proj, EntityDamageByEntityEvent e) { if (active(p)) e.setDamage(e.getDamage() + 3); }

    @Override
    public void reset(Player p) { deactivate(p); }
}
