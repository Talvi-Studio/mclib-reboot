package mchorse.mclib;

import mchorse.mclib.client.KeyboardHandler;
import mchorse.mclib.client.InputRenderer;
import mchorse.mclib.client.gui.utils.KeybindConfig;
import mchorse.mclib.client.gui.utils.keys.LangKey;
import mchorse.mclib.events.RenderingHandler;
import mchorse.mclib.events.EventHandler;
import mchorse.mclib.utils.ReflectionUtils;
import mchorse.mclib.utils.resources.MultiResourceLocation;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.IReloadableResourceManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraft.resources.IResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@OnlyIn(Dist.CLIENT)
public class ClientProxy extends CommonProxy
{
    public static KeybindConfig keybinds;

    @Override
    public void preInit()
    {
        super.preInit();

        MinecraftForge.EVENT_BUS.register(new KeyboardHandler());
        MinecraftForge.EVENT_BUS.register(new InputRenderer());
        MinecraftForge.EVENT_BUS.register(new RenderingHandler());
        MinecraftForge.EVENT_BUS.register(new EventHandler());

        keybinds = new KeybindConfig();
    }

    @Override
    public void clientInit()
    {
        Minecraft mc = Minecraft.getInstance();

        /* OMG, thank you very much Forge! */
        if (!mc.getMainRenderTarget().isStencilEnabled())
        {
            mc.getMainRenderTarget().enableStencil();
        }

        ((IReloadableResourceManager) mc.getResourceManager()).registerReloadListener((IResourceManagerReloadListener) (manager) ->
        {
            LangKey.lastTime = System.currentTimeMillis();

            if (McLib.multiskinClear.get())
            {
                mc.execute(this::clearMultiTextures);
            }
        });

        this.configs.modules.put(keybinds.id, keybinds);
    }

    private void clearMultiTextures()
    {
        Minecraft mc = Minecraft.getInstance();
        Map<ResourceLocation, ?> map = ReflectionUtils.getTextures(mc.getTextureManager());
        if (map == null)
        {
            McLib.LOGGER.warn("Unable to locate texture cache for multiskin cleanup");
            return;
        }
        List<ResourceLocation> toClear = new ArrayList<ResourceLocation>();

        for (ResourceLocation location : map.keySet())
        {
            if (location instanceof MultiResourceLocation)
            {
                toClear.add(location);
            }
        }

        for (ResourceLocation location : toClear)
        {
            mc.getTextureManager().release(location);
        }
    }
}