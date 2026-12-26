package fr.mountain.mixin;

import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicReferenceFieldUpdater;
import java.util.concurrent.locks.ReentrantLock;
import net.minecraft.ReportedException;
import net.minecraft.util.ThreadingDetector;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Every container of blocks carries a detector of simultaneous accesses, made of two locks and their queues: half the memory of the
 * empty sections, seven hundred times per column. One field does the same: it holds the thread at work, and the second one fails.
 */
@Mixin(ThreadingDetector.class)
abstract class Detector {
    @Unique
    private static final AtomicReferenceFieldUpdater<ThreadingDetector, Thread> MOUNTAIN_AT_WORK = AtomicReferenceFieldUpdater
        .newUpdater(ThreadingDetector.class, Thread.class, "mountainAtWork");
    /** Stand in the fields of the original, which nothing uses any more. */
    @Unique
    private static final Semaphore MOUNTAIN_IDLE = new Semaphore(1);
    @Unique
    private static final ReentrantLock MOUNTAIN_UNUSED = new ReentrantLock();
    @Unique
    private volatile Thread mountainAtWork;
    @Shadow
    @Final
    private String name;

    @Shadow
    public static ReportedException makeThreadingException(String name, Thread other) {
        throw new AssertionError();
    }

    @Redirect(method = "<init>", at = @At(value = "NEW", target = "java/util/concurrent/Semaphore"))
    private Semaphore mountainNoQueue(int n) {
        return MOUNTAIN_IDLE;
    }

    @Redirect(method = "<init>", at = @At(value = "NEW", target = "java/util/concurrent/locks/ReentrantLock"))
    private ReentrantLock mountainNoLock() {
        return MOUNTAIN_UNUSED;
    }

    @Inject(method = "checkAndLock", at = @At("HEAD"), cancellable = true)
    private void mountainEnter(CallbackInfo ci) {
        if (!MOUNTAIN_AT_WORK.compareAndSet((ThreadingDetector) (Object) this, null, Thread.currentThread())) {
            throw makeThreadingException(name, mountainAtWork);
        }
        ci.cancel();
    }

    @Inject(method = "checkAndUnlock", at = @At("HEAD"), cancellable = true)
    private void mountainLeave(CallbackInfo ci) {
        MOUNTAIN_AT_WORK.lazySet((ThreadingDetector) (Object) this, null);
        ci.cancel();
    }
}
