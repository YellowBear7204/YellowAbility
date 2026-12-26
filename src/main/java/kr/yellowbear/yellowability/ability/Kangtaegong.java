package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

/** 강태공 (A, 1.6.0): 낚싯대로 낚은 적(25칸)을 내 앞까지 끌어옴: 피해 3 + 구속 I 2초. 빗나가면 쿨타임 안 돎. 패시브: 물속에서 숨 쉴 수 있음. 낚싯대 1 */
public class Kangtaegong extends Ability {
    private static boolean listening;

    public Kangtaegong() {
        super("kangtaegong", "강태공", Grade.A, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 12, Material.FISHING_ROD,
                "낚싯대로 낚은 적을 내 앞까지 끌어옴 (최대 25칸)\n- 끌려온 적: 피해 3 + 구속 I 2초\n- 빗나가면 쿨타임이 돌지 않음",
                "물속에서 숨 쉴 수 있음");
    }

    /** 우클릭(던지기)만으로는 아무것도 안 함: 낚았을 때 PlayerFishEvent 에서 발동 */
    @Override
    public boolean use(Player p, LivingEntity target, org.bukkit.event.entity.EntityDamageByEntityEvent hit) { return false; }

    @Override
    public String usage() { return "낚싯대로 적을 낚기"; }

    @Override
    public List<ItemStack> giveItems() { return new ArrayList<>(List.of(new ItemStack(Material.FISHING_ROD))); }

    @Override
    public void onGain(Player p) {
        if (listening) return;
        listening = true;
        Bukkit.getPluginManager().registerEvents(new Listener() {
            @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
            public void onFish(PlayerFishEvent e) {
                Player q = e.getPlayer();
                if (e.getState() != PlayerFishEvent.State.CAUGHT_ENTITY || !(e.getCaught() instanceof LivingEntity t)) return;
                if (plugin().abilities().skillOf(q) != Kangtaegong.this || !plugin().game().canUseAbility(q) || plugin().abilities().muted(q)) return;
                if (!hostile(q, t) || t.getWorld() != q.getWorld() || t.getLocation().distanceSquared(q.getLocation()) > 625) return;
                long left = plugin().abilities().cooldownLeft(q);
                if (left > 0) { kr.yellowbear.yellowability.Msg.bar(q, "§c쿨타임 " + left + "초 남음"); return; }
                Vector d = q.getLocation().toVector().subtract(t.getLocation().toVector());
                double len = d.length();
                if (len > 1.5) shove(q, t, d.normalize().multiply(Math.min(3.2, 0.35 + len * 0.16)).setY(0.35 + Math.min(0.4, len * 0.02)));
                hurt(q, t, 3);
                effect(t, PotionEffectType.SLOWNESS, 2, 1);
                q.getWorld().playSound(q.getLocation(), Sound.ENTITY_FISHING_BOBBER_RETRIEVE, 1.5f, 0.6f);
                plugin().abilities().restartCooldown(q);
                kr.yellowbear.yellowability.Msg.bar(q, "§b" + name() + " §f사용! §7(쿨타임 " + cooldown + "초)");
                Ability.announceUse(q, Kangtaegong.this);
            }
        }, plugin());
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { if (e.getCause() == EntityDamageEvent.DamageCause.DROWNING) { e.setCancelled(true); p.setRemainingAir(p.getMaximumAir()); } }
}
