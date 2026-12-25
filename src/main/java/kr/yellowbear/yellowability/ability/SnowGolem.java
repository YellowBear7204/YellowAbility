package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 눈 골렘 (B, 1.5.0 새로 만듦): 철괴 우클릭 = 3초 동안 바라보는 곳에 눈덩이를 퍼부음 (1초에 5발, 모두 15발).
 * 내 눈덩이는 적에게 피해 1, 같은 적을 5초 안에 5번 맞히면 구속 II 3초 (그러면 다시 셈).
 * 패시브: 걸어간 자리에 눈이 깔림(경기 후 복원), 눈 위에서 신속 I, 5초마다 눈덩이 1개 (최대 64개), 물에 닿아 있으면 1초마다 피해 1. 눈덩이 64
 */
public class SnowGolem extends Ability {
    static final int SEC = 3, PER_SEC = 5, STACK = 64, HITS = 5;
    static final double HIT = 1;
    static final long WINDOW = 5000;
    private static boolean listening;
    /** 맞힌 사람 → (맞은 적 → 맞힌 때들) */
    private final Map<UUID, Map<UUID, List<Long>>> hits = new HashMap<>();
    private final Map<UUID, Long> lastBall = new HashMap<>();

    public SnowGolem() {
        super("snowgolem", "눈 골렘", Grade.B, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 45, SEC,
                "철괴 우클릭: 바라보는 곳에 눈덩이를 퍼부음 (" + SEC + "초 동안)\n- 1초에 5발씩 모두 15발이 나감\n눈덩이: 적에게 맞으면 피해 1\n- 같은 적을 5초 안에 5번 맞히면 구속 II 3초\n- 구속이 걸리면 맞힌 횟수는 처음부터 다시 셈",
                "걸어간 자리에 눈이 깔리고, 눈 위에서 신속 I\n- 5초마다 눈덩이 1개를 얻음 (최대 64개까지)\n- 물에 닿아 있으면 1초마다 피해 1");
    }

    @Override public String usage() { return "철괴 우클릭, 눈덩이"; }

    /** 눈덩이 64개 (64개씩 쌓이게) */
    @Override
    public List<ItemStack> giveItems() { return new ArrayList<>(List.of(ball(STACK))); }

    private static ItemStack ball(int n) {
        ItemStack it = new ItemStack(Material.SNOWBALL, n);
        var m = it.getItemMeta();
        m.setMaxStackSize(STACK); // 보통 눈덩이는 16개씩이라 64개씩 쌓이게
        it.setItemMeta(m);
        return it;
    }

    @Override
    public String passiveLine() { return passive + "\n- (" + giveText() + ")"; }

    @Override
    public void onGain(Player p) {
        if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Guard(), plugin()); }
        tick(2, this::trail);
        tick(20, q -> { waterHurt(q); refill(q); });
    }

    /** 발밑에 눈 + 눈 위면 신속 I */
    private void trail(Player p) {
        Block feet = p.getLocation().getBlock();
        if (p.isOnGround() && feet.getType().isAir() && feet.getRelative(BlockFace.DOWN).getType().isOccluding() && p.getWorld().getWorldBorder().isInside(feet.getLocation())) {
            plugin().restore().record(feet);
            feet.setType(Material.SNOW, false);
        }
        Material on = feet.getType(), under = feet.getRelative(BlockFace.DOWN).getType();
        if (on == Material.SNOW || under == Material.SNOW_BLOCK || under == Material.SNOW || on == Material.POWDER_SNOW) buff(p, PotionEffectType.SPEED, 0.6, 1);
    }

    /** 5초마다 눈덩이 1개 (모두 합쳐 64개까지) */
    private void refill(Player p) {
        long now = System.currentTimeMillis();
        Long last = lastBall.get(p.getUniqueId());
        if (last == null) { lastBall.put(p.getUniqueId(), now); return; }
        if (now - last < 5000 - 100) return;
        lastBall.put(p.getUniqueId(), now);
        int have = 0;
        for (ItemStack x : p.getInventory().getContents()) if (x != null && x.getType() == Material.SNOWBALL) have += x.getAmount();
        if (have >= STACK) return;
        for (int i = 0; i < p.getInventory().getSize(); i++) { // 있는 묶음에 더함 (없으면 빈칸)
            ItemStack x = p.getInventory().getItem(i);
            if (x != null && x.getType() == Material.SNOWBALL && x.getAmount() < STACK) { x.setAmount(x.getAmount() + 1); return; }
        }
        int empty = p.getInventory().firstEmpty();
        if (empty >= 0) p.getInventory().setItem(empty, ball(1));
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        activate(p, SEC);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_SNOW_GOLEM_AMBIENT, 1.2f, 1f);
        repeat(p, 20 / PER_SEC, SEC * PER_SEC, i -> {
            Vector dir = p.getEyeLocation().getDirection();
            Vector spread = new Vector((Math.random() - 0.5) * 0.08, (Math.random() - 0.5) * 0.08, (Math.random() - 0.5) * 0.08);
            p.launchProjectile(Snowball.class, dir.add(spread).multiply(1.6));
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_SNOW_GOLEM_SHOOT, 0.8f, 1f);
            return true;
        });
        return true;
    }

    final class Guard implements Listener {
        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onHit(EntityDamageByEntityEvent e) {
            if (!(e.getDamager() instanceof Snowball s) || !(s.getShooter() instanceof Player p) || !plugin().abilities().has(p, SnowGolem.this)) return;
            if (!(e.getEntity() instanceof LivingEntity t) || !hostile(p, t)) return;
            e.setDamage(HIT);
            long now = System.currentTimeMillis();
            List<Long> l = hits.computeIfAbsent(p.getUniqueId(), k -> new HashMap<>()).computeIfAbsent(t.getUniqueId(), k -> new ArrayList<>());
            l.removeIf(x -> now - x > WINDOW);
            l.add(now);
            if (l.size() >= HITS) {
                l.clear();
                Bukkit.getScheduler().runTask(plugin(), () -> { if (t.isValid() && !t.isDead()) { effect(t, PotionEffectType.SLOWNESS, 3, 2); t.getWorld().playSound(t.getLocation(), Sound.BLOCK_POWDER_SNOW_STEP, 1.2f, 0.8f); } });
            }
        }
    }

    @Override
    public void reset(Player p) { hits.remove(p.getUniqueId()); lastBall.remove(p.getUniqueId()); deactivate(p); }
}
