package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

/** 장산범 (A, 1.6.0): 철괴 우클릭 = 20칸 안의 적에게 등 뒤에서 가짜 발소리·맞는 소리 + 실명 2초. 나: 5초 동안 소리가 안 나고 이름표가 숨겨짐 */
public class Jangsanbeom extends Ability {
    static final int SEC = 5;

    public Jangsanbeom() {
        super("jangsanbeom", "장산범", Grade.B, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 30, SEC,
                "20칸 안의 적에게 가짜 소리를 들려줌\n- 적: 등 뒤에서 발소리·맞는 소리가 들림 + 실명 2초\n- 나: 5초 동안 내 소리가 나지 않고 이름표가 숨겨짐",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        for (Player q : enemyPlayers(p)) {
            if (q.getLocation().distanceSquared(p.getLocation()) > 400) continue;
            Location back = q.getLocation().subtract(q.getLocation().getDirection().setY(0).normalize().multiply(1.5));
            repeat(p, 5, 6, i -> { q.playSound(back, i < 4 ? Sound.BLOCK_GRASS_STEP : Sound.ENTITY_PLAYER_HURT, 1f, 1f); return true; });
            effect(q, PotionEffectType.BLINDNESS, 2, 1);
        }
        p.setSilent(true);
        Fx.hideName(p, SEC);
        activate(p, SEC);
        repeat(p, 20, SEC + 1, i -> { if (i >= SEC) { p.setSilent(false); return false; } return true; });
        org.bukkit.Bukkit.getScheduler().runTaskLater(plugin(), () -> { if (!active(p)) p.setSilent(false); }, SEC * 20L + 5);
        return true;
    }

    @Override
    public void reset(Player p) { deactivate(p); p.setSilent(false); }
}
