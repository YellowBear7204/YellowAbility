package kr.yellowbear.yellowability.npc;

import kr.yellowbear.yellowability.YellowAbility;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.entity.VillagerAcquireTradeEvent;
import org.bukkit.event.entity.VillagerCareerChangeEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * 1.4.0 능력 시험용 NPC: 스스로 움직이거나 공격하지 않는 플레이어 모습의 허수아비.
 * 피해·넉백·효과·갑옷은 원래대로 받고 능력이 적으로 인식함. 게임 참가자가 아니고(Tab·접속자 수·추첨·승패·기록에 안 들어감),
 * 게임을 시작하면 모두 사라짐. 서버에 저장되지 않음(끄면 사라짐).
 * 몸은 주민 엔티티이고 모습은 {@link NpcPackets} 가 바꿈 (서버 내부 코드는 그쪽에만)
 */
public final class NpcManager implements Listener {
    /** 스킨 기억 시간 (같은 닉네임을 다시 조회하지 않게) */
    static final long SKIN_CACHE_MS = 10 * 60 * 1000L;
    static final int NAME_MAX = 16;
    public static final String TAG = "ya_npc";

    private final YellowAbility plugin;
    private final NpcPackets packets;
    private final NamespacedKey nameKey;
    /** 이름(소문자) → NPC */
    private final Map<String, Npc> npcs = new LinkedHashMap<>();
    private final Map<String, Skin> skins = new ConcurrentHashMap<>();

    public record Npc(String name, String skinName, boolean skinFound, UUID entity, int entityId) {}
    private record Skin(String value, String signature, long at) {}

    public NpcManager(YellowAbility plugin) {
        this.plugin = plugin;
        NpcPackets p;
        try { p = new NpcPackets(); } catch (Throwable t) { p = null; }
        packets = p;
        nameKey = new NamespacedKey(plugin, "npc_name");
        if (ready()) { for (Player q : Bukkit.getOnlinePlayers()) packets.inject(q); plugin.getLogger().info("시험용 NPC 켜짐"); }
        else plugin.getLogger().warning("시험용 NPC 를 쓸 수 없어요 (" + why() + "). 나머지 기능은 그대로예요.");
    }

    public boolean ready() { return packets != null && packets.ready(); }
    public String why() { return packets == null ? "NPC 모듈을 못 읽음" : packets.why(); }
    public List<Npc> list() { return new ArrayList<>(npcs.values()); }
    public Npc get(String name) { return npcs.get(name.toLowerCase(Locale.ROOT)); }
    public Villager body(Npc n) { return Bukkit.getEntity(n.entity()) instanceof Villager v && v.isValid() ? v : null; }
    public static boolean isNpc(Entity e) { return e != null && e.getScoreboardTags().contains(TAG); }

    // ---------- 소환 ----------

    /** NPC 가 yaw 쪽을 보게 함. 스스로 움직이지 않는 몸이라 머리·몸 방향을 직접 맞춰야 화면에서도 그쪽을 봄 */
    public static void face(org.bukkit.entity.LivingEntity v, float yaw) {
        v.setRotation(yaw, 0);
    }

    /** 이름 확인: 1~16자, 같은 이름 없음. 문제가 있으면 안내 문구, 없으면 null */
    public String checkName(String name) {
        if (name == null || name.isBlank()) return "이름을 적어 주세요.";
        if (name.length() > NAME_MAX) return "이름은 " + NAME_MAX + "자까지예요.";
        if (get(name) != null) return "'" + name + "' 이름의 NPC 가 이미 있어요.";
        return null;
    }

    /** 스킨을 (비동기로) 찾은 뒤 at 에 NPC 소환. done 은 주 스레드에서 (소환된 NPC, 스킨을 찾았는지) */
    public void spawn(String name, String skinName, Location at, Consumer<Npc> done) {
        Location loc = at.clone();
        lookup(skinName).thenAccept(skin -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (checkName(name) != null) { done.accept(null); return; }
            UUID profileId = skin == null ? NpcPackets.steveId() : UUID.randomUUID();
            Villager v = loc.getWorld().spawn(loc, Villager.class, x -> {
                x.setPersistent(false);          // 서버에 저장되지 않음
                x.setAware(false);               // 스스로 움직이거나 공격하지 않음 (넉백 같은 물리는 그대로)
                x.setSilent(true);               // 주민 소리 대신 플레이어 소리
                x.setAdult();
                x.setCanPickupItems(false);
                x.setRemoveWhenFarAway(false);
                x.setProfession(Villager.Profession.NONE);
                x.addScoreboardTag(TAG);
                x.getPersistentDataContainer().set(nameKey, PersistentDataType.STRING, name);
                var hp = x.getAttribute(Attribute.GENERIC_MAX_HEALTH);
                if (hp != null) hp.setBaseValue(20);
                x.setHealth(20);
                face(x, loc.getYaw()); // 소환한 사람이 보던 쪽을 보게 (머리·몸 방향도)
                // 처음 생성 패킷이 나가기 전에 모습을 등록해야 해서 여기서 (spawn 콜백은 월드에 넣기 전)
                packets.add(x.getEntityId(), new NpcPackets.Look(profileId, NpcPackets.profile(profileId, name, skin == null ? null : skin.value(), skin == null ? null : skin.signature())));
            });
            Bukkit.getScheduler().runTask(plugin, () -> { if (v.isValid()) face(v, loc.getYaw()); }); // 처음 생성 뒤에도 한 번 더 (클라이언트에 머리 방향 전달)
            Npc n = new Npc(name, skinName, skin != null, v.getUniqueId(), v.getEntityId());
            npcs.put(name.toLowerCase(Locale.ROOT), n);
            done.accept(n);
        }));
    }

    /** 닉네임의 서명된 스킨 (모장 서버). 없거나 실패하면 null → 스티브 */
    private CompletableFuture<Skin> lookup(String nick) {
        if (nick == null || nick.isBlank() || !nick.matches("[A-Za-z0-9_]{1,16}")) return CompletableFuture.completedFuture(null);
        String k = nick.toLowerCase(Locale.ROOT);
        Skin c = skins.get(k);
        if (c != null && System.currentTimeMillis() - c.at() < SKIN_CACHE_MS) return CompletableFuture.completedFuture(c.value() == null ? null : c);
        return CompletableFuture.supplyAsync(() -> {
            Skin s = fetch(nick);
            skins.put(k, s == null ? new Skin(null, null, System.currentTimeMillis()) : s);
            return s;
        });
    }

    private static Skin fetch(String nick) {
        try {
            String idJson = http("https://api.mojang.com/users/profiles/minecraft/" + nick);
            if (idJson == null) return null;
            String id = com.google.gson.JsonParser.parseString(idJson).getAsJsonObject().get("id").getAsString();
            String prof = http("https://sessionserver.mojang.com/session/minecraft/profile/" + id + "?unsigned=false");
            if (prof == null) return null;
            for (var e : com.google.gson.JsonParser.parseString(prof).getAsJsonObject().getAsJsonArray("properties")) {
                var o = e.getAsJsonObject();
                if (o.get("name").getAsString().equals("textures"))
                    return new Skin(o.get("value").getAsString(), o.has("signature") ? o.get("signature").getAsString() : null, System.currentTimeMillis());
            }
        } catch (Exception ignored) {}
        return null;
    }

    private static String http(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) URI.create(url).toURL().openConnection();
        c.setConnectTimeout(4000);
        c.setReadTimeout(4000);
        c.setRequestProperty("User-Agent", "YellowAbility");
        if (c.getResponseCode() != 200) return null;
        try (var r = new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8)) {
            StringBuilder b = new StringBuilder();
            char[] buf = new char[2048];
            for (int n; (n = r.read(buf)) > 0; ) b.append(buf, 0, n);
            return b.toString();
        }
    }

    // ---------- 갑옷·제거 ----------

    /** 갑옷 재질: leather, chainmail, iron, golden, diamond, netherite, none. 잘못된 재질이면 false */
    public static final List<String> ARMOR = List.of("none", "leather", "chainmail", "iron", "golden", "diamond", "netherite");

    public boolean armor(Npc n, String mat) {
        Villager v = body(n);
        if (v == null || !ARMOR.contains(mat)) return false;
        EntityEquipment eq = v.getEquipment();
        if (eq == null) return false;
        if (mat.equals("none")) { eq.setHelmet(null); eq.setChestplate(null); eq.setLeggings(null); eq.setBoots(null); return true; }
        eq.setHelmet(new ItemStack(Material.valueOf(mat.toUpperCase(Locale.ROOT) + "_HELMET")));
        eq.setChestplate(new ItemStack(Material.valueOf(mat.toUpperCase(Locale.ROOT) + "_CHESTPLATE")));
        eq.setLeggings(new ItemStack(Material.valueOf(mat.toUpperCase(Locale.ROOT) + "_LEGGINGS")));
        eq.setBoots(new ItemStack(Material.valueOf(mat.toUpperCase(Locale.ROOT) + "_BOOTS")));
        eq.setHelmetDropChance(0f); eq.setChestplateDropChance(0f); eq.setLeggingsDropChance(0f); eq.setBootsDropChance(0f);
        return true;
    }

    /**
     * 1.6.0: 몹 body 를 플레이어 as 의 모습으로 보이게 (손오공 분신·헬 망자). 소환 콜백(월드에 넣기 전) 안에서 불러야 처음부터 그 모습.
     * NPC 를 못 쓰는 서버면 false (그대로 몹 모습)
     */
    public boolean disguise(Entity body, Player as, String shown) {
        if (!ready()) return false;
        try {
            String value = null, sig = null;
            if (as != null) {
                com.mojang.authlib.GameProfile g = (com.mojang.authlib.GameProfile) as.getClass().getMethod("getProfile").invoke(as);
                for (com.mojang.authlib.properties.Property t : g.getProperties().get("textures")) { value = prop(t, "value"); sig = prop(t, "signature"); break; }
            }
            UUID id = value == null ? NpcPackets.steveId() : UUID.randomUUID();
            packets.add(body.getEntityId(), new NpcPackets.Look(id, NpcPackets.profile(id, shown.length() > NAME_MAX ? shown.substring(0, NAME_MAX) : shown, value, sig)));
            return true;
        } catch (Throwable e) { return false; }
    }

    /** 1.6.0: 몹을 지운 뒤 모습 등록도 뺌 */
    public void undisguise(Entity body) {
        if (!ready()) return;
        int id = body.getEntityId();
        Bukkit.getScheduler().runTaskLater(plugin, () -> packets.remove(id), 5L);
    }

    private static String prop(Object p, String name) throws Exception {
        try { return (String) p.getClass().getMethod(name).invoke(p); }
        catch (NoSuchMethodException e) { return (String) p.getClass().getMethod("get" + Character.toUpperCase(name.charAt(0)) + name.substring(1)).invoke(p); }
    }

    public boolean remove(Npc n) {
        if (npcs.remove(n.name().toLowerCase(Locale.ROOT)) == null) return false;
        Villager v = body(n);
        if (v != null) v.remove();
        // 제거 패킷에서 플레이어 정보를 지우도록 한 틱 뒤에 등록을 뺌
        Bukkit.getScheduler().runTaskLater(plugin, () -> packets.remove(n.entityId()), 5L);
        return true;
    }

    /** 모두 제거. 지운 수 */
    public int removeAll() {
        int k = 0;
        for (Npc n : list()) if (remove(n)) k++;
        // 이름을 잃은 NPC 몸(예: /reload) 도 정리
        for (var w : Bukkit.getWorlds()) for (Entity e : w.getEntities()) if (isNpc(e)) e.remove();
        return k;
    }

    /** 플러그인을 끌 때: 화면에 남은 NPC 정보도 지움 */
    public void shutdown() {
        List<NpcPackets.Look> looks = new ArrayList<>();
        for (Npc n : list()) { NpcPackets.Look l = packets == null ? null : packets.remove(n.entityId()); if (l != null) looks.add(l); }
        npcs.clear();
        for (var w : Bukkit.getWorlds()) for (Entity e : w.getEntities()) if (isNpc(e)) e.remove();
        if (ready()) for (Player p : Bukkit.getOnlinePlayers()) { packets.forget(p, looks); packets.uninject(p); }
    }

    private Npc byEntity(Entity e) {
        for (Npc n : npcs.values()) if (n.entity().equals(e.getUniqueId())) return n;
        return null;
    }

    // ---------- 이벤트 ----------

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent e) { if (ready()) packets.inject(e.getPlayer()); }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { if (ready()) packets.uninject(e.getPlayer()); }

    /** 주민 거래 창이 열리지 않게 */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(PlayerInteractEntityEvent e) { if (isNpc(e.getRightClicked())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClickAt(PlayerInteractAtEntityEvent e) { if (isNpc(e.getRightClicked())) e.setCancelled(true); }

    /** 번개를 맞아도 마녀로 바뀌지 않음 */
    @EventHandler(ignoreCancelled = true)
    public void onTransform(EntityTransformEvent e) { if (isNpc(e.getEntity())) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void onCareer(VillagerCareerChangeEvent e) { if (isNpc(e.getEntity())) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void onTrade(VillagerAcquireTradeEvent e) { if (isNpc(e.getEntity())) e.setCancelled(true); }

    /** 맞으면 플레이어 소리 */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHurt(EntityDamageEvent e) {
        if (!isNpc(e.getEntity()) || e.getFinalDamage() <= 0) return;
        Entity v = e.getEntity();
        v.getWorld().playSound(v.getLocation(), Sound.ENTITY_PLAYER_HURT, SoundCategory.PLAYERS, 1f, 1f);
    }

    /** 죽으면 아무것도 떨어뜨리지 않고 목록에서 빠짐 */
    @EventHandler
    public void onDeath(EntityDeathEvent e) {
        if (!isNpc(e.getEntity())) return;
        e.getDrops().clear();
        e.setDroppedExp(0);
        e.getEntity().getWorld().playSound(e.getEntity().getLocation(), Sound.ENTITY_PLAYER_DEATH, SoundCategory.PLAYERS, 1f, 1f);
        Npc n = byEntity(e.getEntity());
        if (n != null) { npcs.remove(n.name().toLowerCase(Locale.ROOT)); Bukkit.getScheduler().runTaskLater(plugin, () -> packets.remove(n.entityId()), 40L); }
    }
}
