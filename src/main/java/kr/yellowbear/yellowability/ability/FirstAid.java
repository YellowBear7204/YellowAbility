package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/** 응급처치 (F): 자신 또는 때린 플레이어 체력 회복 (때리지 않고 치료만) */
public class FirstAid extends Ability {
    private static boolean listening;

    public FirstAid() {
        super("firstaid", "응급처치", Grade.F, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 30, 0,
                "철괴 우클릭: 내 체력 4 회복\n철괴로 플레이어 좌클릭: 그 플레이어 체력 4 회복\n- 피해 없음, 적·같은 팀 모두 됨\n- 체력이 가득하면 쓸 수 없음\n- 두 기술은 쿨타임을 함께 씀", null);
    }

    @Override
    public boolean triggers(Trigger how) { return how == Trigger.RIGHT_CLICK || how == Trigger.HIT; }

    @Override
    public String usage() { return "철괴 우클릭 / 철괴로 플레이어 좌클릭"; }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Player who = target instanceof Player q && q != p ? q : null;
        if (target != null && who == null) return false; // 플레이어가 아닌 대상은 아무 일 없음
        Player to = who != null ? who : p;
        if (to.getHealth() >= maxHealth(to)) return fail(p, who != null ? who.getName() + "님 체력이 이미 가득해요" : "체력이 이미 가득해요");
        heal(to, 4);
        to.getWorld().spawnParticle(Particle.HEART, to.getLocation().add(0, 1.5, 0), 6, 0.4, 0.4, 0.4, 0);
        to.getWorld().playSound(to.getLocation(), Sound.ITEM_ARMOR_EQUIP_LEATHER, 1f, 1.2f);
        if (who != null) { bar(p, "§a" + who.getName() + "님 체력 4 회복"); bar(who, "§a" + p.getName() + "님이 체력 4를 회복해 줬어요"); }
        return true;
    }

    private static void bar(Player p, String s) { p.spigot().sendMessage(net.md_5.bungee.api.ChatMessageType.ACTION_BAR, net.md_5.bungee.api.chat.TextComponent.fromLegacyText(s)); }

    @Override
    public void onSecond(Player p, long sec) {
        if (listening) return;
        listening = true;
        Bukkit.getPluginManager().registerEvents(new Touch(), plugin());
    }

    /** 철괴로 플레이어를 때리면: 피해 없이 치료 (적·같은 팀 상관없이) */
    final class Touch implements Listener {
        @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = false)
        public void onHit(EntityDamageByEntityEvent e) {
            if (!(e.getDamager() instanceof Player p) || !(e.getEntity() instanceof Player t) || dealing()) return;
            if (e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK && e.getCause() != EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK) return;
            if (plugin().abilities().skillOf(p) != FirstAid.this || p.getInventory().getItemInMainHand().getType() != Material.IRON_INGOT) return;
            if (!plugin().game().canUseAbility(p)) return;
            e.setCancelled(true); // 때리지 않음
            if (e.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK) plugin().abilities().tryUse(p, Trigger.HIT, t, null);
        }
    }
}
