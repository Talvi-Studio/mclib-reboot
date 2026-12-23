package mchorse.mclib.network.mclib.common;

import io.netty.buffer.ByteBuf;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.PacketBuffer;
import mchorse.mclib.network.IMcLibMessage;

public class PacketDropItem extends mchorse.mclib.network.DeferredMessage
{
    public ItemStack stack = ItemStack.EMPTY;

    public PacketDropItem()
    {}

    public PacketDropItem(ItemStack stack)
    {
        this.stack = stack;
    }

    @Override
    public void fromBytes(ByteBuf buf)
    {
        CompoundNBT tagCompound = new PacketBuffer(buf).readNbt();

        this.stack = tagCompound == null ? ItemStack.EMPTY : ItemStack.of(tagCompound);
    }

    @Override
    public void toBytes(ByteBuf buf)
    {
        new PacketBuffer(buf).writeNbt(this.stack.isEmpty() ? null : this.stack.save(new CompoundNBT()));
    }
}