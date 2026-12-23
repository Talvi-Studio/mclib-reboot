package mchorse.mclib.network.mclib.client;

import mchorse.mclib.client.gui.framework.elements.GuiConfirmationScreen;
import mchorse.mclib.client.gui.utils.keys.IKey;
import mchorse.mclib.network.ClientMessageHandler;
import mchorse.mclib.network.mclib.Dispatcher;
import mchorse.mclib.network.mclib.common.PacketConfirmRequest;
import mchorse.mclib.network.mclib.common.PacketConfirmResponse;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.player.ClientPlayerEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Map.Entry;
import java.util.TreeMap;
import java.util.function.Consumer;

public class ClientHandlerConfirm extends ClientMessageHandler<PacketConfirmRequest>
{

    /**
     * Renders the GUI based on the enum value of packet. Every GUI confirmation screen dispatches the packet back to the server
     * @param packet
     */
    @Override
    @OnlyIn(Dist.CLIENT)
    public void run(ClientPlayerEntity entityPlayerSP, PacketConfirmRequest packet)
    {
        final Object connection = entityPlayerSP.connection;
        Minecraft.getInstance().setScreen(new GuiConfirmationScreen(packet.langKey, value -> {
            if (Minecraft.getInstance().player != null && Minecraft.getInstance().player.connection == connection)
                Dispatcher.sendToServer(new PacketConfirmResponse(packet.id, value));
        }));
    }
}
