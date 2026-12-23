package mchorse.mclib.utils;

import java.util.Arrays;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.item.Items;
import net.minecraft.inventory.EquipmentSlotType;
import net.minecraft.item.ItemStack;
import net.minecraft.util.HandSide;
import net.minecraft.world.World;

/**
 * Dummy entity
 *
 * This class is used in model editor as a player substitution for the model
 * methods.
 */
public class DummyEntity extends LivingEntity
{
    private final ItemStack[] held;
    public ItemStack right;
    public ItemStack left;

    public DummyEntity(World worldIn)
    {
        super(EntityType.ARMOR_STAND, worldIn);

        this.right = new ItemStack(Items.DIAMOND_SWORD);
        this.left = new ItemStack(Items.GOLDEN_SWORD);
        this.held = new ItemStack[] {ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY};
    }

    public void setItems(ItemStack left, ItemStack right)
    {
        this.left = left;
        this.right = right;
    }

    public void toggleItems(boolean toggle)
    {
        int main = EquipmentSlotType.MAINHAND.ordinal();
        int off = EquipmentSlotType.OFFHAND.ordinal();

        if (toggle)
        {
            this.held[main] = this.right;
            this.held[off] = this.left;
        }
        else
        {
            this.held[main] = this.held[off] = ItemStack.EMPTY;
        }
    }

    @Override
    public Iterable<ItemStack> getHandSlots()
    {
        return Arrays.asList(this.held).subList(0, 2);
    }

    @Override
    public Iterable<ItemStack> getArmorSlots()
    {
        return Arrays.asList(this.held).subList(2, 6);
    }

    @Override
    public ItemStack getItemBySlot(EquipmentSlotType slotIn)
    {
        return this.held[slotIn.ordinal()];
    }

    @Override
    public void setItemSlot(EquipmentSlotType slotIn, ItemStack stack)
    {
        this.held[slotIn.ordinal()] = stack;
    }

    @Override
    public HandSide getMainArm()
    {
        return HandSide.RIGHT;
    }
}