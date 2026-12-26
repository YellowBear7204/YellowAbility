package kr.yellowbear.yellowability.ability;

import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 거인 사냥꾼 (SS, 1.6.0): 나보다 능력 등급이 높은 플레이어에게 주는 피해 +3, 3단계 이상 높으면 +5 (근접·화살) */
public class GiantSlayer extends Ability {
    public GiantSlayer() {
        super("giantslayer", "거인 사냥꾼", Grade.SS, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "나보다 능력 등급이 높은 플레이어에게 주는 피해 +3", SAME);
    }

    double extra(Player p, org.bukkit.entity.Entity t) {
        if (!(t instanceof Player q)) return 0;
        Ability a = plugin().abilities().of(q);
        if (a == null) return 0;
        int up = grade.ordinal() - a.grade.ordinal();
        return up >= 1 ? 3 : 0; // 1.6.3: SS 라 3단계 위(+5)는 없음 → 설명도 +3 만
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { e.setDamage(e.getDamage() + extra(p, e.getEntity())); }

    @Override
    public void onShotDamage(Player p, Projectile proj, EntityDamageByEntityEvent e) { e.setDamage(e.getDamage() + extra(p, e.getEntity())); }
}
