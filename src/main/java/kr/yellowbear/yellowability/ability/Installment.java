package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.*;

/** 할부 (S, 1.6.0): 받는 피해의 절반은 바로, 나머지 절반은 4초에 걸쳐 나눠 받음 (방어구 계산 뒤). 플레이어를 처치하면 남은 피해가 사라짐. 공허·/kill 은 나누지 않음 */
public class Installment extends Ability {
    private final Map<UUID, Deque<double[]>> bills = new HashMap<>();
    private final Map<UUID, UUID> lastBy = new HashMap<>();
    private static boolean paying;
    /** 1.6.3: 나눠 낸 피해를 받는 중인지 (다른 능력이 이 피해를 새 타격으로 보지 않게) */
    public static boolean paying() { return paying; }
    private boolean listening;

    public Installment() {
        super("installment", "할부", Grade.A, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "받는 피해의 절반을 4초에 걸쳐 나눠 받음\n- 절반은 바로 받음\n- 플레이어를 처치하면 남은 피해가 사라짐\n- 공허·/kill 피해는 나누지 않음", SAME);
        Fx.onClear(() -> { bills.clear(); lastBy.clear(); });
    }


    @Override
    public void onGain(Player p) {
        if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new org.bukkit.event.Listener() { @org.bukkit.event.EventHandler public void onDeath(org.bukkit.event.entity.PlayerDeathEvent e) { bills.remove(e.getEntity().getUniqueId()); } }, plugin()); }
        tick(10, q -> {
            Deque<double[]> d = bills.get(q.getUniqueId());
            if (d == null || d.isEmpty()) return;
            double now = 0;
            for (Iterator<double[]> it = d.iterator(); it.hasNext(); ) { double[] b = it.next(); now += b[0]; if (--b[1] <= 0) it.remove(); } // b = {한 번에 낼 피해, 남은 횟수}
            if (now <= 0 || q.isDead()) return;
            Player by = lastBy.containsKey(q.getUniqueId()) ? Bukkit.getPlayer(lastBy.get(q.getUniqueId())) : null;
            paying = true;
            try {
                q.setNoDamageTicks(0);
                if (by != null && by != q) q.damage(now, org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.MAGIC).withCausingEntity(by).withDirectEntity(by).build());
                else q.damage(now, org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.MAGIC).build());
            } finally { paying = false; }
        });
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (paying || e.isCancelled()) return;
        switch (e.getCause()) { case VOID, KILL, SUICIDE -> { return; } default -> {} }
        double fin = e.getFinalDamage();
        if (fin <= 0.05) return;
        if (e instanceof EntityDamageByEntityEvent d) {
            Entity src = d.getDamager();
            if (src instanceof Projectile pr && pr.getShooter() instanceof Entity s) src = s;
            if (src instanceof Player q) lastBy.put(p.getUniqueId(), q.getUniqueId());
        }
        e.setDamage(e.getDamage() * 0.5);
        bills.computeIfAbsent(p.getUniqueId(), k -> new ArrayDeque<>()).add(new double[]{fin * 0.5 / 8, 8}); // 0.5초마다 8번 = 4초
    }

    @Override
    public void onKill(Player p, Player victim) { bills.remove(p.getUniqueId()); }

    @Override
    public void reset(Player p) { bills.remove(p.getUniqueId()); lastBy.remove(p.getUniqueId()); }
}
