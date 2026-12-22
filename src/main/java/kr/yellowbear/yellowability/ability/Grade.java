package kr.yellowbear.yellowability.ability;

/** 능력 등급 (높은 순). 표시용이며 추첨 확률에는 영향 없음 */
public enum Grade {
    GOD("§6§lG§d§lO§6§lD"), L("§6§lL"), SS("§7§lSS"), S("§8§lS"), A("§c§lA"), B("§a§lB"), C("§e§lC"), F("§f§lF");
    public final String label;
    Grade(String label) { this.label = label; }
}
