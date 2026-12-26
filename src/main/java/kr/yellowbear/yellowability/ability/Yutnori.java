package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.concurrent.ThreadLocalRandom;

/** 윷놀이 (A, 1.6.0): 철괴 우클릭 = 윷을 던져 바라보는 적(12칸)에게 피해 (도 3 25% / 개 5 37.5% / 걸 7 25% / 윷 9 6.25% / 모 11 6.25%). 윷·모면 쿨타임 없이 한 번 더 */
public class Yutnori extends Ability {
    public Yutnori() {
        super("yutnori", "윷놀이", Grade.A, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 20, 0,
                "윷을 던져 나온 만큼 바라보는 적에게 피해를 줌 (최대 12칸)\n- 도: 피해 3 (25%)\n- 개: 피해 5 (37.5%)\n- 걸: 피해 7 (25%)\n- 윷: 피해 9, 모: 피해 11 (각 6.25%)\n- 윷·모가 나오면 쿨타임 없이 한 번 더",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 12);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        // 윷가락 4개의 등(평평한 면)이 나올 확률 1/2 → 등 개수 1·2·3·4·0 = 도·개·걸·윷·모
        int up = 0;
        for (int i = 0; i < 4; i++) if (ThreadLocalRandom.current().nextBoolean()) up++;
        String[] name = {"모", "도", "개", "걸", "윷"};
        int[] dmg = {11, 3, 5, 7, 9};
        hurt(p, t, dmg[up]);
        Msg.send(p, "§e" + name[up] + "§f! 피해 " + dmg[up] + (up == 0 || up == 4 ? " §a(한 번 더!)" : ""));
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BAMBOO_WOOD_HIT, 1.5f, 1.2f);
        if (up == 0 || up == 4) Bukkit.getScheduler().runTask(plugin(), () -> plugin().abilities().setReady(p, 0));
        return true;
    }
}
