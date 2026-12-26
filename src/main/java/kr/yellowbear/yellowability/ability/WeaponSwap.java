package kr.yellowbear.yellowability.ability;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 무기 교체술 (A, 1.6.0): 바로 앞 타격과 다른 종류의 무기로 때리면 피해 +3 (검·도끼·삼지창·철퇴·맨손) */
public class WeaponSwap extends Ability {
    private final Map<UUID, String> last = new HashMap<>();

    public WeaponSwap() {
        super("weaponswap", "무기 교체술", Grade.A, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "바로 앞 타격과 다른 종류의 무기로 때리면 피해 +3\n- 검·도끼·삼지창·철퇴·맨손이 서로 다른 종류", SAME);
    }

    static String kind(Material m) {
        String n = m.name();
        if (m.isAir()) return "hand";
        if (n.endsWith("_SWORD")) return "sword";
        if (n.endsWith("_AXE")) return "axe";
        if (m == Material.TRIDENT) return "trident";
        if (m == Material.MACE) return "mace";
        return "other";
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        String k = kind(p.getInventory().getItemInMainHand().getType());
        String was = last.put(p.getUniqueId(), k);
        if (was != null && !was.equals(k) && !k.equals("other") && !was.equals("other")) e.setDamage(e.getDamage() + 3);
    }

    @Override
    public void reset(Player p) { last.remove(p.getUniqueId()); }
}
