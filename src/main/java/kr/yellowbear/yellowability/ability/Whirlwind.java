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

/** 회오리베기 (SS): 주변 모두 베기 */
public class Whirlwind extends Ability {
    public Whirlwind() {
        super("whirl", "회오리베기", Grade.SS, Kind.ACTIVE, Effect.INSTANT, Trigger.LEFT_CLICK, 8, org.bukkit.Material.IRON_SWORD,
                "몸을 돌려 주변 5칸에 회오리 칼바람을 일으켜 닿은 적 모두에게 그 검의 피해 + 밀쳐 냄", null);
    }

    /** 나무~네더라이트 모든 검 */
    @Override
    public boolean usesItem(org.bukkit.Material m) { return m != null && m.name().endsWith("_SWORD"); }

    @Override
    public String itemName() { return "검"; }

    /** 손에 든 검으로 직접 때릴 때와 같은 피해 (무기 피해 설정·1.8 값·날카로움·힘 포함, 게이지는 가득 찬 것으로) */
    private double swordDamage(Player p) {
        var at = p.getAttribute(org.bukkit.attribute.Attribute.GENERIC_ATTACK_DAMAGE);
        double d = at != null ? at.getValue() : 1;
        int sh = p.getInventory().getItemInMainHand().getEnchantmentLevel(org.bukkit.enchantments.Enchantment.SHARPNESS);
        if (sh > 0) d += plugin().weaponOld() ? 1.25 * sh : 0.5 * sh + 0.5;
        return d;
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Location c = p.getLocation();
        double dmg = swordDamage(p);
        // 칼바람 파티클이 0.4초 동안 한 바퀴 돌며 반지름 5칸까지 퍼짐
        repeat(p, 1, 8, i -> {
            Location o = p.getLocation();
            for (int k = 0; k < 6; k++) {
                double a = (i * 6 + k) * Math.PI * 2 / 48;
                for (double r = 1.2; r <= 5; r += 1.25) p.getWorld().spawnParticle(Particle.SWEEP_ATTACK, o.clone().add(Math.cos(a) * r, 1, Math.sin(a) * r), 1, 0, 0, 0, 0);
            }
            if (i % 3 == 0) p.getWorld().spawnParticle(Particle.CLOUD, o.clone().add(0, 1, 0), 20, 2.5, 0.2, 2.5, 0.05);
            return true;
        });
        p.getWorld().playSound(c, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.4f, 0.6f);
        p.getWorld().playSound(c, Sound.ENTITY_BREEZE_WIND_BURST, 1f, 1.2f);
        LivingEntity direct = hit != null && hit.getEntity() instanceof LivingEntity le ? le : null;
        for (LivingEntity t : enemies(p, 5)) {
            if (!p.hasLineOfSight(t)) continue; // 벽 뒤는 안 맞음
            boolean hitNow = t == direct || hurt(p, t, dmg); // 직접 때린 적은 그 공격으로 맞았으니 두 번 안 맞음
            if (!hitNow) continue;
            Vector v = t.getLocation().toVector().subtract(c.toVector()).setY(0);
            t.setVelocity((v.lengthSquared() < 0.01 ? c.getDirection().setY(0) : v).normalize().multiply(0.8).setY(0.35));
        }
        return true;
    }
}
