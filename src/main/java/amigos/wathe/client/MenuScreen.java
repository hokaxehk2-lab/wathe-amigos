package amigos.wathe.client;

import amigos.wathe.Amigos;
import amigos.wathe.Red;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class MenuScreen extends Screen {
    private static int minutos = 10;

    public MenuScreen() {
        super(Text.literal("Menú de amigos"));
    }

    @Override
    protected void init() {
        int x = width / 2 - 100;
        int y = height / 2 - 60;

        boton("Comprar teléfono (" + Amigos.PRECIO_TELEFONO + " monedas)", x, y, 200, () -> {
            ClientPlayNetworking.send(Red.Accion.simple(Red.COMPRAR));
            close();
        });
        boton("Cambiar de skin", x, y + 24, 200, () ->
                ClientPlayNetworking.send(Red.Accion.simple(Red.PEDIR_SKINS)));

        // Solo el anfitrión (operador). Usa el comando normal de Wathe.
        if (client.player.hasPermissionLevel(2)) {
            boton("-", x, y + 60, 30, () -> { minutos = Math.max(1, minutos - 1); clearAndInit(); });
            boton("+", x + 170, y + 60, 30, () -> { minutos = Math.min(60, minutos + 1); clearAndInit(); });
            boton("Iniciar partida: " + minutos + " min", x + 34, y + 60, 132, () -> {
                client.player.networkHandler.sendChatCommand("wathe:start wathe:murder wathe:harpy_express_night " + minutos);
                close();
            });
        }
    }

    private void boton(String texto, int x, int y, int ancho, Runnable accion) {
        addDrawableChild(ButtonWidget.builder(Text.literal(texto), b -> accion.run()).dimensions(x, y, ancho, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, height / 2 - 80, 0xFFFFFF);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
