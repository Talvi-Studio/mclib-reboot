package mchorse.mclib.utils.resources;

import com.google.gson.JsonElement;
import mchorse.mclib.utils.ICopy;
import net.minecraft.nbt.INBT;
import net.minecraft.util.ResourceLocation;

public interface IWritableLocation<T> extends ICopy<T>
{
    public void fromNbt(INBT nbt) throws Exception;

    public void fromJson(JsonElement element) throws Exception;

    public INBT writeNbt();

    public JsonElement writeJson();
}