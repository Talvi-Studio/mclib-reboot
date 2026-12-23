package mchorse.mclib.utils;

import java.util.function.Predicate;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.EntityRayTraceResult;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.util.math.vector.Vector3d;

import javax.annotation.Nullable;
import java.util.List;

public class RayTracing
{
    /**
     * Get the entity at which given player is looking at
     */
    public static Entity getTargetEntity(Entity input, double maxReach)
    {
        RayTraceResult result = rayTraceWithEntity(input, maxReach);

        return result instanceof EntityRayTraceResult ? ((EntityRayTraceResult) result).getEntity() : null;
    }

    /**
     * Kind of like rayTrace method, but as well it takes into account entity
     * ray tracing
     */
    public static RayTraceResult rayTraceWithEntity(Entity input, double maxReach)
    {
        double blockDistance = maxReach;

        RayTraceResult result = rayTrace(input, maxReach, 1.0F);
        Vector3d eyes = new Vector3d(input.getX(), input.getY() + input.getEyeHeight(), input.getZ());

        if (result != null && result.getType() == RayTraceResult.Type.BLOCK)
        {
            blockDistance = result.getLocation().distanceTo(eyes);
        }

        Vector3d look = input.getViewVector(1.0F);
        Vector3d max = eyes.add(look.x * maxReach, look.y * maxReach, look.z * maxReach);
        Vector3d hit = null;
        Entity target = null;

        float area = 1.0F;

        List<Entity> list = input.level.getEntities(input, input.getBoundingBox().expandTowards(look.x * maxReach, look.y * maxReach, look.z * maxReach).inflate(area, area, area), new Predicate<Entity>()
        {
            @Override
            public boolean test(@Nullable Entity entity)
            {
                return entity != null && entity.canBeCollidedWith();
            }
        });

        double entityDistance = blockDistance;

        for (int i = 0; i < list.size(); ++i)
        {
            Entity entity = list.get(i);

            if (entity == input)
            {
                continue;
            }

            AxisAlignedBB aabb = entity.getBoundingBox().inflate(entity.getPickRadius());
            Vector3d intercept = aabb.clip(eyes, max).orElse(null);

            if (aabb.contains(eyes))
            {
                if (entityDistance >= 0.0D)
                {
                    hit = intercept == null ? eyes : intercept;
                    target = entity;
                    entityDistance = 0.0D;
                }
            }
            else if (intercept != null)
            {
                double eyesDistance = eyes.distanceTo(intercept);

                if (eyesDistance < entityDistance || entityDistance == 0.0D)
                {
                    if (entity.getRootVehicle() == input.getRootVehicle() && !input.canRiderInteract())
                    {
                        if (entityDistance == 0.0D)
                        {
                            hit = intercept;
                            target = entity;
                        }
                    }
                    else
                    {
                        hit = intercept;
                        target = entity;
                        entityDistance = eyesDistance;
                    }
                }
            }
        }

        if (target != null)
        {
            result = new EntityRayTraceResult(target, hit);
        }

        return result;
    }

    /**
     * This method is extracted from {@link Entity} class, because it was marked
     * as client side only code.
     */
    public static RayTraceResult rayTrace(Entity input, double blockReachDistance, float partialTicks)
    {
        Vector3d eyePos = new Vector3d(input.getX(), input.getY() + input.getEyeHeight(), input.getZ());
        Vector3d eyeDir = input.getViewVector(partialTicks);
        Vector3d eyeReach = eyePos.add(eyeDir.x * blockReachDistance, eyeDir.y * blockReachDistance, eyeDir.z * blockReachDistance);

        return input.level.clip(new RayTraceContext(eyePos, eyeReach, RayTraceContext.BlockMode.OUTLINE, RayTraceContext.FluidMode.NONE, input));
    }
}
