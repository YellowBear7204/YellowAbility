package kr.yellowbear.yellowability.ability;

/** 능력 발동 방식 (해당 아이템을 손에 든 상태) */
public enum Trigger {
    HIT("타격"), LEFT_CLICK("좌클릭"), RIGHT_CLICK("우클릭"), BOW_SHOOT("발사");
    public final String label;
    Trigger(String label) { this.label = label; }
}
