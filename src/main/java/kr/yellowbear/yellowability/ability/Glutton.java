package kr.yellowbear.yellowability.ability;

import org.bukkit.entity.Player;
import org.bukkit.event.entity.FoodLevelChangeEvent;

/** 대식가 (F): 배고프지 않음 */
public class Glutton extends Ability {
    public Glutton() {
        super("glutton", "대식가", Grade.F, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "배고픔이 줄지 않음. 음식을 먹으면 체력 2 회복 (스테이크 64개 지급)", SAME);
    }

    /** 시작할 때·/ya give 때 스테이크 64개 (있으면 모자란 만큼만) */
    @Override
    public java.util.List<org.bukkit.inventory.ItemStack> giveItems() { return new java.util.ArrayList<>(java.util.List.of(new org.bukkit.inventory.ItemStack(org.bukkit.Material.COOKED_BEEF, 64))); }

    @Override
    public void onHunger(Player p, FoodLevelChangeEvent e) { if (e.getFoodLevel() < p.getFoodLevel()) e.setCancelled(true); }

    /** 배고픔이 가득 차면 음식을 못 먹으므로 한 칸 비워 둠 */
    @Override
    public void onSecond(Player p, long sec) { if (p.getFoodLevel() >= 20) p.setFoodLevel(19); }

    @Override
    public void onEat(Player p) { heal(p, 2); }
}
