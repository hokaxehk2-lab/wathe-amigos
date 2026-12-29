package amigos.wathe.client;

import amigos.wathe.Red;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class AmigosClient implements ClientModInitializer {
    public static final Map<UUID, UUID> DISFRACES = new HashMap<>();

    @Override
    public void onInitializeClient() {
        KeyBinding tecla = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.wathe_amigos.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_N, "category.wathe_amigos"));

        ClientTickEvents.END_CLIENT_TICK.register(cliente -> {
            while (tecla.wasPressed()) {
                if (cliente.player != null && cliente.currentScreen == null) cliente.setScreen(new MenuScreen());
            }
        });

        ClientPlayNetworking.registerGlobalReceiver(Red.Lista.ID, (mensaje, contexto) ->
                contexto.client().setScreen(new ListaScreen(mensaje)));
        ClientPlayNetworking.registerGlobalReceiver(Red.Disfraces.ID, (mensaje, contexto) -> {
            DISFRACES.clear();
            DISFRACES.putAll(mensaje.mapa());
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, cliente) -> DISFRACES.clear());
    }
}
