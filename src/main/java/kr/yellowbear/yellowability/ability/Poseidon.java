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

/** 포세이돈 (L): 해일 */
public class Poseidon extends Ability {
    public Poseidon() {
        super("poseidon", "포세이돈", Grade.L, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 30, 0,
                "앞쪽으로 진짜 물 해일(너비 5칸, 길이 12칸, 높이 3칸)을 날려 닿은 적에게 피해 12 + 크게 밀어냄 + 구속 II 3초 (물은 흐르지 않고 지나가면 사라짐, 블록·벽은 통과 못 함)", "수중 호흡과 돌고래의 가호 항상 적용, 비가 오면 힘 I");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Location c = p.getLocation();
        double yaw = Math.toRadians(c.getYaw());
        Vector look = new Vector(-Math.sin(yaw), 0, Math.cos(yaw)), side = new Vector(Math.cos(yaw), 0, Math.sin(yaw));
        World world = c.getWorld();
        world.playSound(c, Sound.ITEM_TRIDENT_RIPTIDE_3, 1.5f, 0.6f); // 해일 소리 (주변도 들림)
        world.playSound(c, Sound.ENTITY_GENERIC_SPLASH, 1.5f, 0.7f);
        Set<UUID> hitOnce = new HashSet<>();
        List<List<Block>> rows = new ArrayList<>();
        // 너비 방향 세부 줄(0.4칸 간격) × 높이 3층: 블록·벽에 닿은 줄·층은 거기서 멈춤 (블록은 통과 못 함)
        int lanes = 14;
        boolean[][] stopped = new boolean[lanes][3];
        repeat(p, 2, 13, i -> { // 약 1초 동안 한 줄씩 나아감 (12줄 + 마지막에 치우기)
            if (rows.size() >= 2) for (Block b : rows.remove(0)) TideWater.take(b); // 지나간 줄은 바로 치움 (두 줄 두께)
            if (i >= 12) { for (List<Block> r : rows) for (Block b : r) TideWater.take(b); rows.clear(); return true; }
            Location w = c.clone().add(look.clone().multiply(i + 1));
            List<Block> row = new ArrayList<>();
            // 바라보는 방향 그대로(대각선 포함). 반 칸 간격으로 훑어서 대각선에서도 빈틈 없이 채움
            for (double fw = i + 0.5; fw < i + 1.5; fw += 0.4) for (int ln = 0; ln < lanes; ln++) {
                Location col = c.clone().add(look.clone().multiply(fw)).add(side.clone().multiply(-2.5 + ln * 5.0 / (lanes - 1)));
                for (int h = 0; h < 3; h++) {
                    if (stopped[ln][h]) continue;
                    Block b = world.getBlockAt(col.getBlockX(), c.getBlockY() + h, col.getBlockZ()); // 바닥 위에서만 (아래로 안 내려감)
                    if (TideWater.put(b)) { if (!row.contains(b)) row.add(b); } else stopped[ln][h] = true; // 블록·벽·자기장 밖이면 이 줄·층은 멈춤
                }
            }
            rows.add(row);
            Set<Block> wet = new HashSet<>(); for (List<Block> rw : rows) wet.addAll(rw);
            if (i % 3 == 0) world.playSound(w, Sound.BLOCK_WATER_AMBIENT, 1.2f, 1.4f);
            for (double k = -2.5; k <= 2.5; k += 0.5) w.getWorld().spawnParticle(Particle.SPLASH, w.clone().add(side.clone().multiply(k)).add(0, 0.8, 0), 10, 0.2, 0.7, 0.2, 0.1);
            for (double k = -2.5; k <= 2.5; k++) w.getWorld().spawnParticle(Particle.BUBBLE_POP, w.clone().add(side.clone().multiply(k)).add(0, 1.2, 0), 4, 0.2, 0.5, 0.2, 0.05);
            for (LivingEntity t : enemies(p, c, 16)) {
                // 물이 실제로 닿은 칸에 있는 적만 (벽 뒤 적은 안 맞음)
                if (!wet.contains(t.getLocation().getBlock()) && !wet.contains(t.getEyeLocation().getBlock())) continue;
                if (!hitOnce.add(t.getUniqueId())) continue;
                if (!hurt(p, t, 12)) continue;
                world.playSound(t.getLocation(), Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 1.2f, 1f); // 맞은 적 물소리
                t.setVelocity(look.clone().multiply(1.9).setY(0.6)); // 해일 방향으로, 조금 위로
                effect(t, PotionEffectType.SLOWNESS, 3, 2);
            }
            return true;
        });
        // 능력을 잃거나 죽어서 중간에 멈춰도 물이 남지 않게
        org.bukkit.Bukkit.getScheduler().runTaskLater(plugin(), () -> { for (List<Block> r : rows) for (Block b : r) TideWater.take(b); rows.clear(); }, 40L);
        return true;
    }

    @Override
    public Map<PotionEffectType, Integer> constant() { return Map.of(PotionEffectType.WATER_BREATHING, 1, PotionEffectType.DOLPHINS_GRACE, 1); }

    @Override
    public void onSecond(Player p, long sec) { if (p.getWorld().hasStorm()) buff(p, PotionEffectType.STRENGTH, 1.5, 1); }
}
