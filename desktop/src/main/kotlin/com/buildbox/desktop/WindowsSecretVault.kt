package com.buildbox.desktop

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Base64
import java.util.concurrent.TimeUnit

/**
 * Protected token storage backed by Windows DPAPI (CurrentUser scope via .NET ProtectedData
 * over stdin/stdout, never passing secrets on CLI arguments) with an abstract backend
 * for deterministic unit testing and non-Windows fallback.
 */
interface SecretVaultBackend {
    val backendName: String
    fun protect(plainBytes: ByteArray): ByteArray
    fun unprotect(protectedBytes: ByteArray): ByteArray
}

object WindowsDpapiBackend : SecretVaultBackend {
    override val backendName: String = "Windows-DPAPI-CurrentUser"

    private val isWindows: Boolean
        get() = System.getProperty("os.name").orEmpty().contains("win", ignoreCase = true)

    override fun protect(plainBytes: ByteArray): ByteArray {
        if (!isWindows) {
            error("Windows DPAPI is only available on Windows hosts")
        }
        val b64In = Base64.getEncoder().encodeToString(plainBytes)
        val psScript = """
            Add-Type -AssemblyName System.Security
            ${'$'}raw = [Console]::In.ReadToEnd().Trim()
            ${'$'}bytes = [Convert]::FromBase64String(${'$'}raw)
            ${'$'}enc = [System.Security.Cryptography.ProtectedData]::Protect(${'$'}bytes, ${'$'}null, [System.Security.Cryptography.DataProtectionScope]::CurrentUser)
            [Console]::Out.Write([Convert]::ToBase64String(${'$'}enc))
        """.trimIndent()
        val outB64 = runPowerShellWithStdin(psScript, b64In)
        return Base64.getDecoder().decode(outB64.trim())
    }

    override fun unprotect(protectedBytes: ByteArray): ByteArray {
        if (!isWindows) {
            error("Windows DPAPI is only available on Windows hosts")
        }
        val b64In = Base64.getEncoder().encodeToString(protectedBytes)
        val psScript = """
            Add-Type -AssemblyName System.Security
            ${'$'}raw = [Console]::In.ReadToEnd().Trim()
            ${'$'}bytes = [Convert]::FromBase64String(${'$'}raw)
            ${'$'}dec = [System.Security.Cryptography.ProtectedData]::Unprotect(${'$'}bytes, ${'$'}null, [System.Security.Cryptography.DataProtectionScope]::CurrentUser)
            [Console]::Out.Write([Convert]::ToBase64String(${'$'}dec))
        """.trimIndent()
        val outB64 = runPowerShellWithStdin(psScript, b64In)
        return Base64.getDecoder().decode(outB64.trim())
    }

    private fun runPowerShellWithStdin(script: String, stdinText: String): String {
        val encodedCmd = Base64.getEncoder().encodeToString(script.toByteArray(Charsets.UTF_16LE))
        val proc = ProcessBuilder(
            "powershell.exe",
            "-NoProfile",
            "-NonInteractive",
            "-ExecutionPolicy", "Bypass",
            "-EncodedCommand", encodedCmd
        ).redirectErrorStream(false).start()

        proc.outputStream.bufferedWriter(Charsets.UTF_8).use { w ->
            w.write(stdinText)
            w.flush()
        }
        val stdout = proc.inputStream.bufferedReader(Charsets.UTF_8).readText()
        val stderr = proc.errorStream.bufferedReader(Charsets.UTF_8).readText()
        val finished = proc.waitFor(10, TimeUnit.SECONDS)
        if (!finished) {
            proc.descendants().forEach { it.destroyForcibly() }
            proc.destroyForcibly()
            error("DPAPI helper timed out")
        }
        if (proc.exitValue() != 0) {
            error("DPAPI helper failed (${proc.exitValue()}): ${HarnessSecretRedactor.redact(stderr).take(200)}")
        }
        return stdout
    }
}

class WindowsSecretVault(
    private val vaultFile: File = File(System.getProperty("user.home"), ".buildbox/token.dpapi"),
    private val backend: SecretVaultBackend = WindowsDpapiBackend
) {
    private val lock = Any()

    fun saveToken(token: String): Result<Unit> = synchronized(lock) {
        runCatching {
            val clean = token.trim()
            if (clean.isEmpty()) {
                clearToken()
                return@runCatching
            }
            vaultFile.parentFile?.mkdirs()
            val protectedBytes = backend.protect(clean.toByteArray(Charsets.UTF_8))
            val b64 = Base64.getEncoder().encodeToString(protectedBytes)
            writeAtomicRestricted(vaultFile, "${backend.backendName}:$b64")
        }
    }

    fun loadToken(): String = synchronized(lock) {
        if (!vaultFile.exists() || !vaultFile.isFile) return ""
        return runCatching {
            val raw = vaultFile.readText(Charsets.UTF_8).trim()
            if (raw.isBlank()) return@runCatching ""
            val payloadB64 = raw.substringAfter(':', raw)
            val protectedBytes = Base64.getDecoder().decode(payloadB64)
            String(backend.unprotect(protectedBytes), Charsets.UTF_8).trim()
        }.getOrDefault("")
    }

    fun clearToken() = synchronized(lock) {
        runCatching {
            if (vaultFile.exists()) {
                vaultFile.writeBytes(ByteArray(0))
                vaultFile.delete()
            }
        }
        Unit
    }

    fun hasStoredToken(): Boolean = synchronized(lock) {
        vaultFile.exists() && vaultFile.length() > 0L
    }

    private fun writeAtomicRestricted(target: File, content: String) {
        val tmp = File(target.parentFile, ".${target.name}.${System.nanoTime()}.tmp")
        try {
            tmp.writeText(content, Charsets.UTF_8)
            // Best-effort POSIX owner-only permissions on non-Windows
            runCatching {
                tmp.setReadable(false, false)
                tmp.setReadable(true, true)
                tmp.setWritable(false, false)
                tmp.setWritable(true, true)
            }
            try {
                Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: Exception) {
                Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            if (tmp.exists()) tmp.delete()
        }
    }
}
