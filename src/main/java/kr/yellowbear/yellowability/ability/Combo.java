package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 복서 (B): 근접 피해 4 고정, 맨손이면 맞은 상대 무적 시간 없이 바로바로 */
public class Combo extends Ability {
    public Combo() {
        super("boxer", "복서", Grade.B, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "근접 타격 피해가 무엇으로 치든 늘 2 (맨손·검·도끼 모두, 힘·날카로움·치명타도 무시, 갑옷은 평소대로). 맨손으로 때리면 딜레이 없이 클릭할 때마다 바로 피해가 들어감", SAME);
    }

    @Override
    public String usage() { return "맨손 타격 (자동)"; }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        e.setDamage(2); // 1.0.1: 4 → 2
        if (p.getInventory().getItemInMainHand().getType() == Material.AIR && e.getEntity() instanceof LivingEntity t)
            Bukkit.getScheduler().runTask(plugin(), () -> { if (!t.isDead()) t.setNoDamageTicks(0); }); // 맨손: 피격 무적 없음
    }
}
