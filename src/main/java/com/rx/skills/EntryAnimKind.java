package com.rx.skills;

/** 入场动画类型（由 EntryAnims 移植，服务端只发送序号，客户端绘制）。 */
public enum EntryAnimKind {
    CHAOS("chaos", "neoncmrx.entryanim.kind.chaos"),
    GOC("goc", "neoncmrx.entryanim.kind.goc");

    private final String id;
    private final String translationKey;

    EntryAnimKind(String id, String translationKey) {
        this.id = id;
        this.translationKey = translationKey;
    }

    public String id() {
        return id;
    }

    public String translationKey() {
        return translationKey;
    }

    public static EntryAnimKind byAction(int action) {
        EntryAnimKind[] values = values();
        return action >= 0 && action < values.length ? values[action] : null;
    }
}
