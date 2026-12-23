package com.arwenclient.gui;

import com.arwenclient.ArwenClientMod;
import com.arwenclient.module.combat.AutoTotem;
import com.arwenclient.module.combat.ElytraTarget;
import com.arwenclient.module.misc.BypassManager;
import com.arwenclient.util.LangManager;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class ArwenClickGuiScreen extends Screen {
    private boolean totemSettingsOpen = false;
    private boolean elytraSettingsOpen = false;
    private boolean bypassSettingsOpen = false;

    public ArwenClickGuiScreen() {
        super(Text.literal(LangManager.t("menu_title")));
    }

    private void rebuild() {
        this.clearChildren();
        this.init();
    }

    @Override
    protected void init() {
        int colW = 122;
        int gap = 8;
        int startX = this.width / 2 - ((colW * 3 + gap * 2) / 2);
        int top = 44;

        // Ust dil butonu (Dil: TR / Language: EN)
        addDrawableChild(ButtonWidget.builder(
                Text.literal(LangManager.t("lang_button")),
                btn -> {
                    LangManager.toggle();
                    rebuild();
                }
        ).dimensions(this.width / 2 - 60, 14, 120, 20).build());

        // Sol: AutoTotem
        String totemState = ArwenClientMod.AUTO_TOTEM.isEnabled() ? LangManager.t("on") : LangManager.t("off");
        addDrawableChild(ButtonWidget.builder(
                Text.literal(LangManager.t("autototem") + ": " + totemState),
                btn -> {
                    ArwenClientMod.AUTO_TOTEM.setEnabled(!ArwenClientMod.AUTO_TOTEM.isEnabled());
                    rebuild();
                }
        ).dimensions(startX, top, colW, 22).build());

        // Orta: ElytraTarget
        String elytraState = ArwenClientMod.ELYTRA_TARGET.isEnabled() ? LangManager.t("on") : LangManager.t("off");
        int x2 = startX + colW + gap;
        addDrawableChild(ButtonWidget.builder(
                Text.literal(LangManager.t("elytratarget") + ": " + elytraState),
                btn -> {
                    ArwenClientMod.ELYTRA_TARGET.setEnabled(!ArwenClientMod.ELYTRA_TARGET.isEnabled());
                    rebuild();
                }
        ).dimensions(x2, top, colW, 22).build());

        // Sag: Bypass
        String bypassState = ArwenClientMod.BYPASS.isEnabled() ? LangManager.t("on") : LangManager.t("off");
        int x3 = x2 + colW + gap;
        addDrawableChild(ButtonWidget.builder(
                Text.literal(LangManager.t("bypass") + ": " + bypassState),
                btn -> {
                    ArwenClientMod.BYPASS.setEnabled(!ArwenClientMod.BYPASS.isEnabled());
                    rebuild();
                }
        ).dimensions(x3, top, colW, 22).build());

        if (totemSettingsOpen) {
            AutoTotem at = ArwenClientMod.AUTO_TOTEM;
            int y = top + 28;
            addDrawableChild(ButtonWidget.builder(Text.literal("SAFE 2s"), b -> {
                at.setMode(AutoTotem.Mode.SAFE);
                rebuild();
            }).dimensions(startX, y, 38, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("CPVP 1s"), b -> {
                at.setMode(AutoTotem.Mode.CPVP);
                rebuild();
            }).dimensions(startX + 42, y, 38, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("HARD"), b -> {
                at.setMode(AutoTotem.Mode.HARD);
                rebuild();
            }).dimensions(startX + 84, y, 38, 20).build());

            y += 24;
            addDrawableChild(ButtonWidget.builder(Text.literal("-500ms"), b -> {
                at.setDelayMs(at.getDelayMs() - 500L);
                rebuild();
            }).dimensions(startX, y, 59, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("+500ms"), b -> {
                at.setDelayMs(at.getDelayMs() + 500L);
                rebuild();
            }).dimensions(startX + 63, y, 59, 20).build());

            y += 24;
            addDrawableChild(ButtonWidget.builder(
                    Text.literal(LangManager.t("pop") + ": " + (at.isInstantAfterPop() ? LangManager.t("on") : LangManager.t("off"))),
                    b -> {
                        at.setInstantAfterPop(!at.isInstantAfterPop());
                        rebuild();
                    }
            ).dimensions(startX, y, colW, 20).build());
        }

        if (elytraSettingsOpen) {
            ElytraTarget et = ArwenClientMod.ELYTRA_TARGET;
            int y = top + 28;
            addDrawableChild(ButtonWidget.builder(
                    Text.literal(LangManager.t("mode") + ": " + et.getRotationMode().name()),
                    b -> {
                        ElytraTarget.RotationMode[] values = ElytraTarget.RotationMode.values();
                        et.setRotationMode(values[(et.getRotationMode().ordinal() + 1) % values.length]);
                        rebuild();
                    }
            ).dimensions(x2, y, colW, 20).build());

            y += 24;
            addDrawableChild(ButtonWidget.builder(Text.literal("-1t"), b -> {
                et.setPredictionTicks(et.getPredictionTicks() - 1.0);
                rebuild();
            }).dimensions(x2, y, 59, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("+1t"), b -> {
                et.setPredictionTicks(et.getPredictionTicks() + 1.0);
                rebuild();
            }).dimensions(x2 + 63, y, 59, 20).build());
        }

        if (bypassSettingsOpen) {
            BypassManager bp = ArwenClientMod.BYPASS;
            int y = top + 28;
            addDrawableChild(ButtonWidget.builder(
                    Text.literal(LangManager.t("mode") + ": " + bp.getProfile().name()),
                    b -> {
                        bp.cycleProfile();
                        rebuild();
                    }
            ).dimensions(x3, y, colW, 20).build());

            y += 24;
            addDrawableChild(ButtonWidget.builder(
                    Text.literal(LangManager.t("jitter") + ": " + (bp.isJitterEnabled() ? LangManager.t("on") : LangManager.t("off"))),
                    b -> {
                        bp.setJitterEnabled(!bp.isJitterEnabled());
                        rebuild();
                    }
            ).dimensions(x3, y, colW, 20).build());
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int colW = 122;
        int gap = 8;
        int startX = this.width / 2 - ((colW * 3 + gap * 2) / 2);
        int x2 = startX + colW + gap;
        int x3 = x2 + colW + gap;
        int top = 44;

        if (button == 1 && mouseY >= top && mouseY <= top + 22) {
            if (mouseX >= startX && mouseX <= startX + colW) {
                totemSettingsOpen = !totemSettingsOpen;
                rebuild();
                return true;
            }
            if (mouseX >= x2 && mouseX <= x2 + colW) {
                elytraSettingsOpen = !elytraSettingsOpen;
                rebuild();
                return true;
            }
            if (mouseX >= x3 && mouseX <= x3 + colW) {
                bypassSettingsOpen = !bypassSettingsOpen;
                rebuild();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        int colW = 122;
        int gap = 8;
        int startX = this.width / 2 - ((colW * 3 + gap * 2) / 2);
        int x2 = startX + colW + gap;
        int x3 = x2 + colW + gap;

        context.drawTextWithShadow(
                this.textRenderer,
                LangManager.t("delay") + ": " + ArwenClientMod.AUTO_TOTEM.getDelayMs() + "ms",
                startX,
                160,
                0x00FFAA
        );
        context.drawTextWithShadow(
                this.textRenderer,
                LangManager.t("predict") + ": " + ArwenClientMod.ELYTRA_TARGET.getPredictionTicks() + "t",
                x2,
                160,
                0x55FFFF
        );
        context.drawTextWithShadow(
                this.textRenderer,
                ArwenClientMod.BYPASS.getProfile().name(),
                x3,
                160,
                0xFFCC55
        );
    }
}
