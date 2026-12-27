package kr.yellowbear.yellowability.ability;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

/** 사신 (L) 1.3.7: 철괴 타격 → 맞은 플레이어와 함께 80칸 위 기반암 상자(바깥 17×17, 안 15×15×6)에 15초. 처치 패시브는 없앰 */
public class Reaper extends Ability {
    public Reaper() {
        super("reaper", "사신", Grade.L, Kind.ACTIVE, Effect.LASTING, Trigger.HIT, 60, 15,
                "때린 플레이어와 결투장에 갇힘 (15초 동안)\n- 맞은 적: 실명 I + 나약함 I\n- 나: 힘 I + 저항 I\n- 80칸 위 기반암 상자 (안쪽 8×8, 높이 6칸)\n- 엔더 진주·순간이동 기술로 나갈 수 없음\n- 끝나면 살아남은 사람은 원래 자리로 돌아감", null);
    }

    @Override
    public int duration() { return 15; }

    /** 결투장 하나 */
    static final class Duel {
        Player reaper, foe; Location reaperFrom, foeFrom; final List<Block> placed = new ArrayList<>(); BoundingBoxHolder box; BukkitTask task; boolean over;
    }
    record BoundingBoxHolder(World w, int x0, int y0, int z0, int x1, int y1, int z1) {}
    static final Set<UUID> inDuel = new HashSet<>();
    public static boolean dueling(Player p) { return inDuel.contains(p.getUniqueId()); }
    private final Map<UUID, Duel> duels = new HashMap<>();

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        if (!(target instanceof Player t) || t.getGameMode() == GameMode.SPECTATOR) return fail(p, "플레이어에게만 쓸 수 있어요");
        if (inDuel.contains(p.getUniqueId()) || inDuel.contains(t.getUniqueId())) return fail(p, "이미 결투장에 있어요");
        World w = p.getWorld();
        int cx = p.getLocation().getBlockX(), cz = p.getLocation().getBlockZ();
        int top = w.getMinHeight(); // 1.6.5: 동굴·광산에서 써도 결투장이 돌 속에 생기지 않게, 그 자리 가장 높은 블록보다 위에 만듦
        for (int x = cx - 5; x <= cx + 4; x++) for (int z = cz - 5; z <= cz + 4; z++) top = Math.max(top, w.getHighestBlockYAt(x, z));
        int y = Math.min(Math.max(p.getLocation().getBlockY() + 80, top + 2), w.getMaxHeight() - 9);
        for (int x = cx - 4; x <= cx + 3; x++) for (int z = cz - 4; z <= cz + 3; z++) for (int dy = 1; dy <= 6; dy++)
            if (!w.getBlockAt(x, y + dy, z).isPassable()) return fail(p, "결투장을 만들 빈 하늘이 없어요");
        Duel d = new Duel();
        d.reaper = p; d.foe = t; d.reaperFrom = p.getLocation().clone(); d.foeFrom = t.getLocation().clone();
        d.box = new BoundingBoxHolder(w, cx - 4, y + 1, cz - 4, cx + 3, y + 6, cz + 3); // 안쪽 빈 공간 8×8 (1.1.1)
        if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Guard(), plugin()); }
        var rm = plugin().restore();
        for (int x = cx - 5; x <= cx + 4; x++) for (int z = cz - 5; z <= cz + 4; z++) for (int dy = 0; dy <= 7; dy++) { // 바깥 10×10
            boolean wall = x == cx - 5 || x == cx + 4 || z == cz - 5 || z == cz + 4 || dy == 0 || dy == 7;
            boolean lamp = !wall && dy == 6 && Math.floorMod(x - cx, 4) == 2 && Math.floorMod(z - cz, 4) == 2;
            if (!wall && !lamp) continue;
            Block b = w.getBlockAt(x, y + dy, z);
            if (!b.getType().isAir()) continue; // 원래 공기인 곳에만
            rm.record(b);
            if (lamp) { b.setType(Material.LIGHT, false); if (b.getBlockData() instanceof org.bukkit.block.data.Levelled lv) { lv.setLevel(15); b.setBlockData(lv, false); } }
            else b.setType(Material.BEDROCK, false);
            d.placed.add(b);
        }
        inDuel.add(p.getUniqueId()); inDuel.add(t.getUniqueId());
        duels.put(p.getUniqueId(), d);
        activate(p, duration());
        Location rl = new Location(w, cx - 3.5, y + 1, cz + 0.5, -90, 0), tl = new Location(w, cx + 3.5, y + 1, cz + 0.5, 90, 0);
        Bukkit.getScheduler().runTask(plugin(), () -> {
            if (d.over) return;
            p.teleport(rl); t.teleport(tl);
            p.setFallDistance(0); t.setFallDistance(0);
            buff(p, PotionEffectType.STRENGTH, duration(), 1);
            buff(p, PotionEffectType.RESISTANCE, duration(), 1);
            effect(t, PotionEffectType.BLINDNESS, duration(), 1);
            effect(t, PotionEffectType.WEAKNESS, duration(), 1);
            w.playSound(rl, Sound.ENTITY_WITHER_SPAWN, 0.7f, 1.2f);
            w.spawnParticle(Particle.SOUL, tl.clone().add(0, 1, 0), 40, 0.5, 0.8, 0.5, 0.05);
            kr.yellowbear.yellowability.Msg.bar(t, "§5사신의 결투장으로 끌려왔어요! §7(" + duration() + "초)");
        });
        long end = System.currentTimeMillis() + duration() * 1000L + 100;
        d.task = Bukkit.getScheduler().runTaskTimer(plugin(), () -> {
            if (System.currentTimeMillis() >= end || !alive(d.reaper) || !alive(d.foe)) finish(d);
        }, 5L, 5L);
        return true;
    }

    private static boolean alive(Player x) { return x.isOnline() && !x.isDead() && x.getGameMode() != GameMode.SPECTATOR; }

    /** 결투장을 없애고 살아남은 사람을 원래 위치로. 떨어진 아이템은 살아남은 사람의 원래 위치로 */
    private void finish(Duel d) {
        if (d.over) return;
        d.over = true;
        if (d.task != null) d.task.cancel();
        duels.remove(d.reaper.getUniqueId(), d);
        inDuel.remove(d.reaper.getUniqueId()); inDuel.remove(d.foe.getUniqueId());
        var bx = d.box;
        boolean ra = alive(d.reaper), fa = alive(d.foe);
        Location drop = ra ? d.reaperFrom : fa ? d.foeFrom : d.reaperFrom;
        if (ra && inBox(d.reaper.getLocation(), bx)) { d.reaper.teleport(d.reaperFrom); d.reaper.setFallDistance(0); }
        if (fa && inBox(d.foe.getLocation(), bx)) { d.foe.teleport(d.foeFrom); d.foe.setFallDistance(0); }
        if (fa) { d.foe.removePotionEffect(PotionEffectType.BLINDNESS); d.foe.removePotionEffect(PotionEffectType.WEAKNESS); } // 1.6.5: 결투가 일찍 끝나도 실명·나약함이 남지 않게
        for (Entity e : bx.w().getNearbyEntities(new org.bukkit.util.BoundingBox(bx.x0() - 1, bx.y0() - 2, bx.z0() - 1, bx.x1() + 2, bx.y1() + 3, bx.z1() + 2)))
            if (e instanceof Item || e instanceof ExperienceOrb) e.teleport(drop);
        for (Block b : d.placed) if (b.getType() == Material.BEDROCK || b.getType() == Material.LIGHT) b.setType(Material.AIR, false);
        d.placed.clear();
    }

    private static boolean inBox(Location l, BoundingBoxHolder b) {
        return l.getWorld() == b.w() && l.getX() >= b.x0() - 2 && l.getX() <= b.x1() + 3 && l.getZ() >= b.z0() - 2 && l.getZ() <= b.z1() + 3 && l.getY() >= b.y0() - 3;
    }

    private static boolean inside(Location l, BoundingBoxHolder b) {
        return l != null && l.getWorld() == b.w() && l.getX() >= b.x0() && l.getX() < b.x1() + 1 && l.getZ() >= b.z0() && l.getZ() < b.z1() + 1 && l.getY() >= b.y0() - 0.1 && l.getY() < b.y1() + 1;
    }

    private boolean listening;

    /** 결투 중에는 엔더진주·능력 순간이동으로 상자 밖에 나갈 수 없음 */
    final class Guard implements org.bukkit.event.Listener {
        @org.bukkit.event.EventHandler(priority = org.bukkit.event.EventPriority.HIGH, ignoreCancelled = true)
        public void onTp(org.bukkit.event.player.PlayerTeleportEvent e) {
            Player pl = e.getPlayer();
            if (!inDuel.contains(pl.getUniqueId()) || !alive(pl)) return;
            if (Fx.systemTeleporting()) return; // 1.6.1: 최종 구역·자기장·부활·관리자 이동은 막지 않음
            var c = e.getCause();
            boolean pearl = c == org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.ENDER_PEARL || c == org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.CHORUS_FRUIT;
            if (!pearl && (c != org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.PLUGIN || !plugin().game().fighting(pl))) return; // 명령어(/tp)·경기 끝·탈락 처리 이동은 막지 않음
            for (Duel d : duels.values()) {
                if (d.over || (d.reaper != pl && d.foe != pl) || !alive(d.reaper) || !alive(d.foe)) continue;
                if (!inside(e.getTo(), d.box)) { e.setCancelled(true); kr.yellowbear.yellowability.Msg.bar(e.getPlayer(), "§5사신의 결투장에서는 밖으로 나갈 수 없어요"); }
            }
        }
    }

    /** 1.3.1: 최종 장소로 옮기기 직전에 모든 결투를 끝냄 (결투장이 최종 이동을 막지 않게) */
    public void endAll() { for (Duel d : new ArrayList<>(duels.values())) finish(d); }

    /** 능력 회수·경기 끝·서버 꺼짐: 결투장 정리 */
    @Override
    public void reset(Player p) {
        Duel d = duels.get(p.getUniqueId());
        if (d != null) finish(d);
    }
}
