package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/**
 * 라 (GOD, 1.6.0): 철괴 우클릭 = 6초 동안 태양. 하늘이 보이는 곳의 모든 적이 불붙음 + 1초마다 피해 2 (지붕 아래·물속은 안전). 전체 알림.
 * 패시브: 낮에 하늘 아래 있으면 화염 피해 없음
 */
public class Ra extends Ability {
    static final int SEC = 6;
    static final double HURT = 2;

    public Ra() {
        super("ra", "라", Grade.GOD, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 100, SEC,
                "6초 동안 태양을 불러 하늘이 보이는 곳의 모든 적 플레이어를 태움\n- 적: 불붙음 + 1초마다 피해 2\n- 지붕 아래·물속은 안전\n- 전체 알림: \"(닉네임)님이 태양을 불렀습니다.\"",
                "낮에 하늘 아래 있으면 화염 피해 없음 (용암 피해는 받음)");
    }

    /** 머리 위로 막힌 블록이 없음 (빛 계산은 늦게 바뀌어서 블록으로 봄) */
    static boolean open(org.bukkit.Location eye) { return eye.getWorld().getHighestBlockYAt(eye, org.bukkit.HeightMap.MOTION_BLOCKING) <= eye.getBlockY(); }
    static boolean underSky(LivingEntity t) {
        return open(t.getEyeLocation()) && t.getLocation().getBlock().getType() != org.bukkit.Material.WATER
                && t.getEyeLocation().getBlock().getType() != org.bukkit.Material.WATER;
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        tellAll(p, "§6" + p.getName() + "님이 태양을 불렀습니다.");
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_TOTEM_USE, 0.8f, 1.4f);
        repeat(p, 20, SEC, i -> {
            for (Player t : enemyPlayers(p)) {
                if (!underSky(t)) continue;
                t.getWorld().spawnParticle(Particle.FLAME, t.getLocation().add(0, 2.2, 0), 12, 0.3, 0.2, 0.3, 0.01);
                if (sting(p, t, HURT)) t.setFireTicks(Math.max(t.getFireTicks(), 40));
            }
            return true;
        });
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        switch (e.getCause()) {
            case FIRE, FIRE_TICK, HOT_FLOOR, CAMPFIRE -> { }
            default -> { return; }
        }
        if (!night(p.getWorld().getTime()) && open(p.getEyeLocation())) { e.setCancelled(true); p.setFireTicks(0); }
    }
}
