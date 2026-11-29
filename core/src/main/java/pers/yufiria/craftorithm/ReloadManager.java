package pers.yufiria.craftorithm;

import crypticlib.CrypticLib;
import crypticlib.CrypticLibBukkit;
import crypticlib.Invoker;
import crypticlib.scheduler.CrypticLibRunnable;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;
import pers.yufiria.craftorithm.api.event.CraftorithmReloadDoneEvent;
import pers.yufiria.craftorithm.config.Languages;
import pers.yufiria.craftorithm.util.LangUtils;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 插件重载管理: 所有重载请求的统一入口, 负责重载队列、代际状态与重载收尾汇合
 */
public enum ReloadManager {

    INSTANCE;

    private final Deque<UUID> pendingReloads = new ArrayDeque<>();
    private volatile UUID senderId;
    private volatile boolean reloading;
    private volatile long generation;
    private volatile long lastProgressNanos;
    private volatile CompletableFuture<Void> recipeCompletion;

    public synchronized boolean reloadPlugin(CommandSender sender) {
        UUID id = sender instanceof Player player ? player.getUniqueId() : Invoker.CONSOLE_UUID;
        pendingReloads.addLast(id);
        if (reloading) return false;
        scheduleNext();
        return true;
    }

    private synchronized void scheduleNext() {
        senderId = pendingReloads.pollFirst();
        reloading = senderId != null;
        if (!reloading) return;
        // Publish the completion before dispatching the lifecycle.  This keeps
        // the RELOAD task safe even when a scheduler invokes it before
        // Craftorithm.whenReload() has run.
        recipeCompletion = new CompletableFuture<>();
        CrypticLibBukkit.scheduler().submit(() -> {
            try {
                Craftorithm.instance().reloadPlugin();
            } catch (Throwable error) {
                CrypticLib.error("Failed to start Craftorithm reload", error);
                CompletableFuture<Void> completion = recipeCompletion;
                if (completion != null) completion.completeExceptionally(error);
                notifySender(senderId, false);
                scheduleNext();
            }
        });
    }

    synchronized void onReloadStart() {
        generation++;
        reloading = true;
        if (recipeCompletion == null || recipeCompletion.isDone()) {
            recipeCompletion = new CompletableFuture<>();
        }
    }

    public synchronized CompletableFuture<Void> ensureRecipeCompletion() {
        if (recipeCompletion == null || recipeCompletion.isDone()) {
            recipeCompletion = new CompletableFuture<>();
        }
        return recipeCompletion;
    }

    public void recordRecipeProgress(CompletableFuture<Void> round) {
        if (round == recipeCompletion) lastProgressNanos = System.nanoTime();
    }

    public long generation() {
        return generation;
    }

    // Start the timeout after CrypticLib has dispatched this round's lifecycle tasks.
    // A slow lifecycle must not overlap a second invocation of the same callbacks.
    void onReloadFinish() {
        CompletableFuture<Void> completion = recipeCompletion;
        UUID sender = senderId;
        if (completion == null) {
            CrypticLib.error("Reload lifecycle finished without a completion future");
            synchronized (this) {
                reloading = false;
                scheduleNext();
            }
            return;
        }
        recordRecipeProgress(completion);
        CrypticLibRunnable timeout = new CrypticLibRunnable() {
            @Override
            public void run() {
                if (System.nanoTime() - lastProgressNanos >= TimeUnit.SECONDS.toNanos(30)) {
                    completion.completeExceptionally(new TimeoutException("No recipe reload progress for 30 seconds"));
                }
            }
        };
        timeout.submitAsyncRepeating(600, 100);
        completion.whenComplete((unused, error) -> {
            timeout.cancel();
            CrypticLibBukkit.scheduler().async().submit(() -> {
                try {
                    if (error == null) {
                        new CraftorithmReloadDoneEvent().call();
                    } else {
                        CrypticLib.error("Recipe reload did not complete", error);
                    }
                    notifySender(sender, error == null);
                } finally {
                    synchronized (this) {
                        if (recipeCompletion == completion) scheduleNext();
                    }
                }
            });
        });
    }

    private void notifySender(UUID id, boolean success) {
        CommandSender sender = resolveSender(id);
        if (sender == null) return;
        Runnable message = () -> LangUtils.sendLang(sender,
            success ? Languages.COMMAND_RELOAD_SUCCESS : Languages.COMMAND_RELOAD_EXCEPTION);
        if (sender instanceof Player player) CrypticLibBukkit.scheduler().entity(player).submit(message);
        else message.run();
    }

    private @Nullable CommandSender resolveSender(UUID id) {
        return id == null || Invoker.CONSOLE_UUID.equals(id) ? Bukkit.getConsoleSender() : Bukkit.getPlayer(id);
    }

    public @Nullable CommandSender getReloader() {
        return resolveSender(senderId);
    }

    public boolean isReloading() {
        return reloading;
    }
}
