package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.util.Vector;

/** 꼭두각시술사 (SS, 1.6.0): 철괴 우클릭 = 바라보는 적(15칸)을 3초 동안 조종, 대상은 내가 바라보는 방향으로 저절로 걸어가고 공격 불가 */
public class Puppeteer extends Ability {
    static final int RANGE = 15, SEC = 3;

    public Puppeteer() {
        super("puppeteer", "꼭두각시술사", Grade.SS, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 50, SEC,
                "바라보는 적을 조종함 (최대 " + RANGE + "칸, 3초 동안)\n- 대상: 내가 바라보는 방향으로 저절로 걸어감\n- 그동안 대상은 공격할 수 없음",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, RANGE);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        double sec = SEC * Fx.factor(t, "control");
        if (sec <= 0) { fail(p, "조종할 수 없는 적이에요"); return true; }
        Fx.disarm(t, sec);
        p.getWorld().playSound(t.getLocation(), Sound.BLOCK_TRIPWIRE_ATTACH, 1.5f, 0.6f);
        repeat(p, 2, (int) (sec * 10), i -> {
            if (!t.isValid() || t.isDead()) return false;
            Vector d = p.getEyeLocation().getDirection().setY(0);
            if (d.lengthSquared() < 0.01) return true;
            Vector dir = d.normalize(); // 1.6.3: normalize() 가 d 를 바꿔서 밀기가 3.6배 세지던 문제
            shove(p, t, dir.clone().multiply(0.28).setY(t.isOnGround() && !t.getLocation().add(dir).getBlock().isPassable() ? 0.42 : t.getVelocity().getY()));
            if (i % 3 == 0) t.getWorld().spawnParticle(Particle.ENCHANT, t.getLocation().add(0, 2.2, 0), 4, 0.2, 0.1, 0.2, 0);
            return true;
        });
        return true;
    }
}
