package com.buildbox.desktop

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.nio.file.FileSystems
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.StandardWatchEventKinds.ENTRY_CREATE
import java.nio.file.StandardWatchEventKinds.ENTRY_DELETE
import kotlinx.coroutines.CancellationException
import java.nio.file.StandardWatchEventKinds.ENTRY_MODIFY
import java.nio.file.StandardWatchEventKinds.OVERFLOW
import java.nio.file.WatchKey
import java.nio.file.WatchService
import java.nio.file.attribute.BasicFileAttributes
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Event-driven WatchService directory watcher with debounce, OVERFLOW rescan,
 * file-stability check, and per-repo/branch push serialization lock.
 */
object WorkspaceWatchCoordinator {
    private val ignoredDirs = setOf(".git", ".gradle", "build", "node_modules", ".idea", "dist-out", "dist-out-installer")
    private val pushLocks = ConcurrentHashMap<String, Mutex>()

    fun lockFor(repoFullName: String, branch: String): Mutex {
        return pushLocks.computeIfAbsent("${repoFullName.trim().lowercase()}:$branch") { Mutex() }
    }

    fun startRuleWatcher(
        scope: CoroutineScope,
        rule: WatchRule,
        debounceMs: Long = 1500L,
        onChanged: suspend (WatchRule) -> Unit
    ): Job {
        return scope.launch(Dispatchers.IO) {
            val rootDir = File(rule.localPath)
            if (!rootDir.exists() || !rootDir.isDirectory) return@launch

            var watchService: WatchService? = null
            try {
                val ws = FileSystems.getDefault().newWatchService()
                watchService = ws
                val keyToDir = HashMap<WatchKey, Path>()
                registerRecursive(rootDir.toPath(), ws, keyToDir)

                var pendingChangeAtMs = 0L
                while (isActive) {
                    val key = ws.poll(400, TimeUnit.MILLISECONDS)
                    if (key != null) {
                        var sawMeaningfulEvent = false
                        for (event in key.pollEvents()) {
                            val kind = event.kind()
                            if (kind == OVERFLOW) {
                                keyToDir.clear()
                                registerRecursive(rootDir.toPath(), ws, keyToDir)
                                sawMeaningfulEvent = true
                                continue
                            }
                            val dir = keyToDir[key] ?: continue
                            val rel = event.context() as? Path ?: continue
                            val fullPath = dir.resolve(rel)
                            val name = rel.fileName?.toString().orEmpty()
                            if (name in ignoredDirs || SecretExclusionRules.isSensitiveUploadPath(name)) {
                                continue
                            }
                            if (kind == ENTRY_CREATE && Files.isDirectory(fullPath)) {
                                registerRecursive(fullPath, ws, keyToDir)
                            }
                            sawMeaningfulEvent = true
                        }
                        if (!key.reset()) {
                            keyToDir.remove(key)
                        }
                        if (sawMeaningfulEvent) {
                            pendingChangeAtMs = System.currentTimeMillis()
                        }
                    }

                    if (pendingChangeAtMs > 0L && (System.currentTimeMillis() - pendingChangeAtMs) >= debounceMs) {
                        pendingChangeAtMs = 0L
                        if (waitForDirectoryStability(rootDir)) {
                            onChanged(rule)
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                // Fallback if OS WatchService limit is hit
            } finally {
                runCatching { watchService?.close() }
            }
        }
    }

    private fun registerRecursive(
        start: Path,
        ws: WatchService,
        keyToDir: MutableMap<WatchKey, Path>
    ) {
        if (!Files.exists(start) || !Files.isDirectory(start)) return
        Files.walkFileTree(start, object : SimpleFileVisitor<Path>() {
            override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                val name = dir.fileName?.toString().orEmpty()
                if (name in ignoredDirs) return FileVisitResult.SKIP_SUBTREE
                if (Files.isSymbolicLink(dir)) return FileVisitResult.SKIP_SUBTREE
                runCatching {
                    val key = dir.register(ws, ENTRY_CREATE, ENTRY_MODIFY, ENTRY_DELETE)
                    keyToDir[key] = dir
                }
                return FileVisitResult.CONTINUE
            }
        })
    }

    private suspend fun waitForDirectoryStability(dir: File): Boolean {
        val snap1 = quickSizeAndMtime(dir)
        delay(350L)
        val snap2 = quickSizeAndMtime(dir)
        return snap1 == snap2
    }

    private fun quickSizeAndMtime(dir: File): Pair<Int, Long> {
        var count = 0
        var acc = 17L
        dir.walkTopDown()
            .onEnter { it.name !in ignoredDirs && !Files.isSymbolicLink(it.toPath()) }
            .filter { it.isFile }
            .take(5000)
            .forEach { f ->
                count++
                acc = acc * 31L + f.length() + f.lastModified()
            }
        return count to acc
    }

    suspend fun <T> withPushLock(repoFullName: String, branch: String, block: suspend () -> T): T {
        return lockFor(repoFullName, branch).withLock { block() }
    }
}
