package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/** 반사 (C): 받은 피해를 돌려줌 */
public class Reflector extends Ability {
    public Reflector() {
        super("reflect", "반사", Grade.C, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "받은 근접·투사체 피해(갑옷으로 줄어든 뒤)를 40% 확률로 20~60%(무작위) 공격자에게 돌려줌. 돌려준 피해도 상대 갑옷에 다시 줄어서, 철 갑옷 상대에게는 실제로 약 8~24%만 들어감", SAME);
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (!(e instanceof EntityDamageByEntityEvent by)) return;
        LivingEntity from = melee(e) && by.getDamager() instanceof LivingEntity l ? l
                : by.getDamager() instanceof Projectile pr && pr.getShooter() instanceof LivingEntity s ? s : null;
        if (from == null || from == p) return;
        if (Math.random() >= 0.40) return; // 40% 확률
        double back = e.getFinalDamage() * (20 + (int) (Math.random() * 41)) / 100.0; // 20~60% (1% 단위)
        if (back <= 0) return;
        Bukkit.getScheduler().runTask(plugin(), () -> {
            if (!p.isOnline() || !hurt(p, from, back)) return;
            from.getWorld().spawnParticle(Particle.ENCHANT, from.getLocation().add(0, 1, 0), 20, 0.4, 0.6, 0.4, 0.5);
            p.getWorld().playSound(p.getLocation(), Sound.ITEM_SHIELD_BLOCK, 0.6f, 1.6f);
        });
    }
}
