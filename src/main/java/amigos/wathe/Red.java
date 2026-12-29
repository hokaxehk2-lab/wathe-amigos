package amigos.wathe;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Mensajes entre cliente y servidor. */
public final class Red {
    public static final int COMPRAR = 0;
    public static final int PEDIR_SKINS = 1;
    public static final int LLAMAR = 2;
    public static final int PONER_SKIN = 3;
    private static final UUID NADIE = new UUID(0, 0);

    /** Cliente a servidor. */
    public record Accion(int tipo, UUID objetivo) implements CustomPayload {
        public static final Id<Accion> ID = new Id<>(Identifier.of("wathe_amigos", "accion"));
        public static final PacketCodec<PacketByteBuf, Accion> CODEC = PacketCodec.of(
                (v, buf) -> { buf.writeVarInt(v.tipo); buf.writeUuid(v.objetivo); },
                buf -> new Accion(buf.readVarInt(), buf.readUuid()));

        public static Accion simple(int tipo) { return new Accion(tipo, NADIE); }

        @Override
        public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record Persona(UUID id, String nombre) {}

    /** Servidor a cliente: abre la lista para llamar o para elegir skin. */
    public record Lista(boolean llamada, List<Persona> personas) implements CustomPayload {
        public static final Id<Lista> ID = new Id<>(Identifier.of("wathe_amigos", "lista"));
        public static final PacketCodec<PacketByteBuf, Lista> CODEC = PacketCodec.of(
                (v, buf) -> {
                    buf.writeBoolean(v.llamada);
                    buf.writeVarInt(v.personas.size());
                    for (Persona p : v.personas) { buf.writeUuid(p.id()); buf.writeString(p.nombre()); }
                },
                buf -> {
                    boolean llamada = buf.readBoolean();
                    int n = buf.readVarInt();
                    List<Persona> personas = new ArrayList<>();
                    for (int i = 0; i < n; i++) personas.add(new Persona(buf.readUuid(), buf.readString()));
                    return new Lista(llamada, personas);
                });

        @Override
        public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Servidor a cliente: quién lleva la skin de quién. */
    public record Disfraces(Map<UUID, UUID> mapa) implements CustomPayload {
        public static final Id<Disfraces> ID = new Id<>(Identifier.of("wathe_amigos", "disfraces"));
        public static final PacketCodec<PacketByteBuf, Disfraces> CODEC = PacketCodec.of(
                (v, buf) -> {
                    buf.writeVarInt(v.mapa.size());
                    v.mapa.forEach((a, b) -> { buf.writeUuid(a); buf.writeUuid(b); });
                },
                buf -> {
                    int n = buf.readVarInt();
                    Map<UUID, UUID> mapa = new HashMap<>();
                    for (int i = 0; i < n; i++) mapa.put(buf.readUuid(), buf.readUuid());
                    return new Disfraces(mapa);
                });

        @Override
        public Id<? extends CustomPayload> getId() { return ID; }
    }

    static void registrar() {
        PayloadTypeRegistry.playC2S().register(Accion.ID, Accion.CODEC);
        PayloadTypeRegistry.playS2C().register(Lista.ID, Lista.CODEC);
        PayloadTypeRegistry.playS2C().register(Disfraces.ID, Disfraces.CODEC);
    }
}
