package amigos.wathe;

import dev.doctor4t.wathe.api.event.GameEvents;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.cca.PlayerShopComponent;
import dev.doctor4t.wathe.game.GameFunctions;
import dev.doctor4t.wathe.util.ShopEntry;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class Amigos implements ModInitializer {
    public static final int PRECIO_TELEFONO = 50;
    private static final int ESPERA_SKIN = 20 * 60; // 60 segundos entre cambios durante la partida

    public static final Item TELEFONO = new TelefonoItem(new Item.Settings().maxCount(1));

    private static final Map<UUID, UUID> disfraces = new HashMap<>();
    private static final Map<UUID, Integer> ultimoCambio = new HashMap<>();

    @Override
    public void onInitialize() {
        Registry.register(Registries.ITEM, Identifier.of("wathe_amigos", "telefono"), TELEFONO);
        Red.registrar();

        ServerPlayNetworking.registerGlobalReceiver(Red.Accion.ID, (mensaje, contexto) -> {
            ServerPlayerEntity jugador = contexto.player();
            switch (mensaje.tipo()) {
                case Red.COMPRAR -> comprar(jugador);
                case Red.PEDIR_SKINS -> enviarLista(jugador, false);
                case Red.LLAMAR -> Llamadas.llamar(jugador, mensaje.objetivo());
                case Red.PONER_SKIN -> ponerSkin(jugador, mensaje.objetivo());
                default -> { }
            }
        });

        // Los que no son asesinos no ganan dinero en Wathe: se les da lo justo para el teléfono.
        GameEvents.ON_FINISH_INITIALIZE.register((mundo, partida) -> {
            disfraces.clear();
            ultimoCambio.clear();
            for (var jugador : mundo.getPlayers()) {
                if (partida.getRole(jugador) != null && !partida.canUseKillerFeatures(jugador)) {
                    PlayerShopComponent.KEY.get(jugador).setBalance(PRECIO_TELEFONO);
                }
            }
            if (mundo.getServer() != null) sincronizar(mundo.getServer());
        });

        GameEvents.ON_FINISH_FINALIZE.register((mundo, partida) -> {
            disfraces.clear();
            ultimoCambio.clear();
            Llamadas.terminarTodas();
            if (mundo.getServer() != null) sincronizar(mundo.getServer());
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Llamadas.tick(server);
            // Quien muere pierde el disfraz
            if (partida(server).isRunning()) {
                boolean cambio = disfraces.keySet().removeIf(id -> {
                    ServerPlayerEntity p = server.getPlayerManager().getPlayer(id);
                    return p != null && GameFunctions.isPlayerEliminated(p);
                });
                if (cambio) sincronizar(server);
            }
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                sender.sendPacket(new Red.Disfraces(new HashMap<>(disfraces))));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> Llamadas.colgar(handler.player));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            disfraces.clear();
            ultimoCambio.clear();
            Llamadas.terminarTodas();
        });
    }

    static GameWorldComponent partida(MinecraftServer server) {
        return GameWorldComponent.KEY.get(server.getOverworld());
    }

    /** En partida: tiene rol y sigue vivo. */
    static boolean jugando(ServerPlayerEntity jugador) {
        GameWorldComponent partida = partida(jugador.getServer());
        return partida.isRunning() && partida.getRole(jugador) != null && !GameFunctions.isPlayerEliminated(jugador);
    }

    static boolean tieneTelefono(ServerPlayerEntity jugador) {
        for (int i = 0; i < jugador.getInventory().size(); i++) {
            if (jugador.getInventory().getStack(i).isOf(TELEFONO)) return true;
        }
        return false;
    }

    static void avisar(ServerPlayerEntity jugador, String texto) {
        jugador.sendMessage(Text.literal(texto), true);
    }

    private static void comprar(ServerPlayerEntity jugador) {
        if (!jugando(jugador)) { avisar(jugador, "Solo puedes comprarlo estando vivo en una partida"); return; }
        if (tieneTelefono(jugador)) { avisar(jugador, "Ya tienes un teléfono"); return; }
        PlayerShopComponent tienda = PlayerShopComponent.KEY.get(jugador);
        if (tienda.balance < PRECIO_TELEFONO) { avisar(jugador, "Necesitas " + PRECIO_TELEFONO + " monedas"); return; }
        if (!ShopEntry.insertStackInFreeSlot(jugador, new ItemStack(TELEFONO))) { avisar(jugador, "No tienes espacio"); return; }
        tienda.addToBalance(-PRECIO_TELEFONO);
        avisar(jugador, "Compraste un teléfono. Clic derecho para llamar");
    }

    /** Las personas que están jugando ahora (en el lobby, todos los conectados). */
    static void enviarLista(ServerPlayerEntity jugador, boolean llamada) {
        boolean enPartida = partida(jugador.getServer()).isRunning();
        List<Red.Persona> personas = new ArrayList<>();
        for (ServerPlayerEntity otro : jugador.getServer().getPlayerManager().getPlayerList()) {
            if (otro == jugador || (enPartida && !jugando(otro))) continue;
            personas.add(new Red.Persona(otro.getUuid(), otro.getGameProfile().getName()));
        }
        ServerPlayNetworking.send(jugador, new Red.Lista(llamada, personas));
    }

    private static void ponerSkin(ServerPlayerEntity jugador, UUID objetivo) {
        MinecraftServer server = jugador.getServer();
        boolean enPartida = partida(server).isRunning();
        if (enPartida && !jugando(jugador)) { avisar(jugador, "No puedes cambiar de skin ahora"); return; }

        if (objetivo.equals(jugador.getUuid())) {
            disfraces.remove(jugador.getUuid());
        } else {
            ServerPlayerEntity otro = server.getPlayerManager().getPlayer(objetivo);
            if (otro == null || (enPartida && !jugando(otro))) { avisar(jugador, "Esa persona no está jugando"); return; }
            int ahora = server.getTicks();
            Integer antes = ultimoCambio.get(jugador.getUuid());
            if (enPartida && antes != null && ahora - antes < ESPERA_SKIN) {
                avisar(jugador, "Espera " + (ESPERA_SKIN - (ahora - antes)) / 20 + " s para cambiar otra vez");
                return;
            }
            ultimoCambio.put(jugador.getUuid(), ahora);
            disfraces.put(jugador.getUuid(), objetivo);
        }
        sincronizar(server);
        avisar(jugador, "Skin cambiada");
    }

    private static void sincronizar(MinecraftServer server) {
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            ServerPlayNetworking.send(p, new Red.Disfraces(new HashMap<>(disfraces)));
        }
    }
}
