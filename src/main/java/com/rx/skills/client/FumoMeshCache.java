package com.rx.skills.client;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

import com.rx.skills.FumoVariant;
import com.rx.skills.RxSkillsMod;

/**
 * Fumo 网格缓存（v1.7.6 新增）。
 * <p>
 * 解析 1MB 级 {@code poly_mesh} JSON 有明显耗时，全部放到单线程后台队列里做：
 * 渲染器只在缓存命中时绘制，未命中就请求一次异步加载并跳过本帧，避免卡主线程。
 */
public final class FumoMeshCache {

    private static final Map<FumoVariant, FumoMesh> CACHE = new ConcurrentHashMap<>();
    private static final Map<FumoVariant, AtomicBoolean> LOADING = new ConcurrentHashMap<>();
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "FumoMeshLoader");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        return thread;
    });

    private FumoMeshCache() {
    }

    /** 已加载的网格；尚未完成时返回 null。 */
    public static FumoMesh get(FumoVariant variant) {
        return CACHE.get(variant);
    }

    /** 请求异步加载（幂等：同一变体只会排队一次）。 */
    public static void requestLoad(FumoVariant variant) {
        if (CACHE.containsKey(variant)) {
            return;
        }
        AtomicBoolean flag = LOADING.computeIfAbsent(variant, key -> new AtomicBoolean(false));
        if (!flag.compareAndSet(false, true)) {
            return;
        }
        EXECUTOR.execute(() -> {
            try {
                long start = System.currentTimeMillis();
                FumoMesh mesh = FumoMesh.load(variant);
                CACHE.put(variant, mesh);
                RxSkillsMod.LOGGER.info("[ForgeBreach] Fumo 模型已加载: {} 三角面={} 耗时={}ms",
                        variant.id(), mesh.triangleCount(), System.currentTimeMillis() - start);
            } catch (Exception e) {
                RxSkillsMod.LOGGER.error("[ForgeBreach] Fumo 模型加载失败: " + variant.id(), e);
            } finally {
                flag.set(false);
            }
        });
    }

    /** 预取全部变体（进入世界时调用，后台线程执行）。 */
    public static void preloadAll() {
        for (FumoVariant variant : FumoVariant.values()) {
            requestLoad(variant);
        }
    }
}
