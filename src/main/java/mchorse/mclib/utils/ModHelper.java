package mchorse.mclib.utils;

import java.net.URI;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.CodeSource;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModContainer;
import net.minecraftforge.fml.loading.moddiscovery.ModFileInfo;

public class ModHelper
{
    public static ModContainer getCallerMod()
    {
        Class<?> caller = getCallerClass(2);
        if (caller == null) return null;

        ModList mods = ModList.get();
        if (mods == null) return null;

        try
        {
            CodeSource source = caller.getProtectionDomain().getCodeSource();
            if (source == null || source.getLocation() == null) return null;
            URI uri = source.getLocation().toURI();
            if ("jar".equals(uri.getScheme()))
            {
                String part = uri.getRawSchemeSpecificPart();
                int separator = part.indexOf("!/");
                if (separator < 0) return null;
                uri = URI.create(part.substring(0, separator));
            }
            if (!"file".equals(uri.getScheme())) return null;
            Path path = Paths.get(uri).toRealPath();
            ModContainer match = null;
            for (ModFileInfo file : mods.getModFiles())
            {
                Path candidate;
                try { candidate = file.getFile().getFilePath().toRealPath(); }
                catch (java.io.IOException e) { continue; }
                if (!path.equals(candidate)) continue;
                if (file.getMods().size() != 1 || match != null) return null;
                match = mods.getModContainerById(file.getMods().get(0).getModId()).orElse(null);
                if (match == null) return null;
            }
            return match;
        }
        catch (java.io.IOException | java.net.URISyntaxException | RuntimeException e)
        {
            return null;
        }
    }

    public static Class<?> getCallerClass(int offset)
    {
        StackTraceElement[] stack = new Exception().getStackTrace();
        if (offset < 0 || offset >= stack.length - 1) return null;
        try
        {
            return Class.forName(stack[offset + 1].getClassName(), false, ModHelper.class.getClassLoader());
        }
        catch (ClassNotFoundException | LinkageError e)
        {
            return null;
        }
    }
}
