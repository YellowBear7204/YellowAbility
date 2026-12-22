package kr.yellowbear.yellowability.ability;

/** 효과 방식: 자동으로 걸림, 직접 켜고 끔, 쓰는 순간 끝남, 얼마 동안 이어짐 */
public enum Effect {
    AUTO("자동"), MANUAL("수동"), INSTANT("즉발"), LASTING("지속");

    public final String label;
    Effect(String label) { this.label = label; }
}
