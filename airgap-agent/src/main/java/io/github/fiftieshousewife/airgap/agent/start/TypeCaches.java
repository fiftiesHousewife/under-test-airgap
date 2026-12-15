package io.github.fiftieshousewife.airgap.agent.start;

import java.util.Map;
import java.util.WeakHashMap;
import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.pool.TypePool;

// The types the hooks' matchers have read, kept from one class's loading to the next, a cache for each class loader.
// The matchers that ask for a class's super types (a JDBC driver's, a data source's) would otherwise read every super
// type of every class as it loads, java.lang.Object's included, from its class file again. A loader is held weakly, and
// its cache by a soft reference, so neither keeps a loader the application has finished with, such as a redeployed
// web application's.
final class TypeCaches extends AgentBuilder.PoolStrategy.WithTypePoolCache {

    private final Map<ClassLoader, TypePool.CacheProvider> caches = new WeakHashMap<>();
    private final TypePool.CacheProvider bootstrap = new TypePool.CacheProvider.Simple.UsingSoftReference();

    TypeCaches() {
        super(TypePool.Default.ReaderMode.FAST);
    }

    @Override
    protected TypePool.CacheProvider locate(final ClassLoader loader) {
        if (loader == null) {
            return bootstrap;
        }
        synchronized (caches) {
            return caches.computeIfAbsent(loader, ignoredAny -> new TypePool.CacheProvider.Simple.UsingSoftReference());
        }
    }
}
