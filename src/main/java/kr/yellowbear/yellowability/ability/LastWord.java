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
        super("selfdestruct", "자폭", Grade.B, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "죽는 순간 크게 폭발함 (8칸)\n- 피해: 한가운데 30, 멀수록 줄어 8칸에서 15\n- 구덩이: 반지름 8칸, 깊이 5칸 (경기 후 복원)\n- 부서진 블록은 아이템으로 떨어짐\n- 토템으로 살아나면 터지지 않음\n- 둘만 남았을 때 함께 죽으면 우승자 없음", SAME);
    }

    @Override
    public void onFatal(Player p, EntityDamageEvent e) {
        if (e.isCancelled()) return; // 1.6.1: 다른 능력(세이브 포인트 등)이 이미 살렸으면 터지지 않음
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
        // 1.6.1: 자폭끼리 만나도 끝없이 터지지 않음 (AbilityListener.onFatal 이 같은 사람의 죽음 처리에 다시 들어오지 않음)
        for (LivingEntity t : enemies(p, R)) hurt(p, t, damageAt(t.getLocation().distance(p.getLocation()))); // 처치는 자폭 능력자에게
        MeteorFire.crater(p.getLocation(), R, DEPTH, 1, LastWord::dropOf); // 1.2.1: 운석처럼 그릇 모양 구덩이 (반지름 8칸, 가운데 깊이 5칸), 부서진 블록은 아이템으로
    }

    /** 1.1.1: 블록과 상자 같은 보관함 내용물을 그 자리에 떨어뜨림 */
    private static void dropOf(org.bukkit.block.Block b) {
        if (kr.yellowbear.yellowability.YellowAbility.get().restore().trialNear(b)) return; // 1.6.8: 써 보기 중엔 떨구지 않음
        org.bukkit.Location at = b.getLocation().add(0.5, 0.5, 0.5);
        if (b.getState() instanceof org.bukkit.block.Container box && !(b.getState() instanceof org.bukkit.block.ShulkerBox))
            for (ItemStack it : (box instanceof org.bukkit.block.Chest ch ? ch.getBlockInventory() : box.getInventory()).getContents()) if (it != null && !it.getType().isAir()) b.getWorld().dropItemNaturally(at, it.clone()); // 1.6.8: 큰 상자는 이 칸 몫만
        for (ItemStack it : b.getDrops()) b.getWorld().dropItemNaturally(at, it);
    }

    /** 피해·구덩이 반경 8칸. 1.2.1: 구덩이 가운데 깊이 5칸 (운석과 같은 그릇 모양) */
    private static final int R = 8;
    private static final int DEPTH = 5;
    /** 1.2.0: 거리에 따라 줄어드는 피해. 0칸 MAX_DAMAGE → R 칸 MIN_DAMAGE (직선), R 밖은 0 */
    static final double MAX_DAMAGE = 30, MIN_DAMAGE = 15; // 1.3.1
    static double damageAt(double d) { return d > R ? 0 : MAX_DAMAGE - (MAX_DAMAGE - MIN_DAMAGE) * d / R; }
}
