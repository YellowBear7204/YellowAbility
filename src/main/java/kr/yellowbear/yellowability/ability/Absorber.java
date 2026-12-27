package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

/** 흡수 (A): 처치한 적의 능력을 가져옴. 액티브는 처음 하나만, 패시브는 제한 없이 */
public class Absorber extends Ability {
    public Absorber() {
        super("absorb", "흡수", Grade.A, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "적을 처치하면 그 적의 능력을 흡수함\n- 액티브: 처음 흡수한 1개만 씀\n- 발동 방식·쿨타임은 원래 능력 그대로\n- 그 뒤 액티브 능력은 패시브만 가져옴\n- 액티브만 있는 능력, 흡수, 도플갱어는 흡수 안 됨\n- 패시브는 개수 제한 없음 (/ya absorb)", SAME);
    }

    private final Map<UUID, Ability> act = new HashMap<>();
    private final Map<UUID, List<Ability>> pas = new HashMap<>();

    /** 흡수한 액티브 (없으면 null) */
    public Ability absorbedActive(Player p) { return act.get(p.getUniqueId()); }
    /** 흡수한 능력인지 (액티브 또는 패시브) */
    public boolean owns(Player p, Ability a) { return a == act.get(p.getUniqueId()) || absorbedPassives(p).contains(a); }
    /** 흡수한 패시브 목록 */
    public List<Ability> absorbedPassives(Player p) { return pas.getOrDefault(p.getUniqueId(), List.of()); }

    private List<Ability> all(Player p) {
        List<Ability> l = new ArrayList<>();
        Ability a = act.get(p.getUniqueId());
        if (a != null) l.add(a);
        l.addAll(absorbedPassives(p));
        return l;
    }

    @Override
    public Ability activeFor(Player p) { Ability a = act.get(p.getUniqueId()); return a != null ? a : this; }

    @Override
    public void onKill(Player p, Player victim) {
        for (Ability a : all(p)) a.onKill(p, victim);
        Ability v = plugin().abilities().lastOf(victim);
        if (v == null || v instanceof Absorber || v instanceof Doppelganger) return; // 1.6.5: 도플갱어는 흡수하면 베낀 능력을 쓸 수 없어 뺌
        UUID u = p.getUniqueId();
        boolean dup = v == act.get(u) || absorbedPassives(p).contains(v);
        if (dup) { Msg.send(p, "§7" + v.name() + " 능력은 이미 흡수했어요."); return; }
        if (v.kind == Kind.ACTIVE && act.get(u) == null) {
            act.put(u, v);
            Msg.send(p, "§d흡수! §f" + v.name() + " §7(액티브: " + v.usage() + ", 쿨타임 " + v.cooldownText() + (v.passive != null ? ", 패시브 포함" : "") + ")");
        } else if (v.kind == Kind.PASSIVE || v.passive != null) {
            pas.computeIfAbsent(u, k -> new ArrayList<>()).add(v);
            Msg.send(p, "§d흡수! §f" + v.name() + " §7(" + (v.kind == Kind.ACTIVE ? "액티브는 이미 있어서 패시브만" : "패시브") + ")");
        } else { Msg.send(p, "§7" + v.name() + " 은(는) 액티브만 있는 능력이라 흡수할 게 없어요 (액티브는 1개까지)."); return; }
        give(p, v);
        v.onGain(p);
        p.playSound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1.4f);
    }

    /** 흡수한 능력에 필요한 아이템 (없거나 모자란 만큼만) */
    private void give(Player p, Ability v) {
        List<ItemStack> l = new ArrayList<>(v.giveItems());
        if (v.kind == Kind.ACTIVE && v == act.get(p.getUniqueId()) && v.item != null && (v.item == org.bukkit.Material.IRON_INGOT || v.item == org.bukkit.Material.GOLD_INGOT))
            l.add(new ItemStack(v.item, 1));
        for (int i = 0; i < l.size(); i++) {
            ItemStack it = l.get(i);
            boolean tool = i == 0 && it.getAmount() == 1;
            int have = 0;
            for (ItemStack x : p.getInventory().getContents()) if (x != null && (x.getType() == it.getType() || tool && v.usesItem(x.getType()))) have += x.getAmount();
            if (it.getAmount() - have > 0) p.getInventory().addItem(new ItemStack(it.getType(), it.getAmount() - have));
        }
    }

    // ----- 흡수한 능력의 패시브 동작을 그대로 넘겨줌 -----
    @Override public void onShoot(Player p, EntityShootBowEvent e) { for (Ability a : all(p)) a.onShoot(p, e); }
    @Override public void onLand(Player p, Projectile pr, ProjectileHitEvent e) { for (Ability a : all(p)) a.onLand(p, pr, e); }
    @Override public void onShotDamage(Player p, Projectile pr, EntityDamageByEntityEvent e) { for (Ability a : all(p)) a.onShotDamage(p, pr, e); }
    @Override public void onFatal(Player p, EntityDamageEvent e) { for (Ability a : all(p)) { if (e.isCancelled()) return; a.onFatal(p, e); } } // 1.6.1: 하나가 살리면 나머지는 건너뜀
    @Override public void onEat(Player p) { for (Ability a : all(p)) a.onEat(p); }
    @Override public void onHunger(Player p, FoodLevelChangeEvent e) { for (Ability a : all(p)) a.onHunger(p, e); }
    @Override public void onMine(Player p, Block b) { for (Ability a : all(p)) a.onMine(p, b); }
    @Override public void onSecond(Player p, long sec) { for (Ability a : all(p)) a.onSecond(p, sec); }
    @Override public void onDamaged(Player p, EntityDamageEvent e) { for (Ability a : all(p)) a.onDamaged(p, e); }
    @Override public void onAttack(Player p, EntityDamageByEntityEvent e) { for (Ability a : all(p)) a.onAttack(p, e); }
    @Override public void onDealt(Player p, LivingEntity t, double d) { for (Ability a : all(p)) a.onDealt(p, t, d); }
    @Override public boolean cannotAttack(Player p) { for (Ability a : all(p)) if (a.cannotAttack(p)) return true; return false; }

    /** 흡수한 능력의 상시 효과 (여러 개면 높은 단계)·면역 */
    @Override
    public Map<PotionEffectType, Integer> constantFor(Player p) {
        Map<PotionEffectType, Integer> m = new HashMap<>();
        for (Ability a : all(p)) a.constantFor(p).forEach((t, lv) -> m.merge(t, lv, Math::max));
        return m;
    }
    @Override
    public Set<PotionEffectType> immuneFor(Player p) {
        Set<PotionEffectType> r = new HashSet<>();
        for (Ability a : all(p)) r.addAll(a.immuneFor(p));
        return r;
    }

    @Override
    public void reset(Player p) {
        for (PotionEffectType t : constantFor(p).keySet()) p.removePotionEffect(t);
        for (Ability a : all(p)) a.cleanup(p);
        act.remove(p.getUniqueId()); pas.remove(p.getUniqueId());
    }

    @Override
    public void forget(UUID u) {
        super.forget(u);
        // 1.3.1: 접속 중이면 바로 뒤 reset 에서 흡수한 능력까지 정리한 다음 목록을 지움 (여기서 먼저 지우면 흡수한 능력이 정리되지 않았음)
        Player p = org.bukkit.Bukkit.getPlayer(u);
        if (p == null || !p.isOnline()) { for (Ability a : allOf(u)) a.forget(u); act.remove(u); pas.remove(u); }
    }

    private List<Ability> allOf(UUID u) {
        List<Ability> l = new ArrayList<>();
        Ability a = act.get(u);
        if (a != null) l.add(a);
        l.addAll(pas.getOrDefault(u, List.of()));
        return l;
    }
}
