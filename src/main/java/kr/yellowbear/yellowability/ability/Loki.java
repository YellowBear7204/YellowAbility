package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** 로키 (L, 1.6.0): 철괴 우클릭 = 15칸 안 적들의 자리를 무작위로 뒤섞음 (1명뿐이면 나와 바꿈), 뒤섞인 적 멀미 3초. 패시브: 받는 피해 15% 확률로 무시 */
public class Loki extends Ability {
    static final double R = 15;

    public Loki() {
        super("loki", "로키", Grade.L, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 60, 0,
                "15칸 안 적들의 자리를 서로 무작위로 뒤섞음\n- 적이 1명뿐이면 나와 자리를 바꿈\n- 벽 너머의 적은 뒤섞지 않음\n- 뒤섞인 적: 멀미 3초",
                "받는 피해를 15% 확률로 무시 (환영)");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        List<LivingEntity> ts = enemies(p, R);
        ts.removeIf(t -> !p.hasLineOfSight(t)); // 1.6.2: 벽 너머 적은 뒤섞지 않음
        if (ts.isEmpty()) return fail(p, R + "칸 안에 보이는 적이 없어요");
        List<LivingEntity> who = new ArrayList<>(ts);
        if (who.size() == 1) who.add(p);
        List<Location> spots = new ArrayList<>();
        for (LivingEntity t : who) spots.add(t.getLocation().clone());
        List<Location> to = new ArrayList<>(spots);
        do Collections.shuffle(to); while (same(spots, to)); // 모두가 자리를 옮기게 (2명이면 맞바꿈)
        for (int i = 0; i < who.size(); i++) {
            LivingEntity t = who.get(i);
            Location l = to.get(i).clone(); l.setYaw(t.getLocation().getYaw()); l.setPitch(t.getLocation().getPitch());
            t.getWorld().spawnParticle(Particle.WITCH, t.getLocation().add(0, 1, 0), 20, 0.3, 0.6, 0.3, 0);
            Fx.move(t, l);
            if (t != p) effect(t, PotionEffectType.NAUSEA, 3, 1);
        }
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1.5f, 1f);
        return true;
    }

    private static boolean same(List<Location> a, List<Location> b) {
        if (a.size() < 2) return false;
        for (int i = 0; i < a.size(); i++) if (a.get(i) == b.get(i)) return true;
        return false;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.VOID || e.getCause() == EntityDamageEvent.DamageCause.KILL) return;
        if (ThreadLocalRandom.current().nextDouble() < 0.15) { e.setCancelled(true); p.getWorld().spawnParticle(Particle.WITCH, p.getLocation().add(0, 1, 0), 15, 0.3, 0.6, 0.3, 0); }
    }
}
