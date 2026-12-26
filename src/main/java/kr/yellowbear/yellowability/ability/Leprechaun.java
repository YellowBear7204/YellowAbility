package kr.yellowbear.yellowability.ability;

import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;

import java.util.concurrent.ThreadLocalRandom;

/** 레프러콘 (B, 1.6.0): 철괴 우클릭 = 금화(금 조각) 9개를 황금 사과 1개로. 패시브: 플레이어를 때릴 때마다 15% 확률로 금화 1개 */
public class Leprechaun extends Ability {
    public Leprechaun() {
        super("leprechaun", "레프러콘", Grade.B, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 5, 0,
                "금화 9개를 황금 사과 1개로 바꿈\n- 금화가 모자라면 쓸 수 없음",
                "플레이어를 때릴 때마다 15% 확률로 금화(금 조각) 1개");
    }

    static void give(Player p, ItemStack it) { for (ItemStack left : p.getInventory().addItem(it).values()) p.getWorld().dropItem(p.getLocation(), left); }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        if (!p.getInventory().containsAtLeast(new ItemStack(Material.GOLD_NUGGET), 9)) return fail(p, "금화가 9개 있어야 해요");
        p.getInventory().removeItem(new ItemStack(Material.GOLD_NUGGET, 9));
        give(p, new ItemStack(Material.GOLDEN_APPLE));
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.6f);
        return true;
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player) || ThreadLocalRandom.current().nextDouble() >= 0.15) return;
        give(p, new ItemStack(Material.GOLD_NUGGET));
        p.playSound(p.getLocation(), Sound.BLOCK_CHAIN_STEP, 1f, 2f);
    }
}
