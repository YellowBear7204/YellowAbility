package kr.yellowbear.yellowability.ability;

/** 능력 종류: 직접 쓰는 능력인지, 가지고만 있으면 되는 능력인지 */
public enum Kind {
    ACTIVE("액티브"), PASSIVE("패시브");

    public final String label;
    Kind(String label) { this.label = label; }
}
