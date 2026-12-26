package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 소환술사 (S, 1.3.0): 마지막으로 설치한 표지판에 적은 이름의 플레이어를 그 표지판으로 */
public class Summoner extends Ability {
    private final Map<UUID, Location> lastSign = new HashMap<>();
    private static boolean listening;

    public Summoner() {
        super("summoner", "소환술사", Grade.S, Kind.ACTIVE, Effect.INSTANT, Trigger.LEFT_CLICK, 90, 0,
                "표지판에 이름을 적은 플레이어를 표지판으로 불러옴\n- 내가 마지막으로 설치한 표지판 기준\n- 아군도 가능, 나·탈락한 사람은 안 됨\n- 무적인 사람은 불러올 수 없음", null);
    }

    /** 1.3.0: 표지판 1개 (이미 참나무 표지판이 있으면 안 줌) */
    @Override
    public java.util.List<org.bukkit.inventory.ItemStack> giveItems() { return new java.util.ArrayList<>(java.util.List.of(new org.bukkit.inventory.ItemStack(org.bukkit.Material.OAK_SIGN, 1))); }

    @Override
    public String usage() { return "표지판, 철괴 좌클릭"; }

    @Override
    public void onGain(Player p) {
        if (!listening) { Bukkit.getPluginManager().registerEvents(new Watch(), plugin()); listening = true; }
    }

    /** 이 능력을 가진 사람이 설치한 표지판 기억 */
    private final class Watch implements Listener {
        @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
        public void on(BlockPlaceEvent e) {
            if (!(e.getBlockPlaced().getState() instanceof Sign) || !plugin().abilities().has(e.getPlayer(), Summoner.this)) return;
            lastSign.put(e.getPlayer().getUniqueId(), e.getBlockPlaced().getLocation());
        }
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Location at = lastSign.get(p.getUniqueId());
        Block b = at == null || at.getWorld() == null ? null : at.getBlock();
        if (b == null || !(b.getState() instanceof Sign sign)) return fail(p, "먼저 표지판을 설치하고 이름을 적으세요.");
        Player q = null;
        boolean wrote = false;
        for (Side side : Side.values()) for (String line : sign.getSide(side).getLines()) {
            String n = ChatColor.stripColor(line).trim();
            if (n.isEmpty() || q != null) continue;
            wrote = true;
            Player c = Bukkit.getPlayerExact(n);
            if (c == null) for (Player o : Bukkit.getOnlinePlayers()) if (o.getName().equalsIgnoreCase(n)) c = o;
            if (c != null && c != p && plugin().game().isAlive(c) && !c.isDead() && c.getGameMode() != GameMode.SPECTATOR) q = c;
        }
        if (q == null) return fail(p, wrote ? "표지판에 적은 이름의 살아 있는 참가자가 없어요." : "표지판에 플레이어 이름을 적으세요.");
        if (plugin().game().invincible(q)) return fail(p, q.getName() + "님은 지금 무적이라 불러올 수 없어요.");
        Location to = Fx.free(b.getLocation().add(0.5, 0, 0.5)); // 1.6.2: 표지판 칸이 막혀 있으면 가까운 빈자리로
        to.setYaw(q.getLocation().getYaw()); to.setPitch(q.getLocation().getPitch());
        q.getWorld().spawnParticle(Particle.PORTAL, q.getLocation().add(0, 1, 0), 40, 0.3, 0.6, 0.3, 0.3);
        if (!q.teleport(to)) return fail(p, q.getName() + "님을 지금은 불러올 수 없어요."); // 1.3.1: 이동이 막히면 쿨타임 안 돎
        q.setFallDistance(0);
        to.getWorld().spawnParticle(Particle.REVERSE_PORTAL, to.clone().add(0, 1, 0), 40, 0.3, 0.6, 0.3, 0.1);
        to.getWorld().playSound(to, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.8f);
        kr.yellowbear.yellowability.Msg.send(q, "§d" + p.getName() + "§f님의 소환술로 표지판 앞으로 끌려왔어요.");
        kr.yellowbear.yellowability.Msg.send(p, "§a" + q.getName() + "§f님을 표지판으로 불러왔어요.");
        return true;
    }

    @Override
    public void reset(Player p) { lastSign.remove(p.getUniqueId()); }
}
