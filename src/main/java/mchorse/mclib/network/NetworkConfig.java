package mchorse.mclib.network;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
public final class NetworkConfig {
    private static final ForgeConfigSpec.Builder B = new ForgeConfigSpec.Builder();
    public static final ForgeConfigSpec.IntValue PER_PLAYER = B.comment("Recommended 32; increasing retains more callbacks per player.").defineInRange("confirmations.maxConfirmationsPerPlayer",32,1,256);
    public static final ForgeConfigSpec.IntValue GLOBAL = B.comment("Recommended 4096; higher values increase retained memory.").defineInRange("confirmations.maxConfirmationsGlobal",4096,1,16384);
    public static final ForgeConfigSpec.IntValue TIMEOUT = B.comment("Recommended 300 seconds; higher values retain stale actions longer.").defineInRange("confirmations.confirmationTimeoutSeconds",300,1,1800);
    public static final ForgeConfigSpec.IntValue CLEANUP = B.comment("Recommended 1000 ms; higher values delay cleanup.").defineInRange("maintenance.cleanupIntervalMillis",1000,100,10000);
    public static final ForgeConfigSpec.IntValue CALLBACKS = B.comment("Recommended 256; increasing retains more client callbacks.").defineInRange("callbacks.maxPendingCallbacks",256,1,4096);
    public static final ForgeConfigSpec.IntValue REQUEST_TIMEOUT = B.comment("Recommended 30 seconds; increasing retains stale requests longer.").defineInRange("callbacks.requestTimeoutSeconds",30,1,300);
    public static final ForgeConfigSpec.IntValue ANSWER_BYTES = B.comment("Recommended 1048576 bytes; increasing raises memory and bandwidth costs. Both peers enforce their local limit.").defineInRange("serialization.maxAnswerPayloadBytes",1048576,1024,2097152);
    public static final ForgeConfigSpec.IntValue PACKETS_RATE = B.comment("Recommended 100 packets/s per connection; higher values increase CPU load.").defineInRange("rateLimiting.packetsPerSecond",100,1,2000);
    public static final ForgeConfigSpec.IntValue PACKETS_BURST = B.comment("Recommended 200; higher bursts increase peak load.").defineInRange("rateLimiting.packetBurst",200,1,4000);
    public static final ForgeConfigSpec.IntValue TYPE_RATE = B.comment("Recommended 40 packets/s per type.").defineInRange("rateLimiting.perTypePerSecond",40,1,2000);
    public static final ForgeConfigSpec.IntValue TYPE_BURST = B.comment("Recommended 80 per type.").defineInRange("rateLimiting.perTypeBurst",80,1,4000);
    public static final ForgeConfigSpec.IntValue QUEUE_CONNECTION = B.comment("Recommended 64 queued tasks per connection; higher values retain more memory.").defineInRange("rateLimiting.maxQueuedPerConnection",64,1,1024);
    public static final ForgeConfigSpec.IntValue QUEUE_GLOBAL = B.comment("Recommended 512 queued tasks per logical side; higher values retain more memory.").defineInRange("rateLimiting.maxQueuedGlobal",512,1,8192);
    public static final ForgeConfigSpec.IntValue CONFIG_BYTES = B.comment("Recommended 1048576; larger payloads increase memory pressure.").defineInRange("serialization.maxConfigBytes",1048576,1024,2097152);
    public static final ForgeConfigSpec.IntValue TREE_DEPTH = B.comment("Recommended 32; increasing raises recursion risk.").defineInRange("serialization.maxTreeDepth",32,4,64);
    public static final ForgeConfigSpec.IntValue TREE_NODES = B.comment("Recommended 4096; increasing raises CPU and memory costs.").defineInRange("serialization.maxTreeNodes",4096,64,16384);
    public static final ForgeConfigSpec.IntValue COLLECTION = B.comment("Recommended 1024; local per-type ceilings also apply.").defineInRange("serialization.maxCollectionEntries",1024,16,4096);
    public static final ForgeConfigSpec.IntValue QUEUE_BYTES_CONNECTION = B.comment("Recommended 8 MiB of queued wire payload per connection; decoded objects may use more memory.").defineInRange("rateLimiting.maxQueuedBytesPerConnection",8388608,2097152,67108864);
    public static final ForgeConfigSpec.IntValue QUEUE_BYTES_GLOBAL = B.comment("Recommended 64 MiB per logical side; raising this increases retained memory.").defineInRange("rateLimiting.maxQueuedBytesGlobal",67108864,2097152,268435456);
    public static final ForgeConfigSpec.IntValue RECONNECT_SECONDS = B.comment("Retain server rate state after disconnect; shorter periods permit faster resets.").defineInRange("rateLimiting.reconnectRetentionSeconds",120,10,1800);
    public static final ForgeConfigSpec.IntValue RETAINED_PLAYERS = B.comment("Maximum retained player rate states; new states are rejected at capacity until cleanup.").defineInRange("rateLimiting.maxRetainedPlayers",4096,128,16384);
    private static final ForgeConfigSpec SPEC = B.build();
    public static void register() { ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON,SPEC,"mclib-network.toml"); }
    public static void warnElevatedLimits() {
        if (QUEUE_BYTES_CONNECTION.get()>8388608 || QUEUE_BYTES_GLOBAL.get()>67108864 || QUEUE_CONNECTION.get()>64 || QUEUE_GLOBAL.get()>512 || CONFIG_BYTES.get()>1048576 || ANSWER_BYTES.get()>1048576 || TREE_DEPTH.get()>32 || TREE_NODES.get()>4096 || COLLECTION.get()>1024 || PACKETS_RATE.get()>100 || PACKETS_BURST.get()>200 || TYPE_RATE.get()>40 || TYPE_BURST.get()>80 || GLOBAL.get()>4096 || PER_PLAYER.get()>32 || CALLBACKS.get()>256 || TIMEOUT.get()>300 || REQUEST_TIMEOUT.get()>30 || RETAINED_PLAYERS.get()>4096 || RECONNECT_SECONDS.get()<120) {
            mchorse.mclib.McLib.LOGGER.warn("McLib network limits exceed recommended safety settings or shorten reconnect retention; review mclib-network.toml.");
        }
    }
    private NetworkConfig() {}
}
