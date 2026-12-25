package kr.yellowbear.yellowability.ability;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 피글린 (A, 1.5.0): 금괴 우클릭 = 금괴 1개를 내고 무작위 물건 (화살 16 30%, 엔더 진주 25%, 황금 사과 20%, 화염 저항 물약 15%, 힘의 물약 10%).
 * 쓰려면 금괴가 2개 이상 있어야 함 (든 금괴 1개는 남김). 패시브: 금 검·금 도끼 근접 피해 +3, 금 갑옷 1개마다 받는 피해 3% 감소. 금 검 1
 */
public class Piglin extends Ability {
    static final double GOLD_HIT = 3, PER_ARMOR = 0.03;
    private final Random rnd = new Random();

    public Piglin() {
        super("piglin", "피글린", Grade.A, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 20, Material.GOLD_INGOT,
                "금괴 1개를 내고 무작위 물건을 받음\n- 30% 화살 16개, 25% 엔더 진주 1개\n- 20% 황금 사과 1개, 15% 화염 저항 물약 1개\n- 10% 힘의 물약 1개",
                "금 검·금 도끼로 때리면 근접 피해 +3\n- 입은 금 갑옷 1개마다 받는 피해 3% 감소");
    }

    @Override
    public List<ItemStack> giveItems() { return new ArrayList<>(List.of(new ItemStack(Material.GOLDEN_SWORD, 1))); }

    @Override
    public String passiveLine() { return passive + "\n- (" + giveText() + ")"; }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        if (!p.getInventory().containsAtLeast(new ItemStack(Material.GOLD_INGOT), 2)) return fail(p, "금괴가 2개 이상 있어야 해요 (1개는 남겨 둠)");
        p.getInventory().removeItem(new ItemStack(Material.GOLD_INGOT, 1));
        int r = rnd.nextInt(100);
        ItemStack got;
        if (r < 30) got = new ItemStack(Material.ARROW, 16);
        else if (r < 55) got = new ItemStack(Material.ENDER_PEARL, 1);
        else if (r < 75) got = new ItemStack(Material.GOLDEN_APPLE, 1);
        else got = potion(r < 90 ? PotionType.FIRE_RESISTANCE : PotionType.STRENGTH);
        for (ItemStack left : p.getInventory().addItem(got).values()) p.getWorld().dropItem(p.getLocation(), left);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PIGLIN_ADMIRING_ITEM, 1f, 1f);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PIGLIN_CELEBRATE, 0.8f, 1f);
        p.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, p.getLocation().add(0, 1.2, 0), 10, 0.4, 0.4, 0.4, 0);
        p.sendMessage("§6피글린 교환: §f" + name(got));
        return true;
    }

    private static ItemStack potion(PotionType t) {
        ItemStack it = new ItemStack(Material.POTION);
        PotionMeta m = (PotionMeta) it.getItemMeta();
        m.setBasePotionType(t);
        it.setItemMeta(m);
        return it;
    }

    private static String name(ItemStack it) {
        return switch (it.getType()) {
            case ARROW -> "화살 16개";
            case ENDER_PEARL -> "엔더 진주 1개";
            case GOLDEN_APPLE -> "황금 사과 1개";
            default -> ((PotionMeta) it.getItemMeta()).getBasePotionType() == PotionType.STRENGTH ? "힘의 물약 1개" : "화염 저항 물약 1개";
        };
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        if (!melee(e)) return;
        Material m = p.getInventory().getItemInMainHand().getType();
        if (m == Material.GOLDEN_SWORD || m == Material.GOLDEN_AXE) e.setDamage(e.getDamage() + GOLD_HIT);
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        int n = 0;
        for (ItemStack a : p.getInventory().getArmorContents()) if (a != null && a.getType().name().startsWith("GOLDEN_")) n++;
        if (n > 0) e.setDamage(e.getDamage() * (1 - PER_ARMOR * n));
    }
}
