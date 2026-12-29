package amigos.wathe;

import de.maxhenkel.voicechat.api.Group;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartedEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Llamadas de 30 segundos usando Simple Voice Chat. */
public class Llamadas implements VoicechatPlugin {
    private static final int TIMBRE = 20 * 15;
    private static final int DURACION = 20 * 30;

    private static VoicechatServerApi api;
    private static final List<Llamada> llamadas = new ArrayList<>();

    private static class Llamada {
        final UUID de, para;
        int ticks = TIMBRE;
        Group grupo; // null mientras está sonando

        Llamada(UUID de, UUID para) { this.de = de; this.para = para; }

        boolean incluye(UUID id) { return de.equals(id) || para.equals(id); }
    }

    @Override
    public String getPluginId() { return "wathe_amigos"; }

    @Override
    public void registerEvents(EventRegistration registro) {
        registro.registerEvent(VoicechatServerStartedEvent.class, e -> api = e.getVoicechat());
    }

    private static Llamada de(UUID id) {
        return llamadas.stream().filter(l -> l.incluye(id)).findFirst().orElse(null);
    }

    private static boolean tieneVoz(ServerPlayerEntity p) {
        if (api == null) return false;
        VoicechatConnection c = api.getConnectionOf(p.getUuid());
        return c != null && c.isConnected();
    }

    /** Clic derecho: contestar, colgar o abrir la agenda. */
    static void usarTelefono(ServerPlayerEntity jugador) {
        if (!Amigos.jugando(jugador)) return;
        Llamada l = de(jugador.getUuid());
        if (l == null) Amigos.enviarLista(jugador, true);
        else if (l.grupo == null && l.para.equals(jugador.getUuid())) contestar(jugador.getServer(), l);
        else colgar(jugador);
    }

    static void llamar(ServerPlayerEntity quien, UUID objetivo) {
        ServerPlayerEntity otro = quien.getServer().getPlayerManager().getPlayer(objetivo);
        if (!Amigos.jugando(quien) || !Amigos.tieneTelefono(quien)) return;
        if (otro == null || otro == quien || !Amigos.jugando(otro)) { Amigos.avisar(quien, "No contesta"); return; }
        if (!Amigos.tieneTelefono(otro)) { Amigos.avisar(quien, "Esa persona no tiene teléfono"); return; }
        if (!tieneVoz(quien) || !tieneVoz(otro)) { Amigos.avisar(quien, "El chat de voz no está conectado"); return; }
        if (de(quien.getUuid()) != null || de(objetivo) != null) { Amigos.avisar(quien, "La línea está ocupada"); return; }
        llamadas.add(new Llamada(quien.getUuid(), objetivo));
        Amigos.avisar(quien, "Llamando a " + otro.getGameProfile().getName() + "...");
    }

    private static void contestar(MinecraftServer server, Llamada l) {
        ServerPlayerEntity a = server.getPlayerManager().getPlayer(l.de);
        ServerPlayerEntity b = server.getPlayerManager().getPlayer(l.para);
        if (a == null || b == null || !tieneVoz(a) || !tieneVoz(b)) return;
        // OPEN: los que estén cerca también oyen al que habla, como un teléfono de verdad
        l.grupo = api.groupBuilder().setName("Llamada").setHidden(true).setPersistent(false).setType(Group.Type.OPEN).build();
        l.ticks = DURACION;
        api.getConnectionOf(l.de).setGroup(l.grupo);
        api.getConnectionOf(l.para).setGroup(l.grupo);
    }

    static void colgar(ServerPlayerEntity jugador) {
        Llamada l = de(jugador.getUuid());
        if (l == null) return;
        llamadas.remove(l);
        cerrar(jugador.getServer(), l);
    }

    private static void cerrar(MinecraftServer server, Llamada l) {
        for (UUID id : new UUID[]{l.de, l.para}) {
            // Solo se saca del grupo de la llamada (a los muertos Wathe los pone en otro)
            VoicechatConnection c = api == null ? null : api.getConnectionOf(id);
            if (c != null && l.grupo != null && c.getGroup() != null && c.getGroup().getId().equals(l.grupo.getId())) {
                c.setGroup(null);
            }
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(id);
            if (p != null) Amigos.avisar(p, "Llamada terminada");
        }
    }

    static void terminarTodas() { llamadas.clear(); }

    static void tick(MinecraftServer server) {
        for (Llamada l : new ArrayList<>(llamadas)) {
            ServerPlayerEntity a = server.getPlayerManager().getPlayer(l.de);
            ServerPlayerEntity b = server.getPlayerManager().getPlayer(l.para);
            if (--l.ticks <= 0 || a == null || b == null || !Amigos.jugando(a) || !Amigos.jugando(b)) {
                llamadas.remove(l);
                cerrar(server, l);
            } else if (l.ticks % 20 == 0) {
                if (l.grupo == null) {
                    b.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), SoundCategory.PLAYERS, 1f, 1.4f);
                    Amigos.avisar(b, "Te llama " + a.getGameProfile().getName() + ": clic derecho con el teléfono");
                } else {
                    Amigos.avisar(a, "En llamada: " + l.ticks / 20 + " s");
                    Amigos.avisar(b, "En llamada: " + l.ticks / 20 + " s");
                }
            }
        }
    }
}
