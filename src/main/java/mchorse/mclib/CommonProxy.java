package mchorse.mclib;

import mchorse.mclib.client.gui.utils.Icons;
import mchorse.mclib.config.ConfigHandler;
import mchorse.mclib.config.ConfigManager;
import mchorse.mclib.events.RegisterPermissionsEvent;
import mchorse.mclib.network.mclib.Dispatcher;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.File;

public class CommonProxy
{
    public ConfigManager configs = new ConfigManager();
    public File configFolder;

    public void preInit()
    {
        this.configFolder = FMLPaths.CONFIGDIR.get().toFile();

        Dispatcher.register();

        MinecraftForge.EVENT_BUS.register(new ConfigHandler());
    }

    public void init()
    {
        this.configs.register(this.configFolder);

        RegisterPermissionsEvent permissions = new RegisterPermissionsEvent();

        /* let the mods register their permissions */
        McLib.EVENT_BUS.post(permissions);

        permissions.loadPermissions();

        Icons.register();

    }
    /** Client lifecycle hook; the common proxy has no client work. */
    public void clientInit()
    {}
}
