package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Statistic;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerStatisticIncrementEvent;
import org.bukkit.util.Vector;

/** 강시 (B, 1.6.0): 점프할 때마다 앞으로 멀리 뜀 (약 4칸), 대신 걷는 속도 10% 감소, 밤에 근접 피해 +1 */
public class Jiangshi extends Ability {
    private static boolean listening;

    public Jiangshi() {
        super("jiangshi", "강시", Grade.B, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "점프할 때마다 앞으로 멀리 뜀 (약 4칸)\n- 대신 걷는 속도 10% 감소\n- 밤에 근접 피해 +1", SAME);
    }

    @Override
    public void onGain(Player p) {
        Attrs.add(p, Attribute.GENERIC_MOVEMENT_SPEED, "jiangshi_slow", -0.1, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
        if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Hop(), plugin()); }
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { if (night(p.getWorld().getTime())) e.setDamage(e.getDamage() + 1); }

    @Override
    public void reset(Player p) { Attrs.remove(p, Attribute.GENERIC_MOVEMENT_SPEED, "jiangshi_slow"); }

    final class Hop implements Listener {
        @EventHandler(ignoreCancelled = true)
        public void onJump(PlayerStatisticIncrementEvent e) {
            if (e.getStatistic() != Statistic.JUMP) return;
            Player p = e.getPlayer();
            if (!plugin().abilities().has(p, Jiangshi.this) || !plugin().game().canUseAbility(p) || Fx.held(p)) return;
            Bukkit.getScheduler().runTask(plugin(), () -> {
                Vector d = p.getLocation().getDirection().setY(0);
                if (d.lengthSquared() < 0.01) return;
                p.setVelocity(d.normalize().multiply(0.75).setY(Math.max(p.getVelocity().getY(), 0.42)));
            });
        }
    }
}
