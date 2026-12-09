package com.unkclient.ui;

import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;

/** Vanilla's slider for a whole number, snapped to a step. */
public class IntSlider extends SliderWidget {
    private final int min;
    private final int max;
    private final int step;
    private final IntConsumer onChange;
    private final IntFunction<String> label;
    private int current;

    public IntSlider(int x, int y, int w, int h, int min, int max, int step, int value, IntFunction<String> label, IntConsumer onChange) {
        super(x, y, w, h, Text.empty(), max == min ? 0 : (double) (value - min) / (max - min));
        this.min = min;
        this.max = max;
        this.step = Math.max(1, step);
        this.label = label;
        this.onChange = onChange;
        this.current = value;
        updateMessage();
    }

    @Override
    protected void applyValue() {
        int raw = min + (int) Math.round(this.value * (max - min));
        current = Math.max(min, Math.min(max, min + Math.round((raw - min) / (float) step) * step));
        onChange.accept(current);
        updateMessage();
    }

    @Override
    protected void updateMessage() {
        this.setMessage(Text.literal(label.apply(current)));
    }
}
