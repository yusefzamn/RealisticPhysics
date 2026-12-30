package dev.realisticphysics;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;

import java.util.Locale;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;

/** In-game controls for the continuous water-surface wave system. */
public final class WaterWavesScreen extends Screen {
    private final Screen parent;
    private ButtonWidget enabledButton;

    public WaterWavesScreen(Screen parent) {
        super(Text.literal("Realistic Physics - Water"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int sliderWidth = Math.min(360, this.width - 36);
        int left = (this.width - sliderWidth) / 2;
        int buttonWidth = Math.min(170, (this.width - 48) / 2);
        int y = Math.max(72, this.height / 5);

        enabledButton = addDrawableChild(new ButtonWidget.Builder(enabledText(), button -> {
            WaterWaveSettings.enabled = !WaterWaveSettings.enabled;
            enabledButton.setMessage(enabledText());
        }).dimensions(this.width / 2 - buttonWidth / 2, y, buttonWidth, 20).build());

        y += 38;
        addSlider(left, y, sliderWidth, "Wave strength", WaterWaveSettings.amplitude,
                0.005, 0.09, value -> WaterWaveSettings.amplitude = value,
                value -> String.format(Locale.ROOT, "%.3f", value));

        y += 34;
        addSlider(left, y, sliderWidth, "Wave speed", WaterWaveSettings.speed,
                0.1, 2.5, value -> WaterWaveSettings.speed = value,
                value -> String.format(Locale.ROOT, "%.2fx", value));

        y += 34;
        addSlider(left, y, sliderWidth, "Wavelength", WaterWaveSettings.wavelength,
                2.5, 18.0, value -> WaterWaveSettings.wavelength = value,
                value -> String.format(Locale.ROOT, "%.1f blocks", value));

        y += 34;
        addSlider(left, y, sliderWidth, "Surface render radius", WaterWaveSettings.renderRadius,
                6, 18, value -> WaterWaveSettings.renderRadius = (int) Math.round(value),
                value -> Integer.toString((int) Math.round(value)));

        y += 34;
        addSlider(left, y, sliderWidth, "Mesh detail", WaterWaveSettings.detail,
                1, 4, value -> WaterWaveSettings.detail = (int) Math.round(value),
                value -> Integer.toString((int) Math.round(value)));

        int bottomY = this.height - 42;
        addDrawableChild(new ButtonWidget.Builder(Text.literal("Reset"), button -> {
            WaterWaveSettings.reset();
            this.clearAndInit();
        }).dimensions(this.width / 2 - buttonWidth - 4, bottomY, buttonWidth, 20).build());

        addDrawableChild(new ButtonWidget.Builder(Text.literal("Done"), button -> close())
                .dimensions(this.width / 2 + 4, bottomY, buttonWidth, 20).build());
    }

    private Text enabledText() {
        return Text.literal("Water waves: " + (WaterWaveSettings.enabled ? "ON" : "OFF"));
    }

    private void addSlider(
            int x, int y, int width, String label,
            double initial, double min, double max,
            DoubleConsumer setter, DoubleFunction<String> formatter
    ) {
        double normalized = (initial - min) / (max - min);
        SliderWidget slider = new SliderWidget(x, y, width, 20, Text.empty(), normalized) {
            @Override
            protected void updateMessage() {
                double actual = min + this.value * (max - min);
                this.setMessage(Text.literal(label + ": " + formatter.apply(actual)));
            }

            @Override
            protected void applyValue() {
                setter.accept(min + this.value * (max - min));
            }
        };
        addDrawableChild(slider);
    }

    @Override
    public void render(net.minecraft.client.gui.DrawContext context, int mouseX, int mouseY, float delta) {
        this.renderBackground(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal("Animated water surface"), this.width / 2, 30, 0xFFFFFF);
        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal("Changes are previewed immediately and saved when you leave this screen."),
                this.width / 2, 48, 0xB9DCEB);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public void close() {
        WaterWaveSettings.save();
        if (this.client != null) this.client.setScreen(parent);
    }
}
