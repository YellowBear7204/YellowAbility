package kr.yellowbear.yellowability.ability;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.*;

/** 헤르메스 (S): 7초 동안 비행 (1.3.7: 순간이동 → 비행) */
public class Hermes extends Ability {
    public Hermes() {
        super("hermes", "헤르메스", Grade.S, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 55, 7,
                "7초 동안 하늘을 날 수 있음\n- 끝나면 비행이 풀림", "신속 I 항상 적용\n- 낙하 피해를 받지 않음");
    }

    @Override
    public int duration() { return 7; }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        activate(p, duration());
        p.setAllowFlight(true);
        p.setVelocity(p.getVelocity().setY(0.5));
        org.bukkit.Bukkit.getScheduler().runTaskLater(plugin(), () -> { if (p.isOnline() && !p.isDead() && p.getAllowFlight()) p.setFlying(true); }, 3L); // 1.6.2: 그새 능력을 잃었으면 날지 않음
        p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation().add(0, 0.5, 0), 30, 0.4, 0.2, 0.4, 0.05);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BREEZE_SHOOT, 1f, 1.5f);
        repeat(p, 5, duration() * 4, i -> { if (p.isFlying()) p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation(), 3, 0.2, 0.1, 0.2, 0.01); return true; });
        // 능력을 잃거나 죽어도 반드시 끝나게 따로 예약
        org.bukkit.Bukkit.getScheduler().runTaskLater(plugin(), () -> { if (holds(p)) land(p); }, duration() * 20L); // 1.6.5: 그새 능력이 바뀌었으면 (바뀔 때 이미 내려옴) 새 능력의 비행을 끄지 않음
        return true;
    }

    /** 비행 해제 (창작·관전 모드는 그대로) */
    private static void land(Player p) {
        if (!p.isOnline()) return;
        GameMode m = p.getGameMode();
        if (m == GameMode.CREATIVE || m == GameMode.SPECTATOR) return;
        p.setFlying(false);
        p.setAllowFlight(false);
        p.setFallDistance(0);
    }

    @Override
    public void reset(Player p) { land(p); }

    @Override
    public Map<PotionEffectType, Integer> constant() { return Map.of(PotionEffectType.SPEED, 1); }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { if (e.getCause() == EntityDamageEvent.DamageCause.FALL) e.setCancelled(true); }
}
