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

/** 아프로디테 (SS): 매혹 */
public class Aphrodite extends Ability {
    public Aphrodite() {
        super("aphrodite", "아프로디테", Grade.SS, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 30, 4,
                "바라보는 적을 매혹함 (최대 15칸, 4초 동안)\n- 적: 공격과 능력을 쓸 수 없음\n- 적: 나에게 천천히 끌려옴\n- 벽 너머의 적은 고를 수 없음", "근접 공격을 받으면 20% 확률로 공격자를 약하게 만듦\n- 공격자: 나약함 I 3초 (피해는 없음)");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 15);
        if (t == null) return fail(p, "15칸 안에 바라보는 적이 없어요");
        if (t instanceof Player q) {
            plugin().abilities().silence(q, duration());
            plugin().abilities().pacify(q, duration());
            kr.yellowbear.yellowability.Msg.bar(q, "§d매혹됐어요! " + duration() + "초 동안 공격과 능력을 쓸 수 없어요");
        }
        p.getWorld().playSound(t.getLocation(), Sound.ENTITY_ALLAY_AMBIENT_WITHOUT_ITEM, 1.2f, 1.3f);
        activate(p, duration());
        repeat(p, 4, duration() * 5, i -> {
            if (t.isDead() || t.getWorld() != p.getWorld() || !hostile(p, t)) { deactivate(p); return false; }
            t.getWorld().spawnParticle(Particle.HEART, t.getLocation().add(0, 2.1, 0), 1, 0.3, 0.1, 0.3, 0);
            if (t instanceof Mob m) m.setTarget(null);
            Vector d = p.getLocation().toVector().subtract(t.getLocation().toVector()).setY(0);
            if (d.length() > 2) shove(p, t, d.normalize().multiply(0.28).setY(t.isOnGround() ? 0.08 : t.getVelocity().getY()));
            return true;
        });
        return true;
    }

    private final Random rnd = new Random();

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (melee(e) && e instanceof EntityDamageByEntityEvent h && h.getDamager() instanceof LivingEntity t && hostile(p, t) && rnd.nextInt(5) == 0) effect(t, PotionEffectType.WEAKNESS, 3, 1);
    }
}
