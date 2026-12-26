package kr.yellowbear.yellowability.ability;

import org.bukkit.Material;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * 스켈레톤 (A, 1.5.0): 활을 반만 당겨도 끝까지 당긴 화살(치명타)이 나감, 맞은 적 추가 피해 1, 끝까지 당기면 화살이 20% 더 빠름.
 * 패시브: 낮에 투구 없이 하늘이 보이는 곳에 있으면 몸에 불이 붙음. 활 1, 화살 64
 */
public class Skeleton extends Ability {
    static final double FULL = 3.0, FAST = 1.2, BONUS = 1;
    static final String TAG = "ya_skeleton";

    public Skeleton() {
        super("skeleton", "스켈레톤", Grade.A, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "활을 반만 당겨도 끝까지 당긴 화살이 나감\n- 맞은 적: 추가 피해 1\n- 끝까지 당기면 화살이 20% 더 빠름",
                "낮에 투구 없이 하늘이 보이는 곳에 있으면 몸에 불이 붙음");
    }

    @Override public String usage() { return "활 발사 (자동)"; }
    @Override public boolean bowUser() { return true; }

    @Override
    public List<ItemStack> giveItems() { return new ArrayList<>(List.of(new ItemStack(Material.BOW, 1), new ItemStack(Material.ARROW, 64))); }

    @Override
    public String passiveLine() { return passive + "\n- (" + giveText() + ")"; }

    @Override
    public void onGain(Player p) { tick(20, this::sunburn); }

    @Override
    public void onShoot(Player p, EntityShootBowEvent e) {
        if (!(e.getProjectile() instanceof AbstractArrow a)) return;
        float force = e.getForce() / 3f; // 1.6.3: 활 힘은 0~3 (예전엔 조금만 당겨도 끝까지 당긴 것으로 침)
        if (force < 0.5f) return; // 반도 안 당기면 보통 화살
        var dir = a.getVelocity().clone().normalize();
        a.setVelocity(dir.multiply(force >= 1f ? FULL * FAST : FULL));
        a.setCritical(true);
        if (force >= 1f) a.setDamage(a.getDamage() / FAST); // 빨라진 만큼 피해가 늘지 않게 (빠르기만 20%)
        a.addScoreboardTag(TAG);
    }

    @Override
    public void onShotDamage(Player p, Projectile pr, EntityDamageByEntityEvent e) {
        if (pr instanceof Arrow && pr.getScoreboardTags().contains(TAG)) e.setDamage(e.getDamage() + BONUS);
    }
}
