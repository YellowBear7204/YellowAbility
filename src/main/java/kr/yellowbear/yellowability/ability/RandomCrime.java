package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.TranslatableComponent;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** 묻지마 범죄 (B): 무작위 상대 한 명에게 무작위 결과 (1.1.0) */
public class RandomCrime extends Ability {
    /** 바꾸기 쉬운 수치. 확률은 합이 100 */
    static final int STEAL = 55, HIT = 30, TNT = 14, KILL = 1;
    static final double DAMAGE = 8;
    static final int TNT_FUSE = 40;      // 틱 (2초)
    static final double NAUSEA_SEC = 15; // 1.3.1
    static final Random rnd = new Random();
    /** 시험용 숨은 설정 '시험용묻지마굴림'(0~99)이 있으면 확률 굴림 대신 씀 (config.yml 에는 없음) */
    static int roll() { int f = kr.yellowbear.yellowability.YellowAbility.get().getConfig().getInt("시험용묻지마굴림", -1); return f >= 0 && f < 100 ? f : rnd.nextInt(100); }
    /** 굴림 값(0~99) → 0 뺏기, 1 피해, 2 TNT, 3 즉사 */
    public static int outcome(int r) { return r < STEAL ? 0 : r < STEAL + HIT ? 1 : r < STEAL + HIT + TNT ? 2 : 3; }

    public RandomCrime() {
        super("randomcrime", "묻지마 범죄", Grade.C, Kind.ACTIVE, Effect.INSTANT, Trigger.LEFT_CLICK, 70, 0,
                "무작위 적 한 명에게 묻지마 범죄를 일으킴\n- 대상: 살아 있는 다른 플레이어 (같은 팀 제외)\n- " + STEAL + "% 아이템 뺏기(철괴·금괴 제외), " + HIT + "% 피해 " + (int) DAMAGE + "\n- " + TNT + "% 불붙은 TNT(" + TNT_FUSE / 20 + "초 뒤 터짐), " + KILL + "% 즉사\n- 나: 멀미 " + (int) NAUSEA_SEC + "초", null);
    }

    @Override
    public boolean use(Player p, LivingEntity clicked, EntityDamageByEntityEvent hit) {
        List<Player> l = new ArrayList<>();
        for (Player q : plugin().game().alivePlayers()) if (q != p && hostile(p, q)) l.add(q);
        if (l.isEmpty()) return fail(p, "묻지마 범죄를 일으킬 상대가 없어요");
        Player t = l.get(rnd.nextInt(l.size()));
        buff(p, PotionEffectType.NAUSEA, NAUSEA_SEC, 1); // 1.3.1: 능력이 바뀌거나 게임이 끝나면 멀미도 같이 없어짐
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WITCH_CELEBRATE, 1f, 0.8f);
        int o = outcome(roll());
        Msg.send(t, "§c누군가에게 묻지마 범죄를 당했습니다!");
        t.playSound(t.getLocation(), Sound.ENTITY_WITCH_CELEBRATE, 1f, 0.8f);
        String head = Msg.PREFIX + "§a" + t.getName() + "§f님에게 묻지마 범죄! §7(";
        if (o == 0) steal(p, t, head);
        else if (o == 1) { hurt(p, t, DAMAGE); Msg.send(p, "§a" + t.getName() + "§f님에게 묻지마 범죄! §7(피해 8)"); }
        else if (o == 2) {
            TNTPrimed b = track(p, t.getWorld().spawn(t.getLocation(), TNTPrimed.class));
            b.setSource(p);
            b.setFuseTicks(TNT_FUSE);
            Msg.send(p, "§a" + t.getName() + "§f님에게 묻지마 범죄! §7(불붙은 TNT)");
        } else {
            hurt(p, t, 100000);
            Msg.send(p, "§a" + t.getName() + "§f님에게 묻지마 범죄! §7(즉사)");
        }
        return true;
    }

    private void steal(Player p, Player t, String head) {
        ItemStack[] inv = t.getInventory().getStorageContents(); // 갑옷·왼손 제외
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < inv.length; i++) if (inv[i] != null && !inv[i].getType().isAir() && inv[i].getType() != org.bukkit.Material.IRON_INGOT && inv[i].getType() != org.bukkit.Material.GOLD_INGOT && !kr.yellowbear.yellowability.BoundItems.bound(inv[i])) slots.add(i); // 1.6.5: 능력에 쓰는 철괴·금괴와 묶인 아이템은 뺏지 않음 (예전엔 철괴 64개를 통째로 뺏겨 능력을 못 썼음)
        if (slots.isEmpty()) { Msg.send(p, "§a" + t.getName() + "§f님에게 묻지마 범죄! §7(뺏을 아이템 없음)"); return; }
        int s = slots.get(rnd.nextInt(slots.size()));
        ItemStack it = inv[s];
        t.getInventory().setItem(s, null);
        for (ItemStack left : p.getInventory().addItem(it.clone()).values()) p.getWorld().dropItem(p.getLocation(), left);
        List<BaseComponent> m = new ArrayList<>(List.of(TextComponent.fromLegacyText(head + "아이템 뺏기: ")));
        TranslatableComponent name = new TranslatableComponent(it.getType().getTranslationKey());
        name.setColor(net.md_5.bungee.api.ChatColor.GRAY);
        m.add(name);
        m.addAll(List.of(TextComponent.fromLegacyText("§7 " + it.getAmount() + "개)")));
        p.spigot().sendMessage(m.toArray(new BaseComponent[0]));
    }
}
