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

/** 길잡이 (F): 적의 방향 알림 */
public class Tracker extends Ability {
    public Tracker() {
        super("pathfinder", "길잡이", Grade.F, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "가장 가까운 적의 방향·거리를 알려 줌\n- 100칸 안의 적만, 화면 아래에 1초마다 표시", SAME);
    }

    private static final String[] ARROW = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    @Override
    public void onSecond(Player p, long sec) {
        LivingEntity near = null;
        double best = 100;
        for (Player q : p.getWorld().getPlayers()) {
            double d = q.getLocation().distance(p.getLocation());
            if (q != p && d <= best && hostile(p, q)) { best = d; near = q; }
        }
        if (near == null) return;
        Vector v = near.getLocation().toVector().subtract(p.getLocation().toVector());
        double turn = Math.toDegrees(Math.atan2(-v.getX(), v.getZ())) - p.getLocation().getYaw();
        kr.yellowbear.yellowability.Msg.bar(p, "§e가장 가까운 적 §f" + ARROW[Math.floorMod((int) Math.round(turn / 45), 8)] + " " + (int) best + "칸");
    }
}
