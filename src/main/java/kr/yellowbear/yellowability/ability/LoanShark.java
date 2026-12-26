package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.*;

/** 사채업자 (A, 1.6.0): 철괴 우클릭 = 바라보는 적(12칸)에게 체력 4를 억지로 빌려줌 (바로 회복). 12초 뒤 피해 9 (방어구 무시). 그 안에 나를 5번 때리면 빚이 사라짐. 빚진 적에게는 다시 못 빌려줌 */
public class LoanShark extends Ability {
    static final class Loan { final UUID lender; int paid; Loan(UUID l) { lender = l; } }
    static final Map<UUID, Loan> DEBT = new HashMap<>();
    private static boolean listening;

    public LoanShark() {
        super("loanshark", "사채업자", Grade.A, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 30, 0,
                "바라보는 적에게 체력 4를 억지로 빌려줌 (최대 12칸)\n- 적: 바로 체력 4 회복\n- 12초 뒤 적: 피해 9 (방어구 무시)\n- 그 안에 나를 5번 때리면 빚이 사라짐\n- 빚진 적에게는 다시 빌려줄 수 없음",
                null);
    }

    @Override
    public void onGain(Player p) {
        if (listening) return;
        listening = true;
        Fx.onClear(DEBT::clear);
        Bukkit.getPluginManager().registerEvents(new Listener() {
            @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
            public void onHit(EntityDamageByEntityEvent e) {
                if (DEBT.isEmpty() || !(e.getDamager() instanceof Player q)) return;
                Loan l = DEBT.get(q.getUniqueId());
                if (l == null || !e.getEntity().getUniqueId().equals(l.lender)) return;
                if (++l.paid >= 5) { DEBT.remove(q.getUniqueId()); Msg.bar(q, "§a빚을 다 갚았어요!"); q.playSound(q.getLocation(), Sound.ENTITY_VILLAGER_YES, 1f, 1f); }
                else Msg.bar(q, "§e빚 갚는 중 " + l.paid + "/5");
            }
        }, plugin());
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 12);
        if (!(t instanceof Player q)) return fail(p, "바라보는 적 플레이어가 없어요");
        if (DEBT.containsKey(q.getUniqueId())) return fail(p, "그 적은 이미 빚이 있어요");
        Loan l = new Loan(p.getUniqueId());
        DEBT.put(q.getUniqueId(), l);
        heal(q, 4);
        q.playSound(q.getLocation(), Sound.ENTITY_VILLAGER_TRADE, 1f, 0.8f);
        Msg.send(q, "§c" + p.getName() + "님에게 체력 4를 빌렸어요. 12초 안에 그 사람을 5번 때려 갚지 않으면 피해 9!");
        Bukkit.getScheduler().runTaskLater(plugin(), () -> {
            if (DEBT.get(q.getUniqueId()) != l) return;
            DEBT.remove(q.getUniqueId());
            if (!p.isOnline() || !q.isOnline() || q.isDead()) return;
            hurtPierce(p, q, 9);
            q.getWorld().playSound(q.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.5f, 0.6f);
        }, 240L);
        return true;
    }

    @Override
    public void reset(Player p) { DEBT.values().removeIf(l -> l.lender.equals(p.getUniqueId())); }
}
