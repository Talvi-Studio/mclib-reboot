package mchorse.mclib.permissions;

import io.netty.buffer.ByteBuf;
import mchorse.mclib.network.IByteBufSerializable;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.server.permission.DefaultPermissionLevel;
import net.minecraftforge.server.permission.PermissionAPI;

import java.util.ArrayList;
import java.util.List;

public class PermissionCategory implements IByteBufSerializable
{
    private String name;
    private final List<PermissionCategory> children = new ArrayList<>();
    private PermissionCategory parent;
    /**
     * If null, then this permission takes the level of the parent
     */
    private DefaultPermissionLevel level;

    public PermissionCategory(String name)
    {
        this(name, null);
    }

    public PermissionCategory(String name, DefaultPermissionLevel level)
    {
        this.name = name;
        this.level = level;
    }

    private PermissionCategory()
    {

    }

    public boolean playerHasPermission(PlayerEntity player)
    {
        return PermissionAPI.hasPermission(player, this.toString());
    }

    public void addChild(PermissionCategory category)
    {
        this.children.add(category);
        category.parent = this;
    }

    public boolean hasChildren()
    {
        return !this.children.isEmpty();
    }

    public List<PermissionCategory> getChildren()
    {
        return new ArrayList<>(this.children);
    }

    /**
     * @return the parent or null if no parent is present.
     */
    public PermissionCategory getParent()
    {
        return this.parent;
    }

    /**
     * Gets the default permission based on this or the parent's default permission level.
     * @return the permission level of this permission or if null of the parent.
     *         If no parent above has a default permission level, this method will return {@link DefaultPermissionLevel#NONE}
     */
    public DefaultPermissionLevel getDefaultPermission()
    {
        if (this.level == null)
        {
            return (this.parent != null) ? this.parent.getDefaultPermission() : DefaultPermissionLevel.NONE;
        }

        return this.level;
    }

    @Override
    public String toString()
    {
        return (this.parent != null ? this.parent + "." : "") + this.name;
    }

    @Override
    public void fromBytes(ByteBuf buffer)
    {
        mchorse.mclib.network.DecodeLimits.enter();
        try {

        this.name = new PacketBuffer(buffer).readUtf(32767);
        this.level = mchorse.mclib.network.DecodeLimits.ordinal(DefaultPermissionLevel.values(), buffer.readInt());

        this.children.clear();
        int size = mchorse.mclib.network.DecodeLimits.count(buffer, 1024);

        for (int i = 0; i < size; i++)
        {
            PermissionCategory child = new PermissionCategory();

            child.fromBytes(buffer);

            this.addChild(child);
        }

        } finally { mchorse.mclib.network.DecodeLimits.exit(); }
    }

    @Override
    public void toBytes(ByteBuf buffer)
    {
        new PacketBuffer(buffer).writeUtf(this.name, 32767);
        buffer.writeInt(this.level.ordinal());

        buffer.writeInt(this.children.size());

        for (PermissionCategory category : this.children)
        {
            category.toBytes(buffer);
        }
    }
}
