package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** 불사조 (L): 경기마다 한 번 되살아남 */
public class Phoenix extends Ability {
    public Phoenix() {
        super("phoenix", "불사조", Grade.L, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "죽을 때 체력 10으로 되살아남 (경기마다 1번)\n- 불꽃이 주변 5칸으로 퍼짐\n- 맞은 적: 피해 8 + 불 5초",
                "재생 I이 항상 걸려 있음\n- 낙하 피해와 불 피해(불·불붙음·용암)를 받지 않음\n- 길동무의 능력에 당하지 않음");
        Fx.onClear(used::clear);
    }

    private final Set<UUID> used = new HashSet<>();

    @Override
    public void onFatal(Player p, EntityDamageEvent e) {
        if (e.isCancelled() || !used.add(p.getUniqueId())) return; // 1.6.1: 다른 능력이 이미 살렸으면 횟수를 쓰지 않음
        e.setCancelled(true);
        p.setHealth(Math.min(maxHealth(p), 10));
        p.setFireTicks(0);
        p.setFallDistance(0);
        p.setNoDamageTicks(20);
        Msg.send(p, "§6불길 속에서 되살아났어요! §7(이번 경기에서는 더 이상 되살아나지 않아요)");
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_TOTEM_USE, 1f, 0.8f);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 1.5f, 0.6f);
        Set<UUID> hit = new HashSet<>();
        repeat(p, 1, 20, i -> {
            org.bukkit.Location c = p.getLocation();
            // 온몸을 감싸는 불길 (발끝부터 머리 위까지 소용돌이)
            for (int k = 0; k < 16; k++) {
                double a = i * 0.6 + k * Math.PI / 8, y = (k % 8) * 0.28;
                p.getWorld().spawnParticle(Particle.FLAME, c.clone().add(Math.cos(a) * 0.6, y, Math.sin(a) * 0.6), 1, 0, 0, 0, 0.01);
            }
            p.getWorld().spawnParticle(Particle.LAVA, c.clone().add(0, 1, 0), 2, 0.3, 0.6, 0.3, 0);
            // 주변 5칸으로 퍼지는 불꽃 (0.5초 동안 반지름 0 → 5)
            if (i <= 10) {
                double rad = i * 0.5;
                for (int k = 0; k < 40; k++) {
                    double a = k * Math.PI / 20;
                    p.getWorld().spawnParticle(Particle.FLAME, c.clone().add(Math.cos(a) * rad, 0.3 + (k % 4) * 0.4, Math.sin(a) * rad), 1, 0, 0, 0, 0.02);
                }
                for (LivingEntity t : enemies(p, Math.max(1, rad)))
                    if (hit.add(t.getUniqueId()) && hurt(p, t, 8)) t.setFireTicks(100);
            }
            return true;
        });
    }

    @Override
    public java.util.Map<org.bukkit.potion.PotionEffectType, Integer> constant() { return java.util.Map.of(org.bukkit.potion.PotionEffectType.REGENERATION, 1); } // 1.6.3: 0 은 잘못된 단계(-1)가 됨 → 재생 I

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        switch (e.getCause()) { case FALL, FIRE, FIRE_TICK, LAVA -> { e.setCancelled(true); if (e.getCause() == EntityDamageEvent.DamageCause.FIRE_TICK) p.setFireTicks(0); } default -> {} }
    }

    @Override
    public void forget(UUID u) { super.forget(u); } // 1.6.1: 경기마다 한 사람 1번 (도플갱어로 다시 베껴도). 경기 끝에만 비움
}
