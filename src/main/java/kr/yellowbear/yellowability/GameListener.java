package kr.yellowbear.yellowability;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.*;

import java.util.*;

/** 무적·아군 보호·사망(관전자)·접속·팀 채팅 */
public class GameListener implements Listener {
    private final YellowAbility plugin;
    public GameListener(YellowAbility plugin) { this.plugin = plugin; }

    private GameManager game() { return plugin.game(); }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && game().invincible(p)) e.setCancelled(true);
        // 참가하지 않는 사람은 경기 자기장에 다치지 않음
        else if (e.getCause() == EntityDamageEvent.DamageCause.WORLD_BORDER && e.getEntity() instanceof Player q
                && game().running() && !game().isParticipant(q)) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof Firework fw && fw.hasMetadata("ya_safe")) { e.setCancelled(true); return; }
        if (tryBlocked(e)) { e.setCancelled(true); return; } // 1.6.6: 써 보기
        if (!game().running() || !(e.getEntity() instanceof Player victim)) return;
        Player attacker = attacker(e.getDamager());
        if (attacker == null || attacker == victim) return;
        if (!game().canHarm(attacker, victim)) e.setCancelled(true);
    }

    /** 1.6.6: 써 보는 사람과 다른 플레이어(그 사람의 소환물·동물 포함) 사이의 피해 */
    private boolean tryBlocked(EntityDamageByEntityEvent e) {
        TryMode tm = plugin.tryMode();
        if (tm == null || tm.all().isEmpty()) return false;
        Entity d = e.getDamager();
        Player by = attacker(d);
        UUID byId = by != null ? by.getUniqueId() : kr.yellowbear.yellowability.ability.Ability.summonOwner(d instanceof Projectile pr && pr.getShooter() instanceof Entity s ? s : d);
        if (byId == null) return false;
        Entity v = e.getEntity();
        UUID vId = v instanceof Player vp ? vp.getUniqueId() : kr.yellowbear.yellowability.ability.Ability.summonOwner(v);
        if (vId == null || vId.equals(byId)) return false;
        return tm.all().contains(byId) || tm.all().contains(vId);
    }

    public static Player attacker(Entity d) {
        if (d instanceof Player p) return p;
        if (d instanceof Projectile pr && pr.getShooter() instanceof Player p) return p;
        if (d instanceof TNTPrimed t && t.getSource() instanceof Player p) return p;
        return null;
    }

    private record Hit(UUID by, long at) {}
    private static final Map<UUID, Hit> LAST = new HashMap<>(); // 맞은 사람 → 마지막으로 때린 플레이어
    private static final Map<UUID, Map<UUID, Long>> HITS = new HashMap<>(); // 맞은 사람 → 때린 사람마다 마지막 때 (어시스트)
    /** 1.3.1: 경기 시작 때 지난 타격 기록을 비움 (로비에서 때린 것이 처치·어시스트로 잡히지 않게) */
    public static void clearHits() { LAST.clear(); HITS.clear(); COMBAT.clear(); }
    /** 1.6.7: 끊김 유예의 "싸우다 나감" 판정용. 능력으로 막혀 피해가 0이 된 타격도 넣음 (처치·어시스트는 LAST·HITS 그대로) */
    private static final Map<UUID, Hit> COMBAT = new HashMap<>();

    /** 1.3.1: 채팅(다른 스레드)에서 읽는 팀 정보. 메인 스레드에서 0.5초마다 새로 만들어 바꿔 끼움 (참가자 → 팀 색, 탈락자는 "") */
    private static volatile Map<UUID, String> CHAT_TEAM = Map.of();
    public void refreshChat() {
        if (!game().running() || !game().teamMode()) { if (!CHAT_TEAM.isEmpty()) CHAT_TEAM = Map.of(); return; }
        Map<UUID, String> m = new HashMap<>();
        for (Player p : Bukkit.getOnlinePlayers()) if (game().isParticipant(p)) m.put(p.getUniqueId(), game().isAlive(p) ? game().teamColor(p).toString() : "");
        CHAT_TEAM = Map.copyOf(m);
    }

    /** 1.6.8: 싸우다 나가 탈락할 때의 어시스트 (죽었을 때와 같은 판정) */
    public static List<Player> quitAssists(Player v, Player k) {
        GameManager g = YellowAbility.get().game();
        Map<UUID, Long> m = HITS.remove(v.getUniqueId());
        List<Player> out = new ArrayList<>();
        if (m == null) return out;
        long now = System.currentTimeMillis();
        for (Map.Entry<UUID, Long> e : m.entrySet()) {
            if (now - e.getValue() > 10_000 || (k != null && e.getKey().equals(k.getUniqueId())) || g.sameTeam(e.getKey(), v.getUniqueId())) continue;
            Player q = Bukkit.getPlayer(e.getKey());
            if (q != null && q != v && g.isParticipant(q)) out.add(q);
        }
        return out;
    }

    /** 마지막 10초 안에 피해를 준 사람 중 처치자·같은 팀이 아닌 사람 */
    private List<Player> assisters(Player v, Player k) {
        Map<UUID, Long> m = HITS.remove(v.getUniqueId());
        List<Player> out = new ArrayList<>();
        if (m == null) return out;
        long now = System.currentTimeMillis();
        for (Map.Entry<UUID, Long> e : m.entrySet()) {
            if (now - e.getValue() > 10_000 || (k != null && e.getKey().equals(k.getUniqueId())) || game().sameTeam(e.getKey(), v.getUniqueId())) continue;
            Player q = Bukkit.getPlayer(e.getKey());
            if (q != null && game().isParticipant(q)) out.add(q);
        }
        return out;
    }

    /** 누가 준 피해인지. 화살·폭탄·독 구름과 길들이거나 능력으로 부른 몹까지 주인을 찾음 */
    private static UUID source(Entity d) {
        Player p = attacker(d);
        if (p != null) return p.getUniqueId();
        if (d instanceof Projectile pr && pr.getShooter() instanceof Entity s && s != d) return source(s);
        if (d instanceof AreaEffectCloud c && c.getSource() instanceof Player q) return q.getUniqueId();
        if (d instanceof Tameable t && t.getOwner() != null) return t.getOwner().getUniqueId();
        return d.hasMetadata("ya_owner") ? UUID.fromString(d.getMetadata("ya_owner").get(0).asString()) : null;
    }

    /** 1.6.7: 공격이 성립하는 타격(같은 팀·무적·관전·써 보기가 아닌 것)은 능력으로 막혔어도(취소·피해 0) 싸운 것으로 기억 */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onCombat(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player v)) return;
        UUID by = source(e.getDamager());
        if (by == null || by.equals(v.getUniqueId())) return;
        Player a = Bukkit.getPlayer(by);
        if (a == null || !game().running() || !game().canHarm(a, v)) return;
        COMBAT.put(v.getUniqueId(), new Hit(by, System.currentTimeMillis()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRemember(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player v)) return;
        UUID by = source(e.getDamager());
        if (by != null && !by.equals(v.getUniqueId())) { LAST.put(v.getUniqueId(), new Hit(by, System.currentTimeMillis())); HITS.computeIfAbsent(v.getUniqueId(), k -> new HashMap<>()).put(by, System.currentTimeMillis()); }
    }

    /** 죽인 사람: 10초 안에 마지막으로 피해를 준 플레이어 (불·독·낙하로 끝나도 인정) */
    /** 다음 사망의 처치자로 기록 (길동무처럼 능력이 대신 죽일 때) */
    public static void credit(Player v, Player by) { LAST.put(v.getUniqueId(), new Hit(by.getUniqueId(), System.currentTimeMillis())); }

    /** 1.6.6: 10초 안에 이 사람을 때린 플레이어 (없으면 null). 끊김 유예에서 "싸우다 나감" 판정. 1.6.7: 막힌 타격도 셈 */
    public static Player recentHitter(Player v) {
        Hit h = COMBAT.get(v.getUniqueId());
        Player k = h != null && System.currentTimeMillis() - h.at() <= 10_000 ? Bukkit.getPlayer(h.by()) : null;
        return k == v ? null : k;
    }

    public static Player killer(Player v) {
        Hit h = LAST.get(v.getUniqueId());
        Player k = h != null && System.currentTimeMillis() - h.at() <= 10_000 ? Bukkit.getPlayer(h.by()) : null;
        if (k == null) k = v.getKiller();
        return k == v ? null : k;
    }

    /** 1.0.1: 게임 중에만 마크 기본 사망 문구를 숨김 (플러그인 처치·자연사·탈락 문구가 대신 나옴). 게임 밖에서는 평소 문구 */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeathText(PlayerDeathEvent e) { if (game().running()) e.setDeathMessage(null); }

    /** 다른 플러그인이 HIGHEST 뒤에 문구를 다시 넣어도 마지막에 한 번 더 지움 */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeathTextLast(PlayerDeathEvent e) { if (game().running() && e.getDeathMessage() != null) e.setDeathMessage(null); }

    /** 내구도 무한: 게임과 상관없이 모든 아이템이 닳지 않음 (/ya durability) */
    @EventHandler(ignoreCancelled = true)
    public void onItemWear(org.bukkit.event.player.PlayerItemDamageEvent e) {
        if (plugin.getConfig().getBoolean("내구도무한", true)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onFood(FoodLevelChangeEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        int fixed = game().fixedFood();
        if (fixed > 0 && kr.yellowbear.yellowability.ability.Fx.starving(p)) return; // 1.6.0: 허기 재앙 중에는 고정하지 않음
        if (fixed > 0) e.setFoodLevel(fixed); // 먹으면 포화도·음식 효과는 그대로 들어가고 배고픔만 고정
        else if (game().invincible(p) && e.getFoodLevel() < p.getFoodLevel()) e.setCancelled(true); // 무적 중에는 줄지 않음
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        if (!game().running() || !game().isAlive(p)) return;
        if (!plugin.getConfig().getBoolean("사망.아이템떨굼", true)) { e.setKeepInventory(true); e.getDrops().clear(); }
        boolean keep = plugin.getConfig().getBoolean("인벤세이브", false); // 인벤세이브가 "사망 시 아이템 떨굼"보다 먼저
        if (keep) { e.setKeepInventory(true); e.getDrops().clear(); e.setDroppedExp(0); }
        e.setKeepLevel(keep);
        Location at = p.getLocation();
        Player k = killer(p);
        List<Player> help = assisters(p, k != null && game().isParticipant(k) ? k : null);
        for (Player q : help) game().addAssist(q.getUniqueId());
        if (k != null && game().isParticipant(k)) { // 플레이어에게 졌으면 기본 사망 채팅 대신
            if (GameManager.byArrow(p)) Bukkit.broadcastMessage(GameManager.arrowLine(p)); // 1.4.1: 화살 처치는 맨 위에 한 줄 (킬 로그를 꺼도 나옴)
            if (plugin.getConfig().getBoolean("킬로그", true)) { // /ya killlog off 면 승리 줄을 안 보냄
            Bukkit.broadcastMessage("§a" + k.getName() + "§f님이 §c" + p.getName() + "§f님과의 전투에서 승리하였습니다." + (help.isEmpty() ? "" : " §f(어시스트: " + String.join(", ", help.stream().map(Player::getName).toList()) + ")"));
            }
        } else k = null;
        if (!game().eliminationOn()) { // 1.0.1: 탈락 끔 → 관전자 안 되고 바로 부활
            game().down(p, k);
            UUID did = p.getUniqueId();
            Bukkit.getScheduler().runTask(plugin, () -> { Player q = Bukkit.getPlayer(did); if (q != null && q.isDead()) q.spigot().respawn(); });
            return;
        }
        game().eliminate(p, k, false);
        UUID id = p.getUniqueId();
        Bukkit.getScheduler().runTask(plugin, () -> {
            Player q = Bukkit.getPlayer(id);
            if (q == null) return;
            if (q.isDead()) q.spigot().respawn();
            if (game().running()) {
                q.setGameMode(GameMode.SPECTATOR);
                q.teleport(at);
                Msg.send(q, "§7탈락했어요. 게임이 끝날 때까지 관전 모드예요.");
            }
        });
    }

    /** 1.6.6: 경기 중에 생긴 보트·수레·거치대·엔드 수정 기억 (끝날 때 지움) */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSpawn(org.bukkit.event.entity.EntitySpawnEvent e) { game().noteSpawned(e.getEntity()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onVehicle(org.bukkit.event.vehicle.VehicleCreateEvent e) { game().noteSpawned(e.getVehicle()); }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> { if (p.isOnline()) { plugin.abilities().refresh(p); game().attackDelay(p); } });
        if (game().running() && game().isAlive(p) && !game().eliminationOn()) { // 1.0.1: 탈락 끔 부활
            Location normal = e.getRespawnLocation();
            if (!e.isBedSpawn() && !e.isAnchorSpawn()) { Location ex = ArenaManager.exactSpawn(normal.getWorld()); if (ex != null) normal = ArenaManager.facing(ex, p); }
            e.setRespawnLocation(game().reviveSpot(normal));
            Bukkit.getScheduler().runTask(plugin, () -> { if (p.isOnline()) game().revived(p); });
            return;
        }
        if (game().running() && game().isParticipant(p) && !game().isAlive(p) && game().world() != null
                && plugin.arena().center() != null)
            e.setRespawnLocation(plugin.arena().center());
        else if (!e.isBedSpawn() && !e.isAnchorSpawn()) { // 침대·정박기가 없으면 /ya setspawn 의 정확한 자리로
            Location ex = ArenaManager.exactSpawn(e.getRespawnLocation().getWorld());
            if (ex != null) e.setRespawnLocation(ArenaManager.facing(ex, p));
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { game().onQuit(e.getPlayer()); }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player np = e.getPlayer();
        if (!np.hasPlayedBefore()) { Location ex = ArenaManager.exactSpawn(np.getWorld()); if (ex != null) Bukkit.getScheduler().runTask(plugin, () -> { if (np.isOnline()) np.teleport(ArenaManager.facing(ex, np)); }); }
        plugin.abilities().refresh(e.getPlayer()); game().onJoin(e.getPlayer()); game().attackDelay(e.getPlayer()); plugin.axes().apply(e.getPlayer()); }

    /** 1.6.3: 싸우는 중에는 네더·엔드 차원문으로 다른 세계에 가서 자기장을 피할 수 없음 */
    @EventHandler(ignoreCancelled = true)
    public void onPortal(PlayerPortalEvent e) {
        if (plugin.game().fighting(e.getPlayer())) { e.setCancelled(true); Msg.send(e.getPlayer(), "§c게임 중에는 차원문을 쓸 수 없어요."); }
    }

    /** 1.6.3: 추첨이 끝나기 전에는 경기 뒤 돌려받을 원래 인벤토리라서 버리기·줍기·상자 열기를 막음 (안 그러면 물건이 두 배가 되거나 사라짐) */
    @EventHandler(ignoreCancelled = true)
    public void onDrawDrop(PlayerDropItemEvent e) { if (plugin.game().beforeKit(e.getPlayer())) e.setCancelled(true); }
    @EventHandler(ignoreCancelled = true)
    public void onDrawPickup(org.bukkit.event.entity.EntityPickupItemEvent e) { if (e.getEntity() instanceof Player p && plugin.game().beforeKit(p)) e.setCancelled(true); }
    @EventHandler(ignoreCancelled = true)
    public void onDrawOpen(org.bukkit.event.inventory.InventoryOpenEvent e) {
        var h = e.getInventory().getHolder();
        if (e.getPlayer() instanceof Player p && plugin.game().beforeKit(p) && (h instanceof org.bukkit.block.BlockState || h instanceof org.bukkit.block.DoubleChest || (h instanceof Entity && !(h instanceof HumanEntity)))) e.setCancelled(true);
    }

    /** 순간이동(능력·엔더 진주·후렴과 등) 도착지가 자기장 밖이면 가장 가까운 안쪽으로 */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) // 1.6.1: 닻·사신 결투장(HIGH)이 바뀐 도착지로 검사하도록 먼저
    public void onTeleportZone(org.bukkit.event.player.PlayerTeleportEvent e) {
        plugin.arena().forgetGlass(e.getPlayer());
        Location to = plugin.arena().keepInside(e.getPlayer(), e.getTo());
        if (to != null) e.setTo(to);
    }

    /** 자기장 밖에 있는 사람에게는 능력·화살·범위 피해가 닿지 않음 (벽을 뚫는 기술도 경계에서 끊김) */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHitOutside(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player v) || !game().running()) return;
        UUID by = source(e.getDamager());
        if (by == null || by.equals(v.getUniqueId())) return;
        Player a = Bukkit.getPlayer(by);
        if (a != null && plugin.arena().outside(v.getLocation()) != plugin.arena().outside(a.getLocation())) e.setCancelled(true);
    }

    private final Map<UUID, Long> lastSneak = new HashMap<>();

    /** 게임 중 관전자가 웅크리기(Shift)를 0.5초 안에 두 번 누르면 관전자 이동 창 (누군가를 관전 중이어도) */
    @EventHandler
    public void onSneak(org.bukkit.event.player.PlayerToggleSneakEvent e) {
        Player p = e.getPlayer();
        if (!e.isSneaking() || p.getGameMode() != GameMode.SPECTATOR || kr.yellowbear.yellowability.ability.Ghost.phasing(p) || !game().running() || game().alivePlayers().isEmpty()) return;
        long now = System.currentTimeMillis();
        Long before = lastSneak.put(p.getUniqueId(), now);
        if (before != null && now - before <= 500) { lastSneak.remove(p.getUniqueId()); plugin.menu().openWatch(p, 0); }
    }

    /** 채팅 모양: "닉네임: 채팅". 게임 중 관전자는 "[관전자]닉네임: 채팅" 이고 관전자끼리만 */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onChatFormat(AsyncPlayerChatEvent e) {
        Player p = e.getPlayer();
        if (game().running() && p.getGameMode() == GameMode.SPECTATOR && !kr.yellowbear.yellowability.ability.Ghost.phasing(p)) {
            e.setFormat("§7[관전자]%1$s: §f%2$s");
            e.getRecipients().removeIf(q -> q.getGameMode() != GameMode.SPECTATOR); // 콘솔 기록은 그대로 남음
            return;
        }
        String c = CHAT_TEAM.getOrDefault(p.getUniqueId(), "");
        e.setFormat(c + "%1$s§f: %2$s");
    }

    @EventHandler(ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent e) {
        String m = e.getMessage();
        if (!m.startsWith("!") || m.length() < 2 || !CHAT_TEAM.containsKey(e.getPlayer().getUniqueId())) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        String text = m.substring(1).trim();
        Bukkit.getScheduler().runTask(plugin, () -> { // 1.3.1: 팀 정보는 메인 스레드에서 읽음
            if (!game().teamMode() || !game().isParticipant(p)) return;
            String line = game().teamColor(p) + "[팀] §f" + p.getName() + ": " + text;
            boolean dead = !game().isAlive(p); // 1.6.5: 탈락한 사람의 팀 채팅은 탈락한 팀원끼리만 (살아 있는 팀원에게 정보를 흘리지 않게)
            if (dead) p.sendMessage(line + " §8(탈락한 팀원에게만)");
            for (UUID id : game().teammates(p)) {
                Player q = Bukkit.getPlayer(id);
                if (q == null || (dead && (q == p || game().isAlive(q)))) continue;
                q.sendMessage(line);
            }
        });
    }
}
