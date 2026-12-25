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

/** 검사 (SS, 1.1.1 회오리베기에서 바뀜): 앞쪽 부채꼴 베기 */
public class Whirlwind extends Ability {
    public Whirlwind() {
        super("swordsman", "검사", Grade.SS, Kind.ACTIVE, Effect.INSTANT, Trigger.LEFT_CLICK, 2, org.bukkit.Material.IRON_SWORD, // 1.3.2: 쿨타임 1초 → 2초
                "앞쪽을 부채꼴로 크게 벰 (5칸, 90도)\n- 맞은 적: 들고 있는 검의 피해 + 밀려남\n- 벽 뒤의 적은 맞지 않음\n- 직접 때린 적은 두 번 맞지 않음", null);
    }

    /** 나무~네더라이트 모든 검 */
    @Override
    public boolean usesItem(org.bukkit.Material m) { return m != null && m.name().endsWith("_SWORD"); }

    @Override
    public String itemName() { return "검"; }

    /** 1.1.1: 검 능력은 검을 따로 주지 않음 */
    @Override
    public java.util.List<org.bukkit.inventory.ItemStack> giveItems() { return new java.util.ArrayList<>(); }

    /** 손에 든 검으로 직접 때릴 때와 같은 피해 (무기 피해 설정·1.8 값·날카로움·힘 포함, 게이지는 가득 찬 것으로) */
    private double swordDamage(Player p) {
        var at = p.getAttribute(org.bukkit.attribute.Attribute.GENERIC_ATTACK_DAMAGE);
        double d = at != null ? at.getValue() : 1;
        int sh = p.getInventory().getItemInMainHand().getEnchantmentLevel(org.bukkit.enchantments.Enchantment.SHARPNESS);
        if (sh > 0) d += plugin().weaponOld() ? 1.25 * sh : 0.5 * sh + 0.5;
        return d;
    }

    /** 1.1.1 검사: 앞 5칸, 바라보는 방향 좌우 45도(모두 90도) 부채꼴 */
    static final double RANGE = 5, HALF_ANGLE = 45;

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Location c = p.getLocation();
        double dmg = swordDamage(p);
        Vector look = c.getDirection().setY(0);
        if (look.lengthSquared() < 1e-6) look = new Vector(0, 0, 1);
        look.normalize();
        // 앞쪽 부채꼴로 칼바람 파티클
        for (double a = -HALF_ANGLE; a <= HALF_ANGLE; a += 15) {
            Vector d = look.clone().rotateAroundY(Math.toRadians(a));
            for (double r = 1.2; r <= RANGE; r += 1.2) p.getWorld().spawnParticle(Particle.SWEEP_ATTACK, c.clone().add(d.clone().multiply(r)).add(0, 1, 0), 1, 0, 0, 0, 0);
        }
        p.getWorld().playSound(c, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.4f, 0.8f);
        LivingEntity direct = hit != null && hit.getEntity() instanceof LivingEntity le ? le : null;
        for (LivingEntity t : enemies(p, RANGE)) {
            Vector to = t.getLocation().toVector().subtract(c.toVector()).setY(0);
            if (to.lengthSquared() > 0.01 && Math.toDegrees(to.clone().normalize().angle(look)) > HALF_ANGLE) continue; // 부채꼴 밖
            if (!p.hasLineOfSight(t)) continue; // 벽 뒤는 안 맞음
            boolean hitNow = t == direct || hurt(p, t, dmg); // 직접 때린 적은 그 공격으로 맞았으니 두 번 안 맞음
            if (!hitNow) continue;
            shove(p, t, (to.lengthSquared() < 0.01 ? look.clone() : to).normalize().multiply(0.8).setY(0.35));
        }
        return true;
    }
}
