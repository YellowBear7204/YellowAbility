package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.*;

/** 바나나 껍질 (B, 1.6.0): 철괴 우클릭 = 발밑에 바나나 껍질 (최대 3개, 60초). 밟은 적: 무작위 방향으로 미끄러짐 + 1초 이동 불가 */
public class Banana extends Ability {
    record Peel(ItemDisplay look, long until) {}
    private final Map<UUID, Deque<Peel>> peels = new HashMap<>();

    public Banana() {
        super("banana", "바나나 껍질", Grade.B, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 12, 60,
                "발밑에 바나나 껍질을 놓음 (최대 3개, 60초 동안)\n- 밟은 적: 무작위 방향으로 미끄러짐 + 1초 이동 불가",
                null);
    }

    @Override
    public void onGain(Player p) {
        tick(2, q -> {
            Deque<Peel> d = peels.get(q.getUniqueId());
            if (d == null) return;
            long now = System.currentTimeMillis();
            for (Iterator<Peel> it = d.iterator(); it.hasNext(); ) {
                Peel pe = it.next();
                if (!pe.look().isValid() || pe.until() < now) { pe.look().remove(); it.remove(); continue; }
                Location at = pe.look().getLocation();
                for (LivingEntity t : enemies(q, at, 0.9)) {
                    if (Math.abs(t.getLocation().getY() - at.getY()) > 0.8 || !t.isOnGround()) continue;
                    double a = Math.random() * Math.PI * 2;
                    shove(q, t, new Vector(Math.cos(a) * 1.1, 0.25, Math.sin(a) * 1.1));
                    org.bukkit.Bukkit.getScheduler().runTaskLater(plugin(), () -> Fx.root(t, 1), 6L);
                    t.getWorld().playSound(at, Sound.BLOCK_SLIME_BLOCK_STEP, 1.5f, 1.6f);
                    pe.look().remove(); it.remove();
                    break;
                }
            }
        });
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Deque<Peel> d = peels.computeIfAbsent(p.getUniqueId(), k -> new ArrayDeque<>());
        if (d.size() >= 3) d.pollFirst().look().remove();
        Location at = p.getLocation().clone();
        at.setPitch(0);
        ItemDisplay look = at.getWorld().spawn(at.add(0, 0.05, 0), ItemDisplay.class, x -> {
            x.setItemStack(new ItemStack(Material.YELLOW_DYE));
            x.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f((float) Math.toRadians(90), 1, 0, 0), new Vector3f(0.6f, 0.6f, 0.6f), new AxisAngle4f()));
            x.setPersistent(false);
        });
        track(p, look);
        d.addLast(new Peel(look, System.currentTimeMillis() + 60_000));
        p.playSound(p.getLocation(), Sound.BLOCK_HONEY_BLOCK_PLACE, 1f, 1.4f);
        return true;
    }

    @Override
    public void reset(Player p) { Deque<Peel> d = peels.remove(p.getUniqueId()); if (d != null) for (Peel pe : d) pe.look().remove(); }
}
