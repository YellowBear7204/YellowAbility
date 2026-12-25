package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 슬라임 (B, 1.5.0): 체력이 절반 이하가 되면 작은 슬라임 3마리로 갈라짐 (체력 4, 피해 2, 15초, 가장 가까운 적을 쫓음). 나는 그대로 남음. 쿨타임 40초.
 * 마크의 가장 작은 슬라임은 플레이어를 때리지 못해서, 한 단계 큰 슬라임을 0.5배 크기로 줄여 씀. 패시브: 낙하 피해 없음, 점프 강화 II
 */
public class Slime extends Ability {
    static final int COUNT = 3, SEC = 15, COOL = 40;
    static final double HP = 4, HIT = 2;
    private final Map<UUID, Long> ready = new HashMap<>();

    public Slime() {
        super("slime", "슬라임", Grade.B, Kind.PASSIVE, Effect.AUTO, null, COOL, SEC,
                "체력이 절반 이하가 되면 작은 슬라임 3마리로 갈라짐\n- 슬라임: 체력 4, 피해 2, 15초 뒤 사라짐\n- 가장 가까운 적을 쫓아가 공격\n- 나는 그대로 남아 함께 싸움",
                "낙하 피해를 받지 않음\n- 점프 강화 II 상시");
    }

    @Override
    public void onGain(Player p) { Minions.listen(); }

    @Override
    public Map<PotionEffectType, Integer> constant() { return Map.of(PotionEffectType.JUMP_BOOST, 2); }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL) { e.setCancelled(true); return; }
        double before = p.getHealth();
        org.bukkit.Bukkit.getScheduler().runTask(plugin(), () -> {
            if (!p.isOnline() || p.isDead() || !holds(p)) return;
            double half = maxHealth(p) / 2;
            if (before <= half || p.getHealth() > half) return; // 절반 위에서 아래로 내려갈 때만
            long now = System.currentTimeMillis();
            if (ready.getOrDefault(p.getUniqueId(), 0L) > now) return;
            ready.put(p.getUniqueId(), now + COOL * 1000L);
            split(p);
        });
    }

    private void split(Player p) {
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_SLIME_SQUISH, 1.5f, 0.8f);
        p.getWorld().spawnParticle(Particle.ITEM_SLIME, p.getLocation().add(0, 1, 0), 40, 0.5, 0.5, 0.5, 0.1);
        for (int k = 0; k < COUNT; k++) {
            double a = Math.PI * 2 * k / COUNT;
            org.bukkit.entity.Slime s = track(p, p.getWorld().spawn(p.getLocation().add(Math.cos(a), 0.2, Math.sin(a)), org.bukkit.entity.Slime.class, m -> {
                m.setSize(2);
                var sc = m.getAttribute(Attribute.GENERIC_SCALE);
                if (sc != null) sc.setBaseValue(0.5);
                m.getAttribute(Attribute.GENERIC_MAX_HEALTH).setBaseValue(HP);
                m.setHealth(HP);
                m.getAttribute(Attribute.GENERIC_ATTACK_DAMAGE).setBaseValue(HIT);
                m.setCustomName("§a" + p.getName() + "의 슬라임");
            }));
            Minions.own(this, p, s, SEC);
        }
    }

    @Override
    public void reset(Player p) { ready.remove(p.getUniqueId()); }
}
