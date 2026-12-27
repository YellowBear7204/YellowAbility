package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.util.Vector;

/** 도발 (C, 1.6.0): 철괴 우클릭 = 바라보는 적(12칸)이 2초 동안 나만 쳐다봄 (시선이 계속 나에게 돌아옴) */
public class Taunt extends Ability {
    static final int SEC = 2;

    public Taunt() {
        super("taunt", "도발", Grade.C, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 20, SEC,
                "바라보는 적이 2초 동안 나만 쳐다보게 함 (최대 12칸)\n- 대상의 시선이 계속 나에게 돌아옴",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 12);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        if (Fx.factor(t, "control") <= 0) { fail(p, "도발할 수 없는 적이에요"); return true; } // 1.6.5: 안내 없이 쿨타임만 돌던 것 (꼭두각시와 같게)
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.5f, 0.6f);
        repeat(p, 2, SEC * 10, i -> {
            if (!t.isValid() || t.isDead() || t.getWorld() != p.getWorld()) return false;
            Location at = t.getLocation();
            Vector d = p.getEyeLocation().toVector().subtract(t.getEyeLocation().toVector());
            Location look = at.clone().setDirection(d);
            if (Math.abs(look.getYaw() - at.getYaw()) % 360 < 4 && Math.abs(look.getPitch() - at.getPitch()) < 4) return true;
            if (t instanceof Player) { Vector v = t.getVelocity(); t.teleport(look); t.setVelocity(v); }
            else t.setRotation(look.getYaw(), look.getPitch());
            return true;
        });
        return true;
    }
}
