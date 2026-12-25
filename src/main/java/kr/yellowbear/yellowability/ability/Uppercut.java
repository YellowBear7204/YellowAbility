package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

/**
 * 철 골렘 (S, 1.5.0 새로 만듦. id irongolem, 옛 id uppercut): 철괴 좌클릭 = 4칸 안의 바라보는 적을 올려침 (피해 6 + 높이 띄움, 떨어진 곳 3칸 안의 다른 적 피해 3),
 * 철괴 우클릭 = 철괴 3개로 몸을 고침 (체력 6, 가득 차면 못 씀). 두 기술은 쿨타임을 따로 씀 (올려치기 40초, 고치기 30초).
 * 패시브: 최대 체력 +4, 밀려나는 거리 50% 감소, 이동 속도 10% 감소
 */
public class Uppercut extends Ability {
    static final double REACH = 4, HIT = 6, SPLASH = 3, SPLASH_R = 3, HEAL = 6, HP = 4;
    static final int COST = 3;
    static final String HEALTH = "irongolem_health", KB = "irongolem_knockback", SPEED = "irongolem_speed";

    public Uppercut() {
        super("irongolem", "철 골렘", Grade.S, Kind.ACTIVE, Effect.INSTANT, Trigger.LEFT_CLICK, 40, 0,
                "철괴 좌클릭: 바라보는 적을 올려침 (4칸 안)\n- 맞은 적: 피해 6 + 높이 띄움\n- 띄운 적이 떨어진 곳 3칸 안의 다른 적: 피해 3\n철괴 우클릭: 철괴 3개로 몸을 고침\n- 나: 체력 6 회복\n- 체력이 가득 차 있으면 쓸 수 없음\n- 두 기술은 쿨타임을 따로 씀",
                "최대 체력 +4\n- 밀려나는 거리 50% 감소\n- 이동 속도 10% 감소");
    }

    @Override public String usage() { return "철괴 좌클릭 / 철괴 우클릭"; }
    @Override public Trigger secondTrigger() { return Trigger.RIGHT_CLICK; }
    @Override public int goldCooldown() { return 30; }
    @Override public String firstLabel() { return "올려치기"; }
    @Override public String secondLabel() { return "고치기"; }

    @Override
    public void onGain(Player p) {
        Attrs.add(p, Attribute.GENERIC_MAX_HEALTH, HEALTH, HP, AttributeModifier.Operation.ADD_NUMBER);
        Attrs.add(p, Attribute.GENERIC_KNOCKBACK_RESISTANCE, KB, 0.5, AttributeModifier.Operation.ADD_NUMBER);
        Attrs.add(p, Attribute.GENERIC_MOVEMENT_SPEED, SPEED, -0.10, AttributeModifier.Operation.ADD_SCALAR);
    }

    /** 좌클릭: 올려치기 */
    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, REACH, 0.6);
        if (t == null) return fail(p, "4칸 안에 바라보는 적이 없어요");
        if (hit != null) hit.setCancelled(true); // 평타 대신 기술 피해 한 번
        if (!hurt(p, t, HIT)) return fail(p, "지금은 그 적을 때릴 수 없어요");
        shove(p, t, new Vector(0, 1.25, 0));
        t.getWorld().playSound(t.getLocation(), Sound.ENTITY_IRON_GOLEM_ATTACK, 1.2f, 0.8f);
        t.getWorld().spawnParticle(Particle.EXPLOSION, t.getLocation(), 1);
        boolean[] up = {false};
        repeat(p, 2, 60, i -> {
            if (!t.isValid() || t.isDead()) return false;
            if (!t.isOnGround()) { up[0] = true; return true; }
            if (!up[0] && i < 5) return true; // 아직 뜨기 전
            Location at = t.getLocation();
            at.getWorld().spawnParticle(Particle.BLOCK, at, 30, 1, 0.1, 1, 0, Material.IRON_BLOCK.createBlockData());
            at.getWorld().playSound(at, Sound.ENTITY_IRON_GOLEM_DAMAGE, 1f, 0.7f);
            for (LivingEntity o : enemies(p, at, SPLASH_R)) if (o != t) hurt(p, o, SPLASH);
            return false;
        });
        return true;
    }

    /** 우클릭: 고치기 (철괴 3개를 쓰고 1개는 남김) */
    @Override
    public boolean useGold(Player p) {
        if (p.getHealth() >= maxHealth(p)) return fail(p, "체력이 가득 차 있어요");
        if (!p.getInventory().containsAtLeast(new ItemStack(Material.IRON_INGOT), COST + 1)) return fail(p, "철괴가 " + (COST + 1) + "개 이상 있어야 해요 (3개 쓰고 1개는 남김)");
        p.getInventory().removeItem(new ItemStack(Material.IRON_INGOT, COST));
        heal(p, HEAL);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_IRON_GOLEM_REPAIR, 1.2f, 1f);
        p.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, p.getLocation().add(0, 1, 0), 15, 0.4, 0.6, 0.4, 0);
        return true;
    }

    @Override
    public void reset(Player p) {
        Attrs.remove(p, Attribute.GENERIC_MAX_HEALTH, HEALTH);
        Attrs.remove(p, Attribute.GENERIC_KNOCKBACK_RESISTANCE, KB);
        Attrs.remove(p, Attribute.GENERIC_MOVEMENT_SPEED, SPEED);
    }
}
