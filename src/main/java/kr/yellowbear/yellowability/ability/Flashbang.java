package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

/** 섬광탄 (B, 1.6.0): 철괴 우클릭 = 바라보는 곳(20칸)에 섬광탄, 1.5초 뒤 터짐. 8칸 안에서 그곳을 보고 있던 플레이어 실명 3초 (나도 포함), 등을 돌리면 멀쩡함 */
public class Flashbang extends Ability {
    public Flashbang() {
        super("flashbang", "섬광탄", Grade.B, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 20, 0,
                "바라보는 곳에 섬광탄을 던짐 (최대 20칸, 1.5초 뒤 터짐)\n- 8칸 안에서 터지는 곳을 보고 있던 플레이어: 실명 3초 (나도 포함, 같은 팀 제외)\n- 등을 돌리고 있으면 멀쩡함",
                null);
    }

    static boolean clear(Location eye, Location c) { var d = c.toVector().subtract(eye.toVector()); double l = d.length(); return l < 0.3 || eye.getWorld().rayTraceBlocks(eye, d.normalize(), l - 0.2, org.bukkit.FluidCollisionMode.NEVER, true) == null; }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        var dir = p.getEyeLocation().getDirection();
        var r = p.getWorld().rayTraceBlocks(p.getEyeLocation(), dir, 20, org.bukkit.FluidCollisionMode.NEVER, true);
        Location c = r != null ? r.getHitPosition().toLocation(p.getWorld()).subtract(dir.clone().multiply(0.3)) : p.getEyeLocation().add(dir.clone().multiply(20));
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_SNOWBALL_THROW, 1f, 0.6f);
        for (double s = 0; s < p.getEyeLocation().distance(c); s += 1) p.getWorld().spawnParticle(Particle.SMOKE, p.getEyeLocation().add(dir.clone().multiply(s)), 1, 0, 0, 0, 0);
        Bukkit.getScheduler().runTaskLater(plugin(), () -> {
            c.getWorld().spawnParticle(Particle.FLASH, c, 2);
            c.getWorld().playSound(c, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 2f, 1.6f);
            for (Player q : c.getWorld().getPlayers()) {
                if (q.getGameMode() == org.bukkit.GameMode.SPECTATOR || q.getEyeLocation().distanceSquared(c) > 64) continue;
                if (plugin().game().running() && !plugin().game().isAlive(q)) continue;
                if (q != p && !hostile(p, q)) continue;
                if (looksAt(q, c, 60) && clear(q.getEyeLocation(), c)) effect(q, PotionEffectType.BLINDNESS, 3, 1);
            }
        }, 30L);
        return true;
    }
}
