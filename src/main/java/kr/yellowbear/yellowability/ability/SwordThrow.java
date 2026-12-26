package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 검 던지기 (A, 1.6.0): 철괴 우클릭 = 핫바에서 가장 센 검을 던짐 (최대 20칸), 처음 맞은 적 그 검 피해의 1.5배.
 * 검은 3초 뒤 같은 칸으로 돌아옴 (그동안 손에 없음). 검이 없으면 못 씀 (쿨타임 안 돎). 나가거나 죽어도 없어지거나 늘지 않음
 */
public class SwordThrow extends Ability {
    record Away(ItemStack item, int slot) {}
    static final Map<UUID, Away> AWAY = new HashMap<>();
    private static boolean listening;

    public SwordThrow() {
        super("swordthrow", "검 던지기", Grade.A, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 15, 0,
                "들고 있는 검을 던짐 (최대 20칸)\n- 처음 맞은 적: 그 검 피해의 1.5배\n- 검은 3초 뒤 손으로 돌아옴 (그동안 손에 없음)\n- 핫바에서 가장 센 검을 던지고, 검이 없으면 쓸 수 없음",
                null);
        Fx.onClear(AWAY::clear); // 경기가 끝나면 인벤토리를 비우므로 돌려주지 않음 (늘지 않게)
    }

    @Override
    public void onGain(Player p) { if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Keep(), plugin()); } }

    static void giveBack(Player p) {
        Away a = AWAY.remove(p.getUniqueId());
        if (a == null) return;
        ItemStack at = p.getInventory().getItem(a.slot());
        if (at == null || at.getType().isAir()) p.getInventory().setItem(a.slot(), a.item());
        else for (ItemStack left : p.getInventory().addItem(a.item()).values()) p.getWorld().dropItem(p.getLocation(), left);
        p.playSound(p.getLocation(), Sound.ITEM_TRIDENT_RETURN, 1f, 1.2f);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        if (AWAY.containsKey(p.getUniqueId())) return fail(p, "던진 검이 아직 돌아오지 않았어요");
        int best = -1; double power = 0;
        for (int i = 0; i < 9; i++) { ItemStack it = p.getInventory().getItem(i); double v = it == null ? 0 : DualWield.sword(it.getType()); if (v > power) { power = v; best = i; } }
        if (best < 0) return fail(p, "핫바에 검이 없어요");
        ItemStack sword = p.getInventory().getItem(best).clone();
        p.getInventory().setItem(best, null);
        AWAY.put(p.getUniqueId(), new Away(sword, best));
        double dmg = power * 1.5;
        Vector dir = p.getEyeLocation().getDirection().normalize();
        ItemDisplay fly = p.getWorld().spawn(p.getEyeLocation(), ItemDisplay.class, d -> { d.setItemStack(sword.clone()); d.setPersistent(false); d.setTeleportDuration(1); });
        track(p, fly);
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_TRIDENT_THROW, 1.5f, 1.2f);
        Bukkit.getScheduler().runTaskLater(plugin(), () -> { if (fly.isValid()) fly.remove(); }, 40L);
        Bukkit.getScheduler().runTaskLater(plugin(), () -> {
            Player q = Bukkit.getPlayer(p.getUniqueId());
            if (q == null) return; // 나가 있으면 들어올 때
            if (!q.isDead()) { giveBack(q); return; }
            int[] n = {0};
            Bukkit.getScheduler().runTaskTimer(plugin(), t -> { if (!AWAY.containsKey(q.getUniqueId()) || ++n[0] > 120) { t.cancel(); return; } if (q.isOnline() && !q.isDead()) { giveBack(q); t.cancel(); } }, 10L, 10L);
        }, 60L);
        double[] went = {0};
        repeat(p, 1, 20, i -> {
            if (!fly.isValid()) return false;
            Location next = fly.getLocation().add(dir.clone().multiply(1.2));
            went[0] += 1.2;
            if (!next.getBlock().isPassable() || went[0] > 20) { fly.remove(); return false; }
            fly.teleport(next);
            next.getWorld().spawnParticle(Particle.SWEEP_ATTACK, next, 1);
            for (LivingEntity t : enemies(p, next, 2.5)) if (t.getBoundingBox().expand(0.35).contains(next.toVector())) { hurt(p, t, dmg); fly.remove(); return false; } // 1.6.0: 발 위치가 아니라 몸에 닿았는지
            return true;
        });
        return true;
    }

    static final class Keep implements Listener {
        @EventHandler
        public void onQuit(PlayerQuitEvent e) { giveBack(e.getPlayer()); }

        @EventHandler
        public void onJoin(PlayerJoinEvent e) { giveBack(e.getPlayer()); }
    }
}
