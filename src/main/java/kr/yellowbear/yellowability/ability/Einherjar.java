package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.GameListener;
import kr.yellowbear.yellowability.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 에인헤랴르 (L, 1.6.0): 죽으면 6초 동안 되살아나 계속 싸움. 체력 20으로 일어나 1초마다 3씩 줄어듦, 그동안 힘 I + 신속 I + 회복 불가.
 * 6초가 지나거나 체력이 다하면 정말로 죽음 (처치자는 처음 쓰러뜨린 사람)
 */
public class Einherjar extends Ability {
    static final int SEC = 6;
    record Last(long until, UUID killer) {}
    private final Map<UUID, Last> undead = new HashMap<>();

    public Einherjar() {
        super("einherjar", "에인헤랴르", Grade.L, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "죽으면 6초 동안 되살아나 계속 싸움\n- 체력 20으로 일어나 1초마다 3씩 줄어듦 (최대 체력이 20보다 적으면 최대 체력으로)\n- 그동안 힘 I + 신속 I, 회복 불가\n- 6초가 지나거나 체력이 다하면 정말로 죽음", SAME);
        Fx.onClear(undead::clear);
    }

    boolean fighting(Player p) { Last l = undead.get(p.getUniqueId()); return l != null && l.until() > System.currentTimeMillis(); }

    @Override
    public void onFatal(Player p, EntityDamageEvent e) {
        if (e.isCancelled()) return;
        if (undead.remove(p.getUniqueId()) != null) return; // 마지막 싸움 중이면 정말로 죽음 (1.6.1: 기록도 비움)
        Player k = GameListener.killer(p);
        e.setCancelled(true);
        undead.put(p.getUniqueId(), new Last(System.currentTimeMillis() + SEC * 1000L, k == null ? null : k.getUniqueId()));
        p.setHealth(Math.min(maxHealth(p), 20));
        p.setFireTicks(0);
        p.setNoDamageTicks(20);
        Fx.noHeal(p, SEC);
        buff(p, PotionEffectType.STRENGTH, SEC, 1);
        buff(p, PotionEffectType.SPEED, SEC, 1);
        Msg.send(p, "§6발할라로 가기 전 마지막 싸움! §7(" + SEC + "초)");
        p.getWorld().playSound(p.getLocation(), Sound.EVENT_RAID_HORN, 1f, 1.2f);
        long id = undead.get(p.getUniqueId()).until();
        for (int s = 1; s <= SEC; s++) {
            int sec = s;
            Bukkit.getScheduler().runTaskLater(plugin(), () -> {
                Last l = undead.get(p.getUniqueId());
                if (l == null || l.until() != id || !p.isOnline() || p.isDead()) return; // 나가 있으면 다시 들어올 때 onGain 이 처리
                p.getWorld().spawnParticle(Particle.SOUL, p.getLocation().add(0, 1, 0), 6, 0.3, 0.5, 0.3, 0.02);
                double h = p.getHealth() - 3;
                if (sec >= SEC || h <= 0) fall(p, l);
                else p.setHealth(h);
            }, s * 20L);
        }
    }

    /** 정말로 죽음 */
    private void fall(Player p, Last l) {
        undead.remove(p.getUniqueId()); // 1.6.1: 진짜 죽음 처리가 끝나면 비움 (다시 들어오거나 능력이 바뀌어도 살아남지 않게)
        Player k = l.killer() == null ? null : Bukkit.getPlayer(l.killer());
        if (k != null) GameListener.credit(p, k);
        Fx.allowHeal(p);
        p.setHealth(0);
    }

    @Override
    public void reset(Player p) {
        // 1.6.1: 마지막 싸움 중에 능력이 사라지면(도플갱어 복사 끝 등) 바로 진짜 죽음
        Last l = undead.remove(p.getUniqueId());
        if (l != null && p.isOnline() && !p.isDead() && plugin().game().fighting(p)) Bukkit.getScheduler().runTask(plugin(), () -> { if (p.isOnline() && !p.isDead()) fall(p, l); });
    }

    @Override
    public void onGain(Player p) {
        // 1.6.1: 마지막 싸움 중에 나갔다가 다시 들어오면 그대로 진짜 죽음. 진짜로 죽은 뒤 부활하면 다시 쓸 수 있음
        Last l = undead.get(p.getUniqueId());
        if (l != null && plugin().game().fighting(p)) { Bukkit.getScheduler().runTask(plugin(), () -> { if (p.isOnline() && !p.isDead()) fall(p, l); }); return; }
        undead.remove(p.getUniqueId());
    }
}
