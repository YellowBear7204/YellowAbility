package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 페르세포네 (B, 1.6.0): 철괴 우클릭 = 봄과 겨울이 바뀜. 봄: 5초마다 체력 1 회복 / 겨울: 근접 타격한 적 구속 I 2초 */
public class Persephone extends Ability {
    private final Set<UUID> winter = new HashSet<>();
    private final Map<UUID, Integer> beat = new HashMap<>();

    public Persephone() {
        super("persephone", "페르세포네", Grade.B, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 10, 0,
                "쓸 때마다 봄과 겨울이 바뀜 (다음에 바꿀 때까지 유지)\n- 봄: 5초마다 체력 1 회복\n- 겨울: 근접 타격한 적 구속 I 2초",
                null);
    }

    @Override
    public void onGain(Player p) {
        tick(20, q -> { if (!winter.contains(q.getUniqueId()) && beat.merge(q.getUniqueId(), 1, Integer::sum) % 5 == 0 && plugin().game().canUseAbility(q)) heal(q, 1); });
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        boolean w = !winter.remove(p.getUniqueId());
        if (w) winter.add(p.getUniqueId());
        Msg.send(p, w ? "§b겨울이 왔어요 §7(근접 타격한 적 구속 I 2초)" : "§a봄이 왔어요 §7(5초마다 체력 1 회복)");
        p.getWorld().spawnParticle(w ? Particle.SNOWFLAKE : Particle.CHERRY_LEAVES, p.getLocation().add(0, 1, 0), 30, 0.5, 0.8, 0.5, 0);
        p.getWorld().playSound(p.getLocation(), w ? Sound.BLOCK_POWDER_SNOW_STEP : Sound.BLOCK_CHERRY_LEAVES_PLACE, 1.5f, 1f);
        return true;
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { if (winter.contains(p.getUniqueId()) && e.getEntity() instanceof LivingEntity t) effect(t, PotionEffectType.SLOWNESS, 2, 1); }

    @Override
    public void reset(Player p) { winter.remove(p.getUniqueId()); beat.remove(p.getUniqueId()); }
}
