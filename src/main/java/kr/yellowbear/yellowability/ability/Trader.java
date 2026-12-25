package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Merchant;
import org.bukkit.inventory.MerchantRecipe;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * 주민 (S, 1.4.0): 철괴 우클릭 = 내 자리에 주민 5마리 (무기·도구·방어구 1마리씩 + 나머지 2마리는 셋 중 무작위).
 * 주민마다 교환창 1~4개. 재질은 교환창마다(금 45%·철 40%·다이아 10%·네더라이트 5%), 인챈트 10%는 주민마다(걸리면 모든 교환창이 인챈트, 값 1.5배 올림).
 * 쓴 사람만 거래, 주민은 움직이지 않고 피해를 안 받음. 다시 쓰거나 능력이 바뀌거나 게임이 끝나면 사라짐.
 * 에메랄드 32개 기본 지급 + 쓸 때마다 16개
 */
public class Trader extends Ability {
    static final int COUNT = 5, BASE_EMERALDS = 32, EMERALDS = 16, MIN_TRADES = 1, MAX_TRADES = 4; // 1.4.0: 교환창 1~4개
    /** 재질 확률 (%): 금, 철, 다이아, 네더라이트 */
    static final int[] MAT_CHANCE = {45, 40, 10, 5};
    static final String[] MAT = {"GOLDEN", "IRON", "DIAMOND", "NETHERITE"};
    static final String[] MAT_KO = {"금", "철", "다이아", "네더라이트"};
    /** 값 범위 (에메랄드, 양 끝 포함): 금 2~8, 철 6~20, 다이아 12~30, 네더라이트 25~35. 활은 재질이 없어 철 값 */
    static final int[][] PRICE = {{2, 8}, {6, 20}, {12, 30}, {25, 35}};
    static final int BOW_PRICE_MAT = 1;
    static final int ENCHANT_CHANCE = 10, ENCHANT_LEVEL = 2;
    static final double ENCHANT_PRICE = 1.5;
    /** 종류: 0 무기(검·활), 1 도구(삽·곡괭이·도끼), 2 방어구(투구·흉갑·레깅스·부츠) */
    static final String[][] PARTS = {{"SWORD", "BOW"}, {"SHOVEL", "PICKAXE", "AXE"}, {"HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS"}};
    static final String[] KIND_KO = {"무기", "도구", "방어구"};
    static final String TAG = "ya_trader";

    private static final Random RNG = new Random();
    private static boolean listening;
    /** 주민 UUID → 거래 목록·주인 */
    private final Map<UUID, Shop> shops = new HashMap<>();
    private record Shop(UUID owner, String title, List<MerchantRecipe> recipes) {}

    public Trader() {
        super("villager", "주민", Grade.S, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 60, 0,
                "능력 사용 시 자신의 위치에 주민 5마리를 소환\n- 에메랄드로 무기, 도구, 방어구를 교환할 수 있음\n- 10% 확률로 인챈트 된 무기, 도구, 방어구를\n  교환할 수 있는 주민이 나올 수도 있음\n- 무기, 도구, 방어구 종류는 금(45%),\n  철(40%), 다이아(10%), 네더라이트(5%)", null);
    }

    /** 에메랄드 32개 (기본 지급) */
    @Override
    public List<ItemStack> giveItems() { return new ArrayList<>(List.of(new ItemStack(Material.EMERALD, BASE_EMERALDS))); }

    @Override
    public void onGain(Player p) { listen(); }

    private void listen() { if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Guard(), plugin()); } }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        listen();
        reset(p); // 전에 부른 주민은 사라짐
        Location at = p.getLocation();
        List<Integer> kinds = new ArrayList<>(List.of(0, 1, 2));
        while (kinds.size() < COUNT) kinds.add(RNG.nextInt(3));
        java.util.Collections.shuffle(kinds, RNG);
        for (int k = 0; k < COUNT; k++) {
            double a = Math.PI * 2 * k / COUNT;
            Location l = at.clone().add(Math.cos(a) * 2, 0, Math.sin(a) * 2);
            l.setYaw((float) Math.toDegrees(Math.atan2(at.getX() - l.getX(), l.getZ() - at.getZ())));
            int kind = kinds.get(k);
            boolean ench = RNG.nextInt(100) < ENCHANT_CHANCE;
            List<MerchantRecipe> list = trades(kind, ench);
            Villager v = track(p, p.getWorld().spawn(l, Villager.class, x -> {
                x.setPersistent(false);
                x.setAI(false); // 스스로 움직이지 않음
                x.setInvulnerable(true);
                x.setAdult();
                x.setProfession(kind == 0 ? Villager.Profession.WEAPONSMITH : kind == 1 ? Villager.Profession.TOOLSMITH : Villager.Profession.ARMORER);
                x.setVillagerLevel(5);
                x.addScoreboardTag(TAG);
                x.setCustomName("§a" + (ench ? "§d인챈트 " : "") + KIND_KO[kind] + " 상인 §7(" + p.getName() + ")");
                x.setCustomNameVisible(true);
            }));
            shops.put(v.getUniqueId(), new Shop(p.getUniqueId(), v.getCustomName(), list));
        }
        for (ItemStack rest : p.getInventory().addItem(new ItemStack(Material.EMERALD, EMERALDS)).values()) p.getWorld().dropItem(p.getLocation(), rest);
        p.getWorld().playSound(at, Sound.ENTITY_VILLAGER_CELEBRATE, 1.2f, 1f);
        p.getWorld().playSound(at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.2f);
        p.sendMessage("§a에메랄드 " + EMERALDS + "개를 받았어요. 주민을 우클릭해 거래하세요.");
        return true;
    }

    /** 교환창 1~4개. 한 주민 안에 완전히 같은 물건은 겹치지 않음 */
    static List<MerchantRecipe> trades(int kind, boolean ench) {
        List<MerchantRecipe> list = new ArrayList<>();
        for (int[] t : roll(kind, RNG)) {
            Material m = item(kind, t[0], t[1]);
            ItemStack out = new ItemStack(m);
            if (ench) enchant(out, kind, PARTS[kind][t[0]]);
            int mat = t[1], price = PRICE[mat][0] + RNG.nextInt(PRICE[mat][1] - PRICE[mat][0] + 1);
            if (ench) price = (int) Math.ceil(price * ENCHANT_PRICE);
            MerchantRecipe r = new MerchantRecipe(out, 0, Integer.MAX_VALUE, false, 0, 0f);
            r.addIngredient(new ItemStack(Material.EMERALD, price));
            list.add(r);
        }
        return list;
    }

    static Material item(int kind, int part, int mat) {
        String p = PARTS[kind][part];
        return p.equals("BOW") ? Material.BOW : Material.matchMaterial(MAT[mat] + "_" + p);
    }

    /**
     * 교환창마다 {물건 칸, 재질}. 재질은 교환창마다 한 번 뽑고 그대로 두고(비율 유지), 겹치면 그 재질 안에서 물건 종류만 다시 뽑음.
     * 그 재질로 남은 물건이 없거나(예: 무기 상인이 금 검을 이미 팖) 활이 또 뽑히면 그 교환창은 건너뜀 (재질 비율을 지키려고, 첫 교환창은 늘 생김). 활은 재질 뽑기와 따로이고 값은 철 값
     */
    static List<int[]> roll(int kind, Random rng) {
        int n = MIN_TRADES + rng.nextInt(MAX_TRADES - MIN_TRADES + 1);
        List<int[]> out = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int slot = 0; slot < n; slot++) {
            // 활은 재질이 없어 재질 뽑기와 따로: 무기 상인이면 물건 종류(검·활) 중 활이 뽑힐 때만
            int bowAt = java.util.Arrays.asList(PARTS[kind]).indexOf("BOW");
            if (bowAt >= 0 && rng.nextInt(PARTS[kind].length) == bowAt) {
                if (seen.add("BOW")) out.add(new int[]{bowAt, BOW_PRICE_MAT, 1});
                continue;
            }
            int mat = pick(rng);
            List<Integer> free = new ArrayList<>();
            for (int i = 0; i < PARTS[kind].length; i++) if (i != bowAt && !seen.contains(PARTS[kind][i] + mat)) free.add(i);
            if (free.isEmpty()) continue; // 그 재질로 남은 물건이 없으면 건너뜀 (재질 비율 유지)
            int part = free.get(rng.nextInt(free.size()));
            seen.add(PARTS[kind][part] + mat);
            out.add(new int[]{part, mat, 0});
        }
        return out;
    }

    private static int pick(Random rng) {
        int r = rng.nextInt(100), s = 0;
        for (int i = 0; i < MAT_CHANCE.length; i++) { s += MAT_CHANCE[i]; if (r < s) return i; }
        return 0;
    }

    private static void enchant(ItemStack it, int kind, String part) {
        if (part.equals("BOW")) it.addUnsafeEnchantment(Enchantment.POWER, ENCHANT_LEVEL);
        else if (kind == 0) it.addUnsafeEnchantment(Enchantment.SHARPNESS, ENCHANT_LEVEL);
        else if (kind == 1) it.addUnsafeEnchantment(Enchantment.EFFICIENCY, ENCHANT_LEVEL);
        else it.addUnsafeEnchantment(Enchantment.PROTECTION, ENCHANT_LEVEL);
        it.addUnsafeEnchantment(Enchantment.UNBREAKING, ENCHANT_LEVEL);
    }

    /** 이 능력자가 부른 주민 정리 (cleanup 이 엔티티를 지우고, 여기서는 거래 목록만) */
    @Override
    public void reset(Player p) {
        UUID u = p.getUniqueId();
        shops.entrySet().removeIf(e -> {
            if (!e.getValue().owner().equals(u)) return false;
            Entity x = Bukkit.getEntity(e.getKey());
            if (x != null) x.remove();
            return true;
        });
    }

    final class Guard implements Listener {
        /** 쓴 사람만 거래. 다른 사람은 막음 */
        @EventHandler(priority = EventPriority.HIGHEST)
        public void onClick(PlayerInteractEntityEvent e) {
            if (!e.getRightClicked().getScoreboardTags().contains(TAG)) return;
            e.setCancelled(true);
            Shop s = shops.get(e.getRightClicked().getUniqueId());
            Player p = e.getPlayer();
            if (s == null) return;
            if (!s.owner().equals(p.getUniqueId())) { p.sendMessage("§c이 주민은 부른 사람만 거래할 수 있어요."); return; }
            Merchant m = Bukkit.createMerchant(s.title());
            m.setRecipes(new ArrayList<>(s.recipes()));
            p.openMerchant(m, true);
        }

        @EventHandler(priority = EventPriority.LOWEST)
        public void onHurt(EntityDamageEvent e) { if (e.getEntity().getScoreboardTags().contains(TAG)) e.setCancelled(true); }
    }
}
