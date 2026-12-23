package com.arwenclient.gui;

import com.arwenclient.ArwenClientMod;
import com.arwenclient.module.combat.AutoTotem;
import com.arwenclient.module.combat.ElytraTarget;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class ArwenClickGuiScreen extends Screen {
    private boolean totemSettingsOpen = false;
    private boolean elytraSettingsOpen = false;

    public ArwenClickGuiScreen() {
        super(Text.literal("ArwenClient Menu"));
    }

    @Override
    protected void init() {
        int left = this.width / 2 - 140;
        int top = 40;

        // Sol kolon: AutoTotem (Sol tik: Ac/Kapa, Sag tik: Ayarlar)
        addDrawableChild(ButtonWidget.builder(
                Text.literal("AutoTotem: " + (ArwenClientMod.AUTO_TOTEM.isEnabled() ? "ON" : "OFF") + " [R-Click]"),
                btn -> {
                    ArwenClientMod.AUTO_TOTEM.setEnabled(!ArwenClientMod.AUTO_TOTEM.isEnabled());
                    clearAndInit();
                }
        ).dimensions(left, top, 135, 22).build());

        // Sag kolon: ElytraTarget (Sol tik: Ac/Kapa, Sag tik: Ayarlar)
        addDrawableChild(ButtonWidget.builder(
                Text.literal("ElytraTarget: " + (ArwenClientMod.ELYTRA_TARGET.isEnabled() ? "ON" : "OFF") + " [R-Click]"),
                btn -> {
                    ArwenClientMod.ELYTRA_TARGET.setEnabled(!ArwenClientMod.ELYTRA_TARGET.isEnabled());
                    clearAndInit();
                }
        ).dimensions(left + 145, top, 135, 22).build());

        if (totemSettingsOpen) {
            AutoTotem at = ArwenClientMod.AUTO_TOTEM;
            int y = top + 30;

            addDrawableChild(ButtonWidget.builder(Text.literal("SAFE (2s)"), b -> {
                at.setMode(AutoTotem.Mode.SAFE);
                clearAndInit();
            }).dimensions(left, y, 43, 20).build());

            addDrawableChild(ButtonWidget.builder(Text.literal("CPVP (1s)"), b -> {
                at.setMode(AutoTotem.Mode.CPVP);
                clearAndInit();
            }).dimensions(left + 46, y, 43, 20).build());

            addDrawableChild(ButtonWidget.builder(Text.literal("HARD (1ms)"), b -> {
                at.setMode(AutoTotem.Mode.HARD);
                clearAndInit();
            }).dimensions(left + 92, y, 43, 20).build());

            y += 24;
            addDrawableChild(ButtonWidget.builder(Text.literal("Delay -500ms"), b -> {
                at.setDelayMs(at.getDelayMs() - 500L);
                clearAndInit();
            }).dimensions(left, y, 66, 20).build());

            addDrawableChild(ButtonWidget.builder(Text.literal("Delay +500ms"), b -> {
                at.setDelayMs(at.getDelayMs() + 500L);
                clearAndInit();
            }).dimensions(left + 69, y, 66, 20).build());

            y += 24;
            addDrawableChild(ButtonWidget.builder(
                    Text.literal("Pop 1ms: " + (at.isInstantAfterPop() ? "ON" : "OFF")),
                    b -> {
                        at.setInstantAfterPop(!at.isInstantAfterPop());
                        clearAndInit();
                    }
            ).dimensions(left, y, 135, 20).build());
        }

        if (elytraSettingsOpen) {
            ElytraTarget et = ArwenClientMod.ELYTRA_TARGET;
            int y = top + 30;

            addDrawableChild(ButtonWidget.builder(
                    Text.literal("Mode: " + et.getRotationMode().name()),
                    b -> {
                        ElytraTarget.RotationMode[] values = ElytraTarget.RotationMode.values();
                        et.setRotationMode(values[(et.getRotationMode().ordinal() + 1) % values.length]);
                        clearAndInit();
                    }
            ).dimensions(left + 145, y, 135, 20).build());

            y += 24;
            addDrawableChild(ButtonWidget.builder(Text.literal("Predict -1t"), b -> {
                et.setPredictionTicks(et.getPredictionTicks() - 1.0);
                clearAndInit();
            }).dimensions(left + 145, y, 66, 20).build());

            addDrawableChild(ButtonWidget.builder(Text.literal("Predict +1t"), b -> {
                et.setPredictionTicks(et.getPredictionTicks() + 1.0);
                clearAndInit();
            }).dimensions(left + 214, y, 66, 20).build());
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int left = this.width / 2 - 140;
        int top = 40;

        if (button == 1) { // Sag tik ile ayarlari ac/kapa
            if (mouseX >= left && mouseX <= left + 135 && mouseY >= top && mouseY <= top + 22) {
                totemSettingsOpen = !totemSettingsOpen;
                clearAndInit();
                return true;
            }
            if (mouseX >= left + 145 && mouseX <= left + 280 && mouseY >= top && mouseY <= top + 22) {
                elytraSettingsOpen = !elytraSettingsOpen;
                clearAndInit();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        AutoTotem at = ArwenClientMod.AUTO_TOTEM;
        ElytraTarget et = ArwenClientMod.ELYTRA_TARGET;

        int left = this.width / 2 - 140;
        context.drawTextWithShadow(
                this.textRenderer,
                "Totem: " + at.getMode().name() + " | " + at.getDelayMs() + "ms (1ms-10000ms)",
                left,
                16,
                0x00FFAA
        );
        context.drawTextWithShadow(
                this.textRenderer,
                "Elytra: " + et.getRotationMode().name() + " | Predict: " + et.getPredictionTicks() + "t",
                left + 145,
                16,
                0x55FFFF
        );
    }
}

