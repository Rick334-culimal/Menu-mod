package com.example.menumod;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.List;

@Mod(MenuMod.MOD_ID)
public class MenuMod {
    public static final String MOD_ID = "menumod";

    // =====================================================================
    //  CLIENT OLAYLARI: dünyaya girince menüyü aç + tuşla tekrar aç
    //  (ayrı iç sınıf: sunucuda client sınıfları yüklenmesin diye)
    // =====================================================================
    public static class ClientEvents {

        // Menüyü tekrar açmak için tuş (varsayılan: Sağ Shift)
        public static final KeyMapping OPEN_KEY =
                new KeyMapping("Menüyü aç", GLFW.GLFW_KEY_RIGHT_SHIFT, "Menü Modu");

        private static boolean openOnJoin = false;

        @Mod.EventBusSubscriber(modid = MenuMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
        public static class ModBus {
            @SubscribeEvent
            public static void registerKeys(RegisterKeyMappingsEvent event) {
                event.register(OPEN_KEY);
            }
        }

        @Mod.EventBusSubscriber(modid = MenuMod.MOD_ID, value = Dist.CLIENT)
        public static class ForgeBus {

            @SubscribeEvent
            public static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
                // Hemen açmıyoruz: yükleme ekranı üstüne yazabilir.
                // Oyuncu dünyaya tam girince tick'te açılacak.
                openOnJoin = true;
            }

            @SubscribeEvent
            public static void onTick(TickEvent.ClientTickEvent event) {
                if (event.phase != TickEvent.Phase.END) return;

                Minecraft mc = Minecraft.getInstance();
                if (mc.player == null) return;

                if (openOnJoin && mc.screen == null) {
                    openOnJoin = false;
                    mc.setScreen(new MenuScreen());
                }

                while (OPEN_KEY.consumeClick()) {
                    if (mc.screen == null) {
                        mc.setScreen(new MenuScreen());
                    }
                }
            }
        }
    }

    // =====================================================================
    //  MENÜ EKRANI: taşınabilir, boyutlandırılabilir, kaydırılabilir liste
    // =====================================================================
    public static class MenuScreen extends Screen {

        private static class Feature {
            final String name;
            boolean enabled;

            Feature(String name) {
                this.name = name;
            }
        }

        // Özellik eklemek için buraya yeni satır ekle
        private static final List<Feature> FEATURES = List.of(
                new Feature("Özellik 1"),
                new Feature("Özellik 2"),
                new Feature("Özellik 3"),
                new Feature("Özellik 4"),
                new Feature("Özellik 5"),
                new Feature("Özellik 6"),
                new Feature("Özellik 7"),
                new Feature("Özellik 8")
        );

        private static final int MIN_W = 140, MIN_H = 90;
        private static final int TITLE_H = 18, GRIP = 10, ROW_H = 20;

        // static: menü tekrar açılınca konum ve boyut aynı kalsın
        private static int x = -1, y = -1, w = 220, h = 160;

        private boolean dragging, resizing;
        private int dragOffX, dragOffY;
        private double scroll;

        public MenuScreen() {
            super(Component.literal("Menü"));
        }

        @Override
        protected void init() {
            if (x < 0) {
                x = (width - w) / 2;
                y = (height - h) / 2;
            }
            clampPanel();
            clampScroll();
        }

        @Override
        public boolean isPauseScreen() {
            return false; // tek kişilik oyunda oyun durmasın
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float partialTick) {
            int listTop = y + TITLE_H + 2;
            int listBottom = y + h - GRIP - 2;

            // panel + başlık çubuğu
            g.fill(x, y, x + w, y + h, 0xCC101010);
            g.fill(x, y, x + w, y + TITLE_H, 0xFF2B2B2B);
            g.drawString(font, title, x + 6, y + 5, 0xFFFFFF);
            g.drawString(font, "X", x + w - 12, y + 5, 0xFF5555);

            // kaydırılabilir özellik listesi
            g.enableScissor(x, listTop, x + w, listBottom);
            int ry = listTop - (int) scroll;
            for (Feature f : FEATURES) {
                boolean hover = mx >= x + 4 && mx < x + w - 4
                        && my >= Math.max(ry, listTop) && my < Math.min(ry + ROW_H - 2, listBottom);
                g.fill(x + 4, ry, x + w - 4, ry + ROW_H - 2, hover ? 0xFF404040 : 0xFF2B2B2B);
                g.drawString(font, f.name, x + 8, ry + 6, 0xFFFFFF);
                String state = f.enabled ? "AÇIK" : "KAPALI";
                g.drawString(font, state, x + w - 8 - font.width(state), ry + 6,
                        f.enabled ? 0x55FF55 : 0xFF5555);
                ry += ROW_H;
            }
            g.disableScissor();

            // sağ alt köşe: boyutlandırma tutamacı
            g.fill(x + w - GRIP, y + h - GRIP, x + w, y + h, 0xFF909090);

            super.render(g, mx, my, partialTick);
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (button == 0) {
                // boyutlandırma tutamacı
                if (mx >= x + w - GRIP && mx <= x + w && my >= y + h - GRIP && my <= y + h) {
                    resizing = true;
                    return true;
                }
                // kapat (X)
                if (mx >= x + w - 16 && mx <= x + w && my >= y && my <= y + TITLE_H) {
                    onClose();
                    return true;
                }
                // başlık çubuğu: taşıma
                if (mx >= x && mx <= x + w && my >= y && my <= y + TITLE_H) {
                    dragging = true;
                    dragOffX = (int) mx - x;
                    dragOffY = (int) my - y;
                    return true;
                }
                // özellik satırı: aç/kapat
                int listTop = y + TITLE_H + 2;
                int listBottom = y + h - GRIP - 2;
                if (mx >= x + 4 && mx < x + w - 4 && my >= listTop && my < listBottom) {
                    int index = (int) ((my - listTop + scroll) / ROW_H);
                    if (index >= 0 && index < FEATURES.size()) {
                        Feature f = FEATURES.get(index);
                        f.enabled = !f.enabled;
                        // TODO: burada özelliğin gerçek işini yap
                        return true;
                    }
                }
            }
            return super.mouseClicked(mx, my, button);
        }

        @Override
        public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
            if (dragging) {
                x = (int) mx - dragOffX;
                y = (int) my - dragOffY;
                clampPanel();
                return true;
            }
            if (resizing) {
                w = Mth.clamp((int) mx - x, MIN_W, Math.max(MIN_W, width - x));
                h = Mth.clamp((int) my - y, MIN_H, Math.max(MIN_H, height - y));
                clampScroll();
                return true;
            }
            return super.mouseDragged(mx, my, button, dx, dy);
        }

        @Override
        public boolean mouseReleased(double mx, double my, int button) {
            dragging = false;
            resizing = false;
            return super.mouseReleased(mx, my, button);
        }

        // 1.20.1 imzası (1.20.2+ için 4 parametreli olur)
        @Override
        public boolean mouseScrolled(double mx, double my, double delta) {
            scroll -= delta * ROW_H;
            clampScroll();
            return true;
        }

        private void clampPanel() {
            w = Mth.clamp(w, MIN_W, Math.max(MIN_W, width));
            h = Mth.clamp(h, MIN_H, Math.max(MIN_H, height));
            x = Mth.clamp(x, 0, Math.max(0, width - w));
            y = Mth.clamp(y, 0, Math.max(0, height - h));
        }

        private void clampScroll() {
            int viewH = h - TITLE_H - GRIP - 4;
            double max = Math.max(0, FEATURES.size() * ROW_H - viewH);
            scroll = Mth.clamp(scroll, 0, max);
        }
    }
}
