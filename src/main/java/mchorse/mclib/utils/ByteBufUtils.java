package mchorse.mclib.utils;
import io.netty.buffer.ByteBuf;
public class ByteBufUtils {
    public static byte[] readByteArray(ByteBuf from) {
        int size=from.readInt();
        if(size<0 || size>1048576 || size>from.readableBytes()) throw new IllegalArgumentException("Invalid array length");
        byte[] array=new byte[size]; from.readBytes(array); return array;
    }
    public static void writeByteArray(ByteBuf to,byte[] array) {
        if(array.length>1048576) throw new IllegalArgumentException("Array too large");
        to.writeInt(array.length); to.writeBytes(array);
    }
}
