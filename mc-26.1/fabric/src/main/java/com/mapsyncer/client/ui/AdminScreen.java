package com.mapsyncer.client.ui;

import com.mapsyncer.MapSyncer;
import com.mapsyncer.network.impl.FabricNetworkHandler;
import com.mapsyncer.network.payload.AdminActionPayload;
import com.mapsyncer.network.payload.AdminResultPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * OP 管理页（Fabric 26.x）。
 *
 * <p>只做请求；服务端用 OP 等级 4 再校验。破坏性操作需要二次点击确认。</p>
 */
public class AdminScreen extends Screen {

    private final Screen parent;
    private EditBox radiusBox;
    private String result = "就绪";
    private long waitingSince = 0;
    private static int lastKnownRadius = 8;
    private String pendingAction = null;

    public AdminScreen(Screen parent) {
        super(Component.literal("MapSyncer 管理"));
        this.parent = parent;
    }

    private FabricNetworkHandler net() {
        return MapSyncer.getNetworkHandler();
    }

    @Override
    protected void init() {
        FabricNetworkHandler handler = net();
        if (handler != null) {
            handler.setAdminResultHandler((payload, ctx) -> Minecraft.getInstance().execute(() -> {
                this.waitingSince = 0;
                this.result = (payload.ok() ? "✔ " : "✘ ") + payload.message();
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("半径=(\\d+)").matcher(payload.message());
                if (m.find()) {
                    try {
                        lastKnownRadius = Integer.parseInt(m.group(1));
                        if (radiusBox != null) radiusBox.setValue(String.valueOf(lastKnownRadius));
                    } catch (NumberFormatException ignored) {}
                }
            }));
        }

        int cx = this.width / 2;
        int y = this.height / 4 - 10;

        addButton(cx - 154, y, 150, "生成全部维度", AdminActionPayload.GENERATE_ALL, "", true);
        addButton(cx + 4, y, 150, "强制当前维度", AdminActionPayload.FORCE_CURRENT, "", true);
        addButton(cx - 154, y + 24, 150, "重载配置", AdminActionPayload.RELOAD_CONFIG, "", true);
        addButton(cx + 4, y + 24, 150, "自检", AdminActionPayload.SELFTEST, "", false);
        addButton(cx - 154, y + 48, 150, "取消生成", AdminActionPayload.CANCEL, "", false);
        addButton(cx + 4, y + 48, 150, "查看状态", AdminActionPayload.STATUS, "", false);
        addButton(cx - 154, y + 72, 150, "缓存统计", AdminActionPayload.CACHE_STATS, "", false);
        this.addRenderableWidget(Button.builder(Component.literal("返回"), b -> this.onClose())
                .bounds(cx + 4, y + 72, 150, 20).build());

        radiusBox = new EditBox(this.font, cx - 154, y + 102, 100, 20, Component.literal("半径"));
        radiusBox.setValue(String.valueOf(lastKnownRadius));
        this.addRenderableWidget(radiusBox);
        this.addRenderableWidget(Button.builder(Component.literal("应用半径"), b ->
                        send(AdminActionPayload.SET_RADIUS, radiusBox.getValue()))
                .bounds(cx - 50, y + 102, 100, 20).build());
    }

    private void addButton(int x, int y, int w, String label, String action, String arg, boolean confirm) {
        this.addRenderableWidget(Button.builder(Component.literal(label), b -> {
            if (confirm && !action.equals(pendingAction)) {
                pendingAction = action;
                this.result = "再次点击【" + label + "】确认执行";
                return;
            }
            pendingAction = null;
            send(action, arg);
        }).bounds(x, y, w, 20).build());
    }

    private void send(String action, String arg) {
        FabricNetworkHandler handler = net();
        if (handler == null) {
            this.result = "✘ 网络处理器未初始化";
            return;
        }
        handler.sendAdminAction(new AdminActionPayload(action, arg == null ? "" : arg));
        this.result = "已发送: " + action;
        this.waitingSince = System.currentTimeMillis();
        if (AdminActionPayload.SET_RADIUS.equals(action)) {
            try {
                lastKnownRadius = Integer.parseInt(arg.trim());
            } catch (Exception ignored) {}
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick);
        int cx = this.width / 2;
        int y = this.height / 4 - 34;
        guiGraphics.centeredText(this.font, this.title, cx, y, 0xFFFFFF);
        guiGraphics.centeredText(this.font, Component.literal("OP 等级 4 才可用；破坏性操作需点两次"), cx, y + 14, 0xAAAAAA);
        if (waitingSince > 0 && System.currentTimeMillis() - waitingSince > 3000) {
            waitingSince = 0;
            this.result = "⚠ 3 秒未收到服务器回执（服务端可能未安装管理通道或版本过旧）";
        }
        guiGraphics.centeredText(this.font, Component.literal(this.result), cx, y + 132, 0x55FF55);
    }

    @Override
    public void onClose() {
        FabricNetworkHandler handler = net();
        if (handler != null) handler.setAdminResultHandler(null);
        Minecraft.getInstance().setScreenAndShow(parent);
    }
}
