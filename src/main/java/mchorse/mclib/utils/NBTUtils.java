package mchorse.mclib.utils;

import net.minecraft.nbt.FloatNBT;
import net.minecraft.nbt.ListNBT;

import javax.vecmath.Vector3f;

/**
 * NBT utils 
 */
public class NBTUtils
{
    public static void readFloatList(ListNBT list, float[] array)
    {
        int count = Math.min(array.length, list.size());

        for (int i = 0; i < count; i++)
        {
            array[i] = list.getFloat(i);
        }
    }

    public static ListNBT writeFloatList(ListNBT list, float[] array)
    {
        for (int i = 0; i < array.length; i++)
        {
            list.add(FloatNBT.valueOf(array[i]));
        }

        return list;
    }

    public static void readFloatList(ListNBT list, Vector3f vector)
    {
        if (list.size() != 3)
        {
            return;
        }

        vector.x = list.getFloat(0);
        vector.y = list.getFloat(1);
        vector.z = list.getFloat(2);
    }

    public static ListNBT writeFloatList(ListNBT list, Vector3f vector)
    {
        list.add(FloatNBT.valueOf(vector.x));
        list.add(FloatNBT.valueOf(vector.y));
        list.add(FloatNBT.valueOf(vector.z));

        return list;
    }

}
