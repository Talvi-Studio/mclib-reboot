package mchorse.mclib.config;

import mchorse.mclib.config.values.GenericBaseValue;
import mchorse.mclib.config.values.Value;
import net.minecraft.server.MinecraftServer;
import java.util.*;
import mchorse.mclib.McLib;

/** Server-side config transaction. Callers authorize and stage under the config lock. */
public final class ConfigUpdateService {
    private ConfigUpdateService() {}

    public static final class PersistenceException extends RuntimeException {
        private PersistenceException(Throwable cause) { super("Config persistence failed", cause); }
    }

    private static GenericBaseValue<?> detached(GenericBaseValue<?> live) {
        GenericBaseValue<?> copy = live.copy();
        if (copy == null || copy == live || copy.getClass() != live.getClass())
            throw new IllegalStateException("Invalid config copy contract");
        copy.setConfig(null);
        copy.removeAllSubValues();
        return copy;
    }

    public static final class Change {
        private final GenericBaseValue<?> live, candidate;
        private Change(GenericBaseValue<?> live) {
            this.live = Objects.requireNonNull(live);
            this.candidate = detached(live);
        }
        public GenericBaseValue<?> candidate() { return candidate; }
    }

    /** Execute staging and commit in one synchronized scope. */
    public static final class Transaction implements AutoCloseable {
        private final Config config;
        private final List<Change> changes = new ArrayList<>();
        private boolean closed;
        private Transaction(Config config) {
            this.config = Objects.requireNonNull(config);
            check();
        }
        private void check() {
            if (closed || !Thread.holdsLock(config))
                throw new IllegalStateException("Closed transaction or missing config lock");
        }
        public Change stage(GenericBaseValue<?> live) {
            check();
            Change change = new Change(live);
            changes.add(change);
            return change;
        }
        public void commit() {
            check();
            closed = true;
            ConfigUpdateService.commit(config, changes);
        }
        @Override public void close() { closed = true; changes.clear(); }
    }

    public static Transaction begin(Config config) { return new Transaction(config); }

    private static void commit(Config config, List<Change> changes) {
        if (config.file == null) throw new IllegalStateException("Server config file required");
        if (config.isTransactionQuarantined()) throw new IllegalStateException("Config requires recovery");
        Set<GenericBaseValue<?>> seen = Collections.newSetFromMap(new IdentityHashMap<GenericBaseValue<?>, Boolean>());
        Set<Value> members = Collections.newSetFromMap(new IdentityHashMap<Value, Boolean>());
        Deque<Value> pending = new ArrayDeque<>(config.values.values());
        while (!pending.isEmpty()) {
            Value value = pending.removeFirst();
            if (members.add(value)) pending.addAll(value.getSubValues());
        }
        for (Change change : changes) {
            if (!members.contains(change.live) || change.live.isClientSide() || !seen.add(change.live))
                throw new IllegalArgumentException("Invalid config change");
            change.live.validateNetworkValue(change.candidate);
        }
        if (changes.isEmpty()) return;
        List<GenericBaseValue<?>> backups = new ArrayList<>();
        for (Change change : changes) {
            GenericBaseValue<?> backup = detached(change.live);
            if (backup == change.candidate) throw new IllegalStateException("Aliased config copy");
            backups.add(backup);
        }
        config.beginNetworkTransaction();
        int applied = 0;
        try {
            for (; applied < changes.size(); applied++) {
                Change change = changes.get(applied);
                change.live.copy(change.candidate);
            }
            try {
                if (!config.save(config.file)) throw new IllegalStateException("Config persistence failed");
            } catch (RuntimeException failure) {
                throw new PersistenceException(failure);
            }
        } catch (RuntimeException failure) {
            for (int i = Math.min(applied, changes.size()-1); i >= 0; i--) {
                Change change = changes.get(i);
                try { change.live.copy(backups.get(i)); }
                catch (RuntimeException rollback) {
                    failure.addSuppressed(rollback);
                    config.quarantineTransaction();
                    McLib.LOGGER.error("Config rollback failed: " + config.id, rollback);
                }
            }
            throw failure;
        } finally { config.endNetworkTransaction(); }
    }

    /** Only call after a successful commit, on the server thread. */
    public static void synchronize(Config config, MinecraftServer server) {
        try {
            if (config.hasSyncable()) ConfigManager.synchronizeConfig(config.filterSyncable(), server);
        } catch (RuntimeException failure) {
            McLib.LOGGER.error("Config saved but synchronization failed: " + config.id, failure);
        }
    }
}
