package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.*;

/** 메트로놈 (A, 1.6.0): 1.5초마다 나에게만 똑딱 소리, 소리 난 뒤 0.4초 안의 근접 타격 피해 +3 (박자 한 번에 1번만) */
public class Metronome extends Ability {
    private final Map<UUID, Long> beat = new HashMap<>();
    private final Set<UUID> spent = new HashSet<>();

    public Metronome() {
        super("metronome", "메트로놈", Grade.A, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "1.5초마다 나는 똑딱 소리에 맞춰 때리면 강해짐\n- 소리 난 뒤 0.4초 안의 근접 타격: 피해 +3\n- 소리는 나에게만 들림\n- 박자 한 번에 타격 1번만 적용", SAME);
    }

    @Override
    public void onGain(Player p) {
        tick(30, q -> {
            if (!plugin().game().canUseAbility(q)) return;
            beat.put(q.getUniqueId(), System.currentTimeMillis());
            spent.remove(q.getUniqueId());
            q.playSound(q, Sound.BLOCK_NOTE_BLOCK_HAT, 1f, 1.4f);
        });
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        Long b = beat.get(p.getUniqueId());
        if (b == null || System.currentTimeMillis() - b > 400 || !spent.add(p.getUniqueId())) return;
        e.setDamage(e.getDamage() + 3);
        p.spawnParticle(Particle.NOTE, e.getEntity().getLocation().add(0, 2, 0), 1, 0, 0, 0, 0.5);
    }

    @Override
    public void reset(Player p) { beat.remove(p.getUniqueId()); spent.remove(p.getUniqueId()); }
}
