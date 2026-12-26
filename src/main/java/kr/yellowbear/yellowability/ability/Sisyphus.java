package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;

/** 시시포스 (S, 1.6.0): 철괴 우클릭 = 바라보는 방향으로 큰 바위를 굴림 (최대 20칸), 부딪힌 적 모두 피해 8 + 옆으로 밀려남. 벽에 닿으면 사라짐 */
public class Sisyphus extends Ability {
    static final double LEN = 20, STEP = 0.6;

    public Sisyphus() {
        super("sisyphus", "시시포스", Grade.S, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 30, 0,
                "바라보는 방향으로 큰 바위를 굴림 (최대 20칸)\n- 부딪힌 적 모두 피해 8 + 옆으로 밀려남\n- 벽에 닿으면 사라짐",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Vector d = p.getEyeLocation().getDirection().setY(0);
        if (d.lengthSquared() < 0.01) d = new Vector(0, 0, 1);
        Vector dir = d.normalize();
        Location at = p.getLocation().add(dir.clone().multiply(1.5));
        BlockDisplay rock = p.getWorld().spawn(at, BlockDisplay.class, b -> {
            b.setBlock(Material.COBBLESTONE.createBlockData());
            b.setTransformation(new Transformation(new Vector3f(-0.9f, 0, -0.9f), new AxisAngle4f(), new Vector3f(1.8f, 1.8f, 1.8f), new AxisAngle4f()));
            b.setTeleportDuration(1);
            b.setPersistent(false);
        });
        track(p, rock);
        Set<LivingEntity> done = new HashSet<>();
        p.getWorld().playSound(at, Sound.BLOCK_GRINDSTONE_USE, 1.5f, 0.5f);
        org.bukkit.Bukkit.getScheduler().runTaskLater(plugin(), () -> { if (rock.isValid()) rock.remove(); }, 60L);
        repeat(p, 1, (int) (LEN / STEP) + 1, i -> {
            if (!rock.isValid()) return false;
            Location next = rock.getLocation().add(dir.clone().multiply(STEP));
            if (!next.clone().add(0, 0.5, 0).getBlock().isPassable() || !next.clone().add(0, 1.4, 0).getBlock().isPassable() || i * STEP >= LEN) {
                rock.getWorld().spawnParticle(Particle.BLOCK, rock.getLocation().add(0, 0.9, 0), 30, 0.6, 0.6, 0.6, Material.COBBLESTONE.createBlockData());
                rock.remove();
                return false;
            }
            if (next.getBlock().getRelative(0, -1, 0).isPassable()) next.add(0, -0.4, 0); // 내리막
            rock.teleport(next);
            for (LivingEntity t : enemies(p, next.clone().add(0, 0.9, 0), 1.6)) {
                if (!done.add(t) || !hurt(p, t, 8)) continue;
                Vector side = new Vector(-dir.getZ(), 0, dir.getX());
                if (side.dot(t.getLocation().toVector().subtract(next.toVector())) < 0) side.multiply(-1);
                shove(p, t, side.multiply(1.3).setY(0.4));
            }
            return true;
        });
        return true;
    }
}
