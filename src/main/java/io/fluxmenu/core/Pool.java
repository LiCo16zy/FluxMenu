package io.fluxmenu.core;

/** 平台渲染层（Paper 用 TextDisplay 实现）。core 不关心实体。 */
public interface Pool {
    void beginFrame();
    void endFrame();
    void destroy();
    void draw(Command command);
}