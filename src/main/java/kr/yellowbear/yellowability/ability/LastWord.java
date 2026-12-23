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

/** 자폭 (B): 쓰러질 때 크게 폭발 */
public class LastWord extends Ability {
    public LastWord() {
        super("lastword", "자폭", Grade.B, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "죽는 순간 크게 폭발: 가까울수록 세게: 한가운데 피해 25에서 멀어질수록 1칸마다 2.5씩 줄어 8칸에서 피해 5 (8칸 밖은 피해 없음), 반경 약 8칸까지 일반 폭발처럼 블록을 부숨 (단단한 블록은 덜 부서지고 흑요석 등은 버팀, 부서진 블록은 아이템으로 떨어짐, 경기가 끝나면 복원)", SAME);
    }

    @Override
    public void onFatal(Player p, EntityDamageEvent e) {
        var inv = p.getInventory();
        if (inv.getItemInMainHand().getType() == Material.TOTEM_OF_UNDYING || inv.getItemInOffHand().getType() == Material.TOTEM_OF_UNDYING) return; // 토템으로 살아남음
        org.bukkit.Location c = p.getLocation().add(0, 1, 0);
        org.bukkit.World w = c.getWorld();
        // 범위 8칸 전체에 큰 폭발 이펙트
        w.spawnParticle(Particle.EXPLOSION_EMITTER, c, 4, 1.5, 1, 1.5, 0);
        java.util.Random r = new java.util.Random();
        for (int k = 0; k < 24; k++) {
            double a = r.nextDouble() * Math.PI * 2, d = 3 + r.nextDouble() * (R - 3), y = (r.nextDouble() - 0.3) * 6;
            w.spawnParticle(Particle.EXPLOSION_EMITTER, c.clone().add(Math.cos(a) * d, y, Math.sin(a) * d), 1, 0, 0, 0, 0);
        }
        w.spawnParticle(Particle.LARGE_SMOKE, c, 300, R / 2.0, 3, R / 2.0, 0.05);
        w.spawnParticle(Particle.FLAME, c, 200, R / 2.0, 2, R / 2.0, 0.08);
        w.playSound(c, Sound.ENTITY_GENERIC_EXPLODE, 8f, 0.5f);
        w.playSound(c, Sound.ENTITY_DRAGON_FIREBALL_EXPLODE, 6f, 0.6f);
        w.playSound(c, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 4f, 0.8f);
        // 1.1.1: 두 명 남았을 때는 폭발 결과가 나올 때까지 승패 판정을 미룸 → 둘 다 죽으면 우승자 없음, 상대가 살면 상대 승리
        var game = plugin().game();
        boolean duel = game.eliminationOn() && game.isAlive(p) && game.aliveCount() == 2;
        if (duel) {
            game.holdWin(p.getUniqueId());
            org.bukkit.Bukkit.getScheduler().runTaskLater(plugin(), () -> game.releaseWin(p.getUniqueId()), 2L);
        }
        for (LivingEntity t : enemies(p, R)) hurt(p, t, damageAt(t.getLocation().distance(p.getLocation()))); // 처치는 자폭 능력자에게
        blast(c);
    }

    /** 1.1.1: 블록과 상자 같은 보관함 내용물을 그 자리에 떨어뜨림 */
    private static void dropOf(org.bukkit.block.Block b) {
        org.bukkit.Location at = b.getLocation().add(0.5, 0.5, 0.5);
        if (b.getState() instanceof org.bukkit.block.Container box && !(b.getState() instanceof org.bukkit.block.ShulkerBox))
            for (ItemStack it : box.getInventory().getContents()) if (it != null && !it.getType().isAir()) b.getWorld().dropItemNaturally(at, it.clone());
        for (ItemStack it : b.getDrops()) b.getWorld().dropItemNaturally(at, it);
    }

    /** 반경, 폭발 세기 (마크 폭발 계산으로 흙·돌 섞인 땅에서 약 8칸). 1.2.0: 12칸 → 8칸 (세기도 같은 비율 18 → 12) */
    private static final int R = 8;
    private static final float POWER = 12f;
    /** 1.2.0: 거리에 따라 줄어드는 피해. 0칸 MAX_DAMAGE → R 칸 MIN_DAMAGE (직선), R 밖은 0 */
    static final double MAX_DAMAGE = 25, MIN_DAMAGE = 5;
    static double damageAt(double d) { return d > R ? 0 : MAX_DAMAGE - (MAX_DAMAGE - MIN_DAMAGE) * d / R; }
    private static final int RAYS_PER_TICK = 1500;
    private static double[][] rays;

    /** 마크 폭발과 같은 방식: 사방으로 광선을 쏴서, 블록 폭발 저항만큼 힘이 줄며 힘이 남은 블록을 부숨. 폭발 피해·넉백·드롭 없음 */
    private void blast(org.bukkit.Location c) {
        if (rays == null) { // 정육면체 겉면 32x32 격자 방향 (마크는 16x16, 범위가 커서 촘촘하게)
            java.util.List<double[]> l = new java.util.ArrayList<>();
            int n = 32;
            for (int x = 0; x < n; x++) for (int y = 0; y < n; y++) for (int z = 0; z < n; z++) {
                if (x != 0 && x != n - 1 && y != 0 && y != n - 1 && z != 0 && z != n - 1) continue;
                double dx = x / (n - 1.0) * 2 - 1, dy = y / (n - 1.0) * 2 - 1, dz = z / (n - 1.0) * 2 - 1, len = Math.sqrt(dx * dx + dy * dy + dz * dz);
                l.add(new double[]{dx / len * 0.3, dy / len * 0.3, dz / len * 0.3});
            }
            rays = l.toArray(new double[0][]);
        }
        org.bukkit.World w = c.getWorld();
        int minY = w.getMinHeight(), maxY = w.getMaxHeight();
        var restore = plugin().restore();
        java.util.Random rnd = new java.util.Random();
        java.util.Set<org.bukkit.block.Block> done = new java.util.HashSet<>();
        int[] at = {0};
        org.bukkit.Bukkit.getScheduler().runTaskTimer(plugin(), task -> {
            int end = Math.min(rays.length, at[0] + RAYS_PER_TICK);
            for (; at[0] < end; at[0]++) {
                double[] d = rays[at[0]];
                float power = POWER * (0.7f + rnd.nextFloat() * 0.6f);
                double x = c.getX(), y = c.getY(), z = c.getZ();
                while (power > 0) {
                    if (y < minY || y >= maxY) break;
                    double dx = x - c.getX(), dy = y - c.getY(), dz = z - c.getZ();
                    if (dx * dx + dy * dy + dz * dz > R * R) break;
                    org.bukkit.block.Block b = w.getBlockAt((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
                    Material m = b.getType();
                    if (!m.isAir()) power -= (m.getBlastResistance() + 0.3f) * 0.3f;
                    if (power > 0 && !m.isAir() && !b.isLiquid() && m.getHardness() >= 0 && done.add(b)) {
                        restore.recordWithNeighbours(b);
                        dropOf(b); // 1.1.1: TNT처럼 부서진 블록을 아이템으로 (경기 끝에 떨어진 아이템은 치우고 블록은 복원)
                        b.setType(Material.AIR, false);
                    }
                    x += d[0]; y += d[1]; z += d[2];
                    power -= 0.22500001f;
                }
            }
            if (at[0] >= rays.length) task.cancel();
        }, 1L, 1L);
    }
}
