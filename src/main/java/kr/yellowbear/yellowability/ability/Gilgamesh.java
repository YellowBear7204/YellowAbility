package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 길가메시 (A, 1.6.0): 철괴 우클릭 = 바라보는 적(15칸)을 하늘의 사슬로 묶음, 이동 불가 (F 1초, 한 등급마다 +0.25초, GOD 2.75초) */
public class Gilgamesh extends Ability {
    public Gilgamesh() {
        super("gilgamesh", "길가메시", Grade.A, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 30, 0,
                "바라보는 적을 하늘의 사슬로 묶음 (최대 15칸)\n- 1초 동안 이동 불가\n- 대상의 능력 등급이 높을수록 길어짐 (F 1초, 한 등급마다 +0.25초, GOD 2.75초)",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 15);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        double sec = 1;
        if (t instanceof Player q) { Ability a = plugin().abilities().of(q); if (a != null) sec = 1 + 0.25 * (Grade.F.ordinal() - a.grade.ordinal()); }
        Fx.root(t, sec);
        t.getWorld().spawnParticle(Particle.ENCHANT, t.getLocation().add(0, 1, 0), 40, 0.4, 0.8, 0.4, 0.5);
        t.getWorld().playSound(t.getLocation(), Sound.BLOCK_CHAIN_PLACE, 1.5f, 1f);
        return true;
    }
}
