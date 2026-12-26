package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.YellowAbility;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.SlimeSplitEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 1.5.0: 좀비·슬라임 능력이 부른 몹. 주인·같은 팀·관전자·무적인 사람은 노리거나 때리지 않고, 햇빛에 타지 않으며,
 * 정한 시간이 지나면 사라짐 (능력을 잃거나 경기가 끝나면 Ability.track 으로 같이 사라짐). 떨어뜨리는 것·경험치 없음
 */
final class Minions implements Listener {
    /** 몹 → 주인 */
    record Own(UUID owner, Ability a) {}
    static final Map<UUID, Own> OWNER = new HashMap<>();
    private static boolean listening;

    static void listen() {
        if (listening) return;
        listening = true;
        Bukkit.getPluginManager().registerEvents(new Minions(), YellowAbility.get());
    }

    /** 몹 하나를 부하로 등록하고 sec 초 동안 가장 가까운 적을 쫓게 함 */
    static void own(Ability a, Player p, Mob m, int sec) {
        listen();
        OWNER.put(m.getUniqueId(), new Own(p.getUniqueId(), a));
        m.setPersistent(false);
        m.setRemoveWhenFarAway(false);
        m.setCanPickupItems(false);
        Bukkit.getScheduler().runTaskLater(YellowAbility.get(), () -> { OWNER.remove(m.getUniqueId()); m.remove(); }, sec * 20L); // 주인이 죽어도 시간이 되면 사라짐
        a.repeat(p, 10, sec * 2 + 1, i -> {
            if (i == sec * 2 || !m.isValid()) { OWNER.remove(m.getUniqueId()); m.remove(); return false; }
            LivingEntity best = null;
            double near = 25;
            for (LivingEntity e : a.enemies(p, m.getLocation(), 24)) {
                if (OWNER.containsKey(e.getUniqueId())) continue;
                double d = e.getLocation().distance(m.getLocation());
                if (d < near) { near = d; best = e; }
            }
            m.setTarget(best);
            return true;
        });
    }

    /**
     * 1.6.0: 플레이어 look 의 모습을 한 부하 (손오공 분신·헬 망자). look 이 null 이면 이름 없는 스티브.
     * NPC 를 못 쓰는 서버면 그 사람 머리를 쓴 좀비로 (오류 없이)
     */
    static org.bukkit.entity.Zombie likeness(Ability a, Player p, org.bukkit.Location at, Player look, String shown, double hp, double hit, int sec) {
        boolean[] ok = {false};
        org.bukkit.entity.Zombie z = a.track(p, at.getWorld().spawn(at, org.bukkit.entity.Zombie.class, m -> {
            m.setAdult();
            m.setCanBreakDoors(false);
            m.setSilent(true);
            m.getAttribute(org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH).setBaseValue(hp);
            m.setHealth(hp);
            m.getAttribute(org.bukkit.attribute.Attribute.GENERIC_ATTACK_DAMAGE).setBaseValue(hit);
            var sp = m.getAttribute(org.bukkit.attribute.Attribute.GENERIC_MOVEMENT_SPEED);
            if (sp != null) sp.setBaseValue(0.3);
            var eq = m.getEquipment();
            if (eq != null) { eq.clear(); eq.setHelmetDropChance(0); eq.setItemInMainHandDropChance(0); }
            ok[0] = YellowAbility.get().npc() != null && YellowAbility.get().npc().disguise(m, look, shown);
            if (!ok[0]) {
                m.setCustomName(shown);
                m.setCustomNameVisible(true);
                if (eq != null && look != null) {
                    org.bukkit.inventory.ItemStack head = new org.bukkit.inventory.ItemStack(org.bukkit.Material.PLAYER_HEAD);
                    if (head.getItemMeta() instanceof org.bukkit.inventory.meta.SkullMeta sm) { sm.setOwningPlayer(look); head.setItemMeta(sm); }
                    eq.setHelmet(head);
                }
            }
        }));
        if (ok[0]) z.addScoreboardTag("ya_likeness");
        own(a, p, z, sec);
        return z;
    }

    static int count(Player p) {
        int n = 0;
        for (Map.Entry<UUID, Own> e : OWNER.entrySet()) if (e.getValue().owner().equals(p.getUniqueId()) && Bukkit.getEntity(e.getKey()) instanceof Entity x && x.isValid()) n++;
        return n;
    }

    private static Player owner(Entity e) {
        Own o = OWNER.get(e.getUniqueId());
        return o == null ? null : Bukkit.getPlayer(o.owner());
    }

    @EventHandler(ignoreCancelled = true)
    public void onTarget(EntityTargetEvent e) {
        if (!OWNER.containsKey(e.getEntity().getUniqueId()) || e.getTarget() == null) return;
        Player p = owner(e.getEntity());
        if (p == null || OWNER.containsKey(e.getTarget().getUniqueId()) || !OWNER.get(e.getEntity().getUniqueId()).a().hostile(p, e.getTarget())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBite(EntityDamageByEntityEvent e) {
        if (!OWNER.containsKey(e.getDamager().getUniqueId())) return;
        Player p = owner(e.getDamager());
        if (p == null || OWNER.containsKey(e.getEntity().getUniqueId()) || !OWNER.get(e.getDamager().getUniqueId()).a().hostile(p, e.getEntity())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBurn(EntityCombustEvent e) { if (OWNER.containsKey(e.getEntity().getUniqueId()) && !(e instanceof org.bukkit.event.entity.EntityCombustByEntityEvent)) e.setCancelled(true); }

    /** 1.6.0: 모습을 바꾼 몹이 없어지면 모습 등록도 뺌 */
    @EventHandler
    public void onGone(org.bukkit.event.entity.EntityRemoveEvent e) {
        if (e.getEntity().getScoreboardTags().contains("ya_likeness") && YellowAbility.get().npc() != null) YellowAbility.get().npc().undisguise(e.getEntity());
    }

    @EventHandler
    public void onDeath(EntityDeathEvent e) {
        if (OWNER.remove(e.getEntity().getUniqueId()) == null) return;
        e.getDrops().clear();
        e.setDroppedExp(0);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSplit(SlimeSplitEvent e) { if (OWNER.containsKey(e.getEntity().getUniqueId())) e.setCancelled(true); }
}
