package dev.nexus.gui;

import java.util.function.IntConsumer;

/** A clickable rectangle registered during rendering (immediate-mode GUI hit testing). */
final class Hit {
    interface Drag {
        void drag(double mx, double my, double dx, double dy);
    }

    final int x, y, w, h;
    final int clipTop, clipBottom;
    final IntConsumer click;
    final Drag drag;

    Hit(int x, int y, int w, int h, int clipTop, int clipBottom, IntConsumer click, Drag drag) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        this.clipTop = clipTop;
        this.clipBottom = clipBottom;
        this.click = click;
        this.drag = drag;
    }

    boolean contains(double mx, double my) {
        return mx >= x && mx < x + w && my >= y && my < y + h && my >= clipTop && my < clipBottom;
    }
}
