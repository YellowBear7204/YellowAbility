package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 처용 (S, 1.6.0): 철괴 우클릭 = 내 나쁜 효과를 가장 가까운 적(15칸)에게 모두 옮김, 이후 10초 동안 나쁜 효과에 안 걸림 */
public class Cheoyong extends Ability {
    private final Map<UUID, Long> ward = new HashMap<>();
    private static boolean resisting;

    public Cheoyong() {
        super("cheoyong", "처용", Grade.A, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 35, 0,
                "내게 걸린 나쁜 효과를 가장 가까운 적에게 모두 옮김 (15칸 안)\n- 이후 10초 동안 나쁜 효과에 걸리지 않음",
                null);
    }

    boolean warded(LivingEntity t) { return ward.getOrDefault(t.getUniqueId(), 0L) > System.currentTimeMillis(); }

    @Override
    public void onGain(Player p) { if (!resisting) { resisting = true; Fx.resist((t, kind) -> kind.startsWith("potion:") && warded(t) && Fx.BAD.stream().anyMatch(b -> Fx.key(b).equals(kind)) ? 0 : 1 /* 1.6.5: 나쁜 효과만 (예전엔 황금 사과 재생·흡수까지 모두 막았음) */); } }

    @Override
    public Set<PotionEffectType> immuneFor(Player p) { return warded(p) ? Fx.BAD : Set.of(); }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        List<PotionEffect> bad = new ArrayList<>();
        for (PotionEffect e : p.getActivePotionEffects()) if (Fx.bad(e.getType())) bad.add(e);
        LivingEntity near = null;
        double best = 15 * 15 + 1;
        for (LivingEntity t : enemies(p, 15)) { double d = t.getLocation().distanceSquared(p.getLocation()); if (d < best) { best = d; near = t; } }
        for (PotionEffect e : bad) {
            p.removePotionEffect(e.getType());
            if (near != null) effect(near, e.getType(), e.getDuration() < 0 ? 30 : e.getDuration() / 20.0, e.getAmplifier() + 1);
        }
        ward.put(p.getUniqueId(), System.currentTimeMillis() + 10_000);
        p.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, p.getLocation().add(0, 1, 0), 20, 0.4, 0.6, 0.4, 0);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_EVOKER_CAST_SPELL, 1f, 1.4f);
        if (near != null && !bad.isEmpty()) near.getWorld().spawnParticle(Particle.WITCH, near.getLocation().add(0, 1, 0), 20, 0.3, 0.6, 0.3, 0);
        return true;
    }

    @Override
    public void reset(Player p) { ward.remove(p.getUniqueId()); }
}
