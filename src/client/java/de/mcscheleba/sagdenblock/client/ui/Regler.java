package de.mcscheleba.sagdenblock.client.ui;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;

/** Schieberegler für einen Zahlenbereich mit eigener Beschriftung. */
final class Regler extends AbstractSliderButton {
    private final double min, max;
    private final DoubleFunction<Component> text;
    private final DoubleConsumer setzen;

    Regler(int x, int y, int w, int h, double min, double max, double wert, DoubleFunction<Component> text, DoubleConsumer setzen) {
        super(x, y, w, h, Component.empty(), (wert - min) / (max - min));
        this.min = min;
        this.max = max;
        this.text = text;
        this.setzen = setzen;
        updateMessage();
    }

    private double wert() { return min + value * (max - min); }

    @Override
    protected void updateMessage() { setMessage(text.apply(wert())); }

    @Override
    protected void applyValue() { setzen.accept(wert()); }
}
