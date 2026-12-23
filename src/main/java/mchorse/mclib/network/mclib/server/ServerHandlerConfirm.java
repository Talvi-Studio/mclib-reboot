package mchorse.mclib.network.mclib.server;
import mchorse.mclib.network.ServerMessageHandler;
import mchorse.mclib.network.mclib.common.PacketConfirmResponse;
import net.minecraft.entity.player.ServerPlayerEntity;
public class ServerHandlerConfirm extends ServerMessageHandler<PacketConfirmResponse> {
    public void run(ServerPlayerEntity player,PacketConfirmResponse packet) { ConfirmationService.respond(player,packet.id,packet.confirmed); }
}
