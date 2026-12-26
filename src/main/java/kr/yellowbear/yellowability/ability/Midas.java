package kr.yellowbear.yellowability.ability;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;

/** 미다스 (SS, 1.6.0): 철괴 우클릭 = 바라보는 적(12칸)을 3초 동안 황금 동상으로 (꼼짝 못 하지만 피해도 안 받음). 패시브: 플레이어를 처치하면 황금 사과 1개 */
public class Midas extends Ability {
    static final int RANGE = 12, SEC = 3;

    public Midas() {
        super("midas", "미다스", Grade.SS, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 50, SEC,
                "바라보는 적을 황금 동상으로 만듦 (최대 " + RANGE + "칸, 3초 동안)\n- 대상: 꼼짝 못 하지만 그동안 피해도 받지 않음",
                "플레이어를 처치하면 황금 사과 1개");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, RANGE);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        double sec = Fx.hold(t, SEC, true);
        p.getWorld().playSound(t.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_PLACE, 1.5f, 0.6f);
        repeat(p, 5, (int) Math.ceil(sec * 4), i -> { if (!Fx.held(t)) return false; t.getWorld().spawnParticle(Particle.BLOCK, t.getLocation().add(0, 1, 0), 10, 0.3, 0.6, 0.3, Material.GOLD_BLOCK.createBlockData()); return true; });
        return true;
    }

    @Override
    public void onKill(Player p, Player victim) {
        var left = p.getInventory().addItem(new ItemStack(Material.GOLDEN_APPLE));
        for (ItemStack it : left.values()) p.getWorld().dropItemNaturally(p.getLocation(), it);
    }
}
