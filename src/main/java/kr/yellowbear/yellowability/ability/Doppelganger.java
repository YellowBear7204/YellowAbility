package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

/**
 * 도플갱어 (L, 1.6.0): 철괴 우클릭 = 바라보는 적(20칸)의 능력을 베껴 30초 동안 씀. 베낀 능력은 바로 쓸 수 있고, 쓴 뒤에는 그 능력의 쿨타임.
 * 그 적은 능력을 잃지 않음. 끝나면(30초·죽음·경기 끝·나가기) 도플갱어로 돌아오고, 베낀 능력이 준 아이템·속성은 거둠. 도플갱어·흡수는 베낄 수 없음
 */
public class Doppelganger extends Ability {
    static final int SEC = 30;
    record Copy(Ability a, long until, long usedAt) {}
    private final Map<UUID, Copy> copy = new HashMap<>();
    static NamespacedKey ITEM;
    private static boolean listening;

    public Doppelganger() {
        super("doppelganger", "도플갱어", Grade.L, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 75, SEC,
                "바라보는 적의 능력을 베껴 30초 동안 씀 (최대 20칸)\n- 베낀 능력은 쿨타임 없이 바로 쓸 수 있음\n- 쓴 뒤에는 그 능력의 쿨타임을 따름\n- 그 적은 능력을 잃지 않음\n- 끝나면 도플갱어로 돌아옴",
                null);
    }

    Ability copied(Player p) { Copy c = copy.get(p.getUniqueId()); return c == null ? null : c.a(); }
    public boolean owns(Player p, Ability a) { return a != null && a == copied(p); }

    @Override
    public Ability activeFor(Player p) { Ability a = copied(p); return a != null && a.kind == Kind.ACTIVE ? a : this; }

    @Override
    public void onGain(Player p) {
        if (!listening) {
            listening = true;
            ITEM = new NamespacedKey(plugin(), "doppel_item");
            Bukkit.getPluginManager().registerEvents(new Listener() {
                @EventHandler public void onDeath(PlayerDeathEvent e) { end(e.getEntity(), false); e.getDrops().removeIf(Doppelganger::lent); }
                @EventHandler public void onQuit(PlayerQuitEvent e) { end(e.getPlayer(), false); }
            }, plugin());
            Fx.onClear(() -> { for (UUID u : new HashSet<>(copy.keySet())) { Player q = Bukkit.getPlayer(u); if (q != null) end(q, false); else copy.remove(u); } });
        }
    }

    static boolean lent(ItemStack i) { return i != null && ITEM != null && i.hasItemMeta() && i.getItemMeta().getPersistentDataContainer().has(ITEM, PersistentDataType.BYTE); }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        if (copied(p) != null) return false;
        LivingEntity t = aim(p, target, 20);
        if (!(t instanceof Player q)) return fail(p, "바라보는 적 플레이어가 없어요");
        Ability v = plugin().abilities().of(q);
        if (v == null) return fail(p, "그 적은 능력이 없어요");
        if (v instanceof Doppelganger || v instanceof Absorber) return fail(p, "베낄 수 없는 능력입니다.");
        long now = System.currentTimeMillis();
        copy.put(p.getUniqueId(), new Copy(v, now + SEC * 1000L, now));
        for (ItemStack it : v.giveItems()) { ItemStack x = it.clone(); tag(x); for (ItemStack left : p.getInventory().addItem(x).values()) p.getWorld().dropItem(p.getLocation(), left); }
        if (v.item != null && v.item != org.bukkit.Material.IRON_INGOT && !p.getInventory().contains(v.item)) { ItemStack x = new ItemStack(v.item); tag(x); p.getInventory().addItem(x); }
        v.onGain(p);
        Msg.send(p, "§d베꼈어요! §f" + v.rankText() + " §b" + v.name() + " §7(" + SEC + "초 동안" + (v.kind == Kind.ACTIVE ? ", " + v.usage() : "") + ")");
        p.playSound(p.getLocation(), Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1.5f, 1f);
        Bukkit.getScheduler().runTask(plugin(), () -> { if (copied(p) == v) plugin().abilities().setReady(p, 0); }); // 베낀 능력은 바로 쓸 수 있게
        Bukkit.getScheduler().runTaskLater(plugin(), () -> { Copy c = copy.get(p.getUniqueId()); if (c != null && c.a() == v && c.until() <= System.currentTimeMillis() + 50) end(p, true); }, SEC * 20L);
        return true;
    }

    static void tag(ItemStack x) { ItemMeta m = x.getItemMeta(); if (m == null || ITEM == null) return; m.getPersistentDataContainer().set(ITEM, PersistentDataType.BYTE, (byte) 1); x.setItemMeta(m); }

    /** 원래 도플갱어로 되돌림 (아이템·속성·효과 거둠). tell = 알림 */
    void end(Player p, boolean tell) {
        Copy c = copy.remove(p.getUniqueId());
        if (c == null) return;
        c.a().cleanup(p);
        for (ItemStack i : p.getInventory().getContents()) if (lent(i)) p.getInventory().remove(i);
        if (lent(p.getInventory().getItemInOffHand())) p.getInventory().setItemInOffHand(null);
        if (lent(p.getItemOnCursor())) p.setItemOnCursor(null);
        plugin().abilities().refresh(p);
        if (plugin().abilities().of(p) == this) plugin().abilities().setReady(p, c.usedAt() + cooldown * 1000L);
        if (tell) Msg.send(p, "§7도플갱어로 돌아왔어요.");
    }

    // ----- 베낀 능력의 패시브 동작 -----
    private List<Ability> all(Player p) { Ability a = copied(p); return a == null ? List.of() : List.of(a); }
    @Override public void onShoot(Player p, EntityShootBowEvent e) { for (Ability a : all(p)) a.onShoot(p, e); }
    @Override public void onLand(Player p, Projectile pr, ProjectileHitEvent e) { for (Ability a : all(p)) a.onLand(p, pr, e); }
    @Override public void onShotDamage(Player p, Projectile pr, EntityDamageByEntityEvent e) { for (Ability a : all(p)) a.onShotDamage(p, pr, e); }
    @Override public void onFatal(Player p, EntityDamageEvent e) { for (Ability a : all(p)) { if (e.isCancelled()) return; a.onFatal(p, e); } } // 1.6.1: 하나가 살리면 나머지는 건너뜀
    @Override public void onKill(Player p, Player v) { for (Ability a : all(p)) a.onKill(p, v); }
    @Override public void onEat(Player p) { for (Ability a : all(p)) a.onEat(p); }
    @Override public void onHunger(Player p, FoodLevelChangeEvent e) { for (Ability a : all(p)) a.onHunger(p, e); }
    @Override public void onMine(Player p, Block b) { for (Ability a : all(p)) a.onMine(p, b); }
    @Override public void onSecond(Player p, long sec) { for (Ability a : all(p)) a.onSecond(p, sec); }
    @Override public void onDamaged(Player p, EntityDamageEvent e) { for (Ability a : all(p)) a.onDamaged(p, e); }
    @Override public void onAttack(Player p, EntityDamageByEntityEvent e) { for (Ability a : all(p)) a.onAttack(p, e); }
    @Override public void onDealt(Player p, LivingEntity t, double d) { for (Ability a : all(p)) a.onDealt(p, t, d); }
    @Override public boolean cannotAttack(Player p) { for (Ability a : all(p)) if (a.cannotAttack(p)) return true; return false; }
    @Override public Map<PotionEffectType, Integer> constantFor(Player p) { Ability a = copied(p); return a == null ? Map.of() : a.constantFor(p); }
    @Override public Set<PotionEffectType> immuneFor(Player p) { Ability a = copied(p); return a == null ? Set.of() : a.immuneFor(p); }

    @Override
    public void reset(Player p) { end(p, false); }

    @Override
    public void forget(UUID u) {
        super.forget(u);
        Player p = Bukkit.getPlayer(u);
        if (p == null || !p.isOnline()) { Copy c = copy.remove(u); if (c != null) c.a().forget(u); }
    }
}
