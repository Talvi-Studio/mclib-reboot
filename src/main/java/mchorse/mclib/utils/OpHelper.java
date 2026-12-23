package mchorse.mclib.utils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.player.ClientPlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

public class OpHelper
{
    /**
     * Minimum OP level according to vanilla code
     */
    public static final int VANILLA_OP_LEVEL = 2;

    @OnlyIn(Dist.CLIENT)
    public static int getPlayerOpLevel()
    {
        ClientPlayerEntity player = Minecraft.getInstance().player;

        if (player != null)
        {
            for (int level = 4; level > 0; --level)
            {
                if (player.hasPermissions(level)) return level;
            }
        }

        return 0;
    }

    @OnlyIn(Dist.CLIENT)
    public static boolean isPlayerOp()
    {
        return isOp(getPlayerOpLevel());
    }

    public static boolean isPlayerOp(ServerPlayerEntity player)
    {
        return player != null && player.hasPermissions(VANILLA_OP_LEVEL);
    }

    public static boolean isOp(int opLevel)
    {
        return opLevel >= VANILLA_OP_LEVEL;
    }
}
