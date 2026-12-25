package kr.yellowbear.yellowability.ability;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.Map;
import java.util.Random;

/** 광부 (A): 빨리 캐고 가끔 철괴를 얻음 */
public class Miner extends Ability {
    public Miner() {
        super("miner", "광부", Grade.A, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "성급함 II 상시, 곡괭이로 이득을 봄\n- 곡괭이로 플레이어 타격 시 추가 피해 5\n- 곡괭이로 캐면 10%: 금괴·철괴 중 1개\n- 곡괭이로 캐면 0.1%: 다이아몬드 1개", SAME);
    }

    private static boolean pick(Material m) { return m.name().endsWith("_PICKAXE"); }

    @Override
    public boolean usesItem(Material m) { return pick(m); }

    @Override
    public String itemName() { return "곡괭이"; }

    /** 곡괭이가 없으면 철 곡괭이 1개 (기본 무장에 있으면 안 줌) */
    @Override
    public java.util.List<org.bukkit.inventory.ItemStack> giveItems() { return new java.util.ArrayList<>(java.util.List.of(new org.bukkit.inventory.ItemStack(Material.IRON_PICKAXE, 1))); }

    /** 곡괭이로 직접 때린 근접 타격만 */
    @Override
    public void onAttack(Player p, org.bukkit.event.entity.EntityDamageByEntityEvent e) {
        if (e.getEntity() instanceof Player && pick(p.getInventory().getItemInMainHand().getType())) e.setDamage(e.getDamage() + 5); // 1.0.1: 8 → 5
    }

    private final Random rnd = new Random();

    @Override
    public Map<PotionEffectType, Integer> constant() { return Map.of(PotionEffectType.HASTE, 2); }

    @Override
    public void onMine(Player p, Block b) {
        if (!b.getType().isSolid() || !pick(p.getInventory().getItemInMainHand().getType())) return;
        var at = b.getLocation().add(0.5, 0.5, 0.5);
        if (rnd.nextInt(1000) == 0) b.getWorld().dropItemNaturally(at, new org.bukkit.inventory.ItemStack(Material.DIAMOND)); // 0.1%
        if (rnd.nextInt(10) == 0) b.getWorld().dropItemNaturally(at, new org.bukkit.inventory.ItemStack(rnd.nextBoolean() ? Material.GOLD_INGOT : Material.IRON_INGOT)); // 따로 10%
    }
}
