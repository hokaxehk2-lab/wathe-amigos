package amigos.wathe.client;

import amigos.wathe.Red;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

public class ListaScreen extends Screen {
    private final Red.Lista lista;

    public ListaScreen(Red.Lista lista) {
        super(Text.literal(lista.llamada() ? "¿A quién llamas?" : "Elige una skin"));
        this.lista = lista;
    }

    @Override
    protected void init() {
        List<Red.Persona> personas = new ArrayList<>(lista.personas());
        if (!lista.llamada()) personas.add(0, new Red.Persona(client.player.getUuid(), "Mi skin original"));

        for (int i = 0; i < personas.size(); i++) {
            Red.Persona p = personas.get(i);
            int x = width / 2 - 154 + (i % 2) * 158;
            int y = 40 + (i / 2) * 22;
            addDrawableChild(ButtonWidget.builder(Text.literal(p.nombre()), b -> {
                ClientPlayNetworking.send(new Red.Accion(lista.llamada() ? Red.LLAMAR : Red.PONER_SKIN, p.id()));
                close();
            }).dimensions(x, y, 150, 20).build());
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 20, 0xFFFFFF);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
