package kr.yellowbear.yellowability;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.*;

/**
 * 서버가 경기 중 강제로 꺼졌을 때(정전·크래시)를 위한 보관 파일(경기중.yml).
 * 경기 전 자기장 값과 플레이어 인벤토리를 적어 두었다가, 정상 종료하면 지우고 남아 있으면 다음 실행 때 되돌림.
 */
public class CrashGuard {
    private final YellowAbility plugin;
    private final File file;
    private final YamlConfiguration data;

    public CrashGuard(YellowAbility plugin) {
        this.plugin = plugin;
        file = new File(plugin.getDataFolder(), "경기중.yml");
        data = YamlConfiguration.loadConfiguration(file);
    }

    public void putPlayer(UUID id, ItemStack[] contents, ItemStack[] armor, ItemStack offhand, int level, float exp, GameMode mode) {
        String k = "플레이어." + id + ".";
        data.set(k + "게임모드", mode == null ? null : mode.name()); // 1.6.4: 원래 게임 모드도 돌려줌
        data.set(k + "가방", Arrays.asList(contents));
        data.set(k + "갑옷", Arrays.asList(armor));
        data.set(k + "왼손", offhand);
        data.set(k + "레벨", level);
        data.set(k + "경험치", (double) exp);
    }

    public void removePlayer(UUID id) { data.set("플레이어." + id, null); }
    /** 1.6.8: 능력 써 보기로 맡긴 것 (서버가 튕긴 뒤에도 설정과 상관없이 원래 인벤토리를 돌려주고, 스폰으로 옮기지 않음) */
    public void markTrial(UUID id) { data.set("플레이어." + id + ".써보기", true); }
    public boolean isTrial(UUID id) { return data.getBoolean("플레이어." + id + ".써보기"); }

    /** 지난 경기가 강제로 끊겨 못 돌려준 인벤토리가 있으면 돌려줌 */
    public boolean giveBack(Player p) {
        ConfigurationSection s = data.getConfigurationSection("플레이어." + p.getUniqueId());
        if (s == null) return false;
        GameMode m = GameMode.SURVIVAL;
        try { if (s.getString("게임모드") != null) m = GameMode.valueOf(s.getString("게임모드")); } catch (IllegalArgumentException ignored) {}
        p.setGameMode(m); // 1.6.4: 경기 전 게임 모드로 (예전 파일에는 없어서 서바이벌)
        for (var ef : p.getActivePotionEffects()) p.removePotionEffect(ef.getType()); // 1.6.3: 경기 중에 나가 있던 사람에게 능력 효과·불이 남지 않게
        p.setFireTicks(0);
        var mh = p.getAttribute(org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH);
        if (mh != null && !p.isDead()) p.setHealth(Math.min(mh.getValue(), 20));
        boolean trial = s.getBoolean("써보기"); // 1.6.8
        if (trial || plugin.getConfig().getBoolean("경기후.원래인벤토리돌려주기", true)) {
            var inv = p.getInventory();
            inv.clear();
            inv.setStorageContents(items(s.getList("가방"), inv.getStorageContents().length));
            inv.setArmorContents(items(s.getList("갑옷"), 4));
            inv.setItemInOffHand(s.getItemStack("왼손"));
            p.setLevel(s.getInt("레벨")); p.setExp((float) s.getDouble("경험치"));
        } else p.getInventory().clear(); // 1.6.5: 보통 끝날 때처럼 경기 무장을 비움
        if (!trial) p.teleport(ArenaManager.safeSpawn(Bukkit.getWorlds().get(0)));
        removePlayer(p.getUniqueId());
        save();
        return true;
    }

    private static ItemStack[] items(List<?> l, int size) {
        ItemStack[] r = new ItemStack[size];
        if (l != null) for (int i = 0; i < Math.min(size, l.size()); i++) if (l.get(i) instanceof ItemStack is) r[i] = is;
        return r;
    }

    public void putBorder(World w) {
        WorldBorder b = w.getWorldBorder();
        data.set("자기장.월드", w.getName());
        data.set("자기장.x", b.getCenter().getX()); data.set("자기장.z", b.getCenter().getZ());
        data.set("자기장.크기", b.getSize()); data.set("자기장.피해", b.getDamageAmount());
        data.set("자기장.여유", b.getDamageBuffer()); data.set("자기장.경고", b.getWarningDistance());
        save();
    }

    public void removeBorder() { data.set("자기장", null); save(); }

    public void restoreBorder() {
        World w = Bukkit.getWorld(data.getString("자기장.월드", ""));
        if (w == null) return;
        WorldBorder b = w.getWorldBorder();
        b.setCenter(data.getDouble("자기장.x"), data.getDouble("자기장.z"));
        b.setSize(data.getDouble("자기장.크기")); b.setDamageAmount(data.getDouble("자기장.피해"));
        b.setDamageBuffer(data.getDouble("자기장.여유")); b.setWarningDistance(data.getInt("자기장.경고"));
        removeBorder();
        plugin.getLogger().info("지난 경기에서 못 되돌린 자기장을 원래대로 돌렸어요.");
    }

    public void save() {
        ConfigurationSection s = data.getConfigurationSection("플레이어");
        if (!data.contains("자기장") && (s == null || s.getKeys(false).isEmpty())) { file.delete(); return; }
        try { data.save(file); } catch (IOException e) { plugin.getLogger().warning("경기중.yml 저장 실패: " + e.getMessage()); }
    }
}
