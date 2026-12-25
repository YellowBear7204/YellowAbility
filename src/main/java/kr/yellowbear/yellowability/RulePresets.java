package kr.yellowbear.yellowability;

import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 1.3.1 규칙 묶음 (/ya preset save|load|list|delete). presets.yml 에 게임 규칙만 이름별로 저장.
 * 경기장·시작 위치·최종 장소 위치·스폰·금지 목록·팀 지정·기록은 넣지 않음.
 */
public class RulePresets {
    /** 저장하는 설정 (구역이면 그 안 전부) */
    static final String[] KEYS = {
            "추첨", "무적사용", "무적시간", "시작위치흩어짐", "시작위치방식", "좌표알림", "좌표알림간격", "탈락자숨김", "탈락사용",
            "내구도무한", "킬로그", "종료이동", "인벤세이브", "나가기보호", "시간고정", "날씨고정", "게임시작때몹제거", "몹스폰막기",
            "배고픔고정사용", "배고픔고정", "자연회복", "팀전.기본사용", "팀전.팀당최대인원", "팀전.팀개수", "팀전.최소참가인원", "사망", "경기후",
            "옛날전투", "우클릭방패", "휩쓸기없음", "눈덩이넉백", "무기1_8피해", "방어1_8", "기본무장지급", "기본무장", "기본갑옷",
            "레벨지급", "시작레벨", "레벨지급물품", "자기장사용", "자기장보스바", "자기장레벨", "경기장.자기장피해", "경기장.자기장피해간격", "경기장.자기장밀치기세기",
            "최종구역.발동인원", "최종구역.크기", "스코어보드.사용", "카운트표시", "카운트초", "카운트위치"};

    private final YellowAbility plugin;
    private final File file;

    public RulePresets(YellowAbility plugin) { this.plugin = plugin; this.file = new File(plugin.getDataFolder(), "presets.yml"); }

    private YamlConfiguration data() { return YamlConfiguration.loadConfiguration(file); }

    /** 이름 (점은 YAML 경로라 · 로) */
    static String key(String name) { return name.trim().replace('.', '·'); }

    public List<String> names() { ConfigurationSection s = data().getConfigurationSection("묶음"); return s == null ? new ArrayList<>() : new ArrayList<>(s.getKeys(false)); }

    public boolean exists(String name) { return data().isConfigurationSection("묶음." + key(name)); }

    public boolean save(String name) {
        YamlConfiguration d = data(); FileConfiguration c = plugin.getConfig();
        String base = "묶음." + key(name) + ".";
        d.set("묶음." + key(name), null);
        for (String k : KEYS) if (c.contains(k)) d.set(base + k, c.isConfigurationSection(k) ? copy(c.getConfigurationSection(k)) : c.get(k));
        try { d.save(file); return true; } catch (IOException e) { plugin.getLogger().warning("규칙 묶음 저장 실패: " + e.getMessage()); return false; }
    }

    private static YamlConfiguration copy(ConfigurationSection s) { YamlConfiguration y = new YamlConfiguration(); for (String k : s.getKeys(true)) if (!s.isConfigurationSection(k)) y.set(k, s.get(k)); return y; }

    /** 불러오기: 묶음에 있는 키만 바꿈. 바꾼 항목 수, 없으면 -1 */
    public int load(String name) {
        ConfigurationSection p = data().getConfigurationSection("묶음." + key(name));
        if (p == null) return -1;
        FileConfiguration c = plugin.getConfig(); int n = 0;
        for (String k : KEYS) {
            if (!p.contains(k)) continue;
            if (p.isConfigurationSection(k)) { c.set(k, null); ConfigurationSection s = p.getConfigurationSection(k); for (String sub : s.getKeys(true)) if (!s.isConfigurationSection(sub)) c.set(k + "." + sub, s.get(sub)); }
            else c.set(k, p.get(k));
            n++;
        }
        plugin.saveConfig();
        return n;
    }

    public boolean delete(String name) {
        YamlConfiguration d = data();
        if (!d.isConfigurationSection("묶음." + key(name))) return false;
        d.set("묶음." + key(name), null);
        try { d.save(file); return true; } catch (IOException e) { return false; }
    }

    public void list(CommandSender to) {
        List<String> l = names();
        if (l.isEmpty()) { Msg.send(to, "§7저장한 규칙 묶음이 없어요. §f/ya preset save <이름>"); return; }
        Msg.send(to, "§6규칙 묶음 " + l.size() + "개: §f" + String.join(", ", l));
    }
}
