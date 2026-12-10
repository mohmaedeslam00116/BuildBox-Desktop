package com.buildbox.desktop

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Base64
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

class GitHubDesktopClient(
    private val configFile: File = File(System.getProperty("user.home"), ".buildbox/config.json"),
    private val secretVault: WindowsSecretVault = WindowsSecretVault()
) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val etagCache = java.util.concurrent.ConcurrentHashMap<String, Pair<String, String>>()

    fun hasExistingConfigFile(): Boolean = configFile.exists()

    fun loadConfig(): DesktopConfig {
        return try {
            if (!configFile.exists()) {
                DesktopConfig(downloadsDir = defaultDownloadsDir().absolutePath)
            } else {
                val obj = JSONObject(configFile.readText(Charsets.UTF_8))
                val layoutName = obj.optString("layoutMode", InterfaceLayoutMode.QUICK_WORKSPACE.name)
                val layoutMode = InterfaceLayoutMode.entries.firstOrNull { it.name == layoutName }
                    ?: InterfaceLayoutMode.QUICK_WORKSPACE
                val rulesArr = obj.optJSONArray("watchRules") ?: JSONArray()
                val watchRules = (0 until rulesArr.length()).mapNotNull { i ->
                    val r = rulesArr.optJSONObject(i) ?: return@mapNotNull null
                    val outName = r.optString("outputType", BuildOutputType.WINDOWS_APP.name)
                    val outType = BuildOutputType.entries.firstOrNull { it.name == outName }
                        ?: BuildOutputType.WINDOWS_APP
                    WatchRule(
                        id = r.optString("id", System.currentTimeMillis().toString()),
                        repoFullName = r.optString("repoFullName", ""),
                        branch = r.optString("branch", "main"),
                        localPath = r.optString("localPath", ""),
                        outputType = outType,
                        skipCi = r.optBoolean("skipCi", false),
                        autoPush = r.optBoolean("autoPush", false),
                        enabled = r.optBoolean("enabled", true),
                        lastTriggeredAt = r.optString("lastTriggeredAt", "")
                    )
                }.filter { it.repoFullName.isNotBlank() && it.localPath.isNotBlank() }

                val legacyPlainToken = obj.optString("token", "").trim()
                val vaultToken = secretVault.loadToken()
                val resolvedToken = if (vaultToken.isNotBlank()) {
                    vaultToken
                } else if (legacyPlainToken.isNotBlank()) {
                    // Migrate plaintext token into protected vault and scrub config.json
                    secretVault.saveToken(legacyPlainToken)
                    legacyPlainToken
                } else {
                    ""
                }
                if (legacyPlainToken.isNotBlank() && secretVault.hasStoredToken()) {
                    runCatching {
                        obj.remove("token")
                        obj.put("tokenStorage", "dpapi-vault")
                        configFile.writeText(obj.toString(2), Charsets.UTF_8)
                    }
                }
                DesktopConfig(
                    token = resolvedToken,
                    oauthClientId = obj.optString("oauthClientId", ""),
                    lastRepoFullName = obj.optString("lastRepoFullName", ""),
                    downloadsDir = obj.optString("downloadsDir", defaultDownloadsDir().absolutePath)
                        .ifBlank { defaultDownloadsDir().absolutePath },
                    lastSeenVersion = obj.optString("lastSeenVersion", ""),
                    layoutMode = layoutMode,
                    autoDownloadArtifacts = obj.optBoolean("autoDownloadArtifacts", false),
                    watchRules = watchRules,
                    defaultCliProvider = obj.optString("defaultCliProvider", "ANTIGRAVITY"),
                    defaultPermissionMode = obj.optString("defaultPermissionMode", "WORKSPACE_AUTO"),
                    agyExecutablePath = obj.optString("agyExecutablePath", ""),
                    codexExecutablePath = obj.optString("codexExecutablePath", ""),
                    opencodeExecutablePath = obj.optString("opencodeExecutablePath", ""),
                    defaultAgentModel = obj.optString("defaultAgentModel", ""),
                    windowWidth = obj.optInt("windowWidth", 1320).coerceIn(1060, 3840),
                    windowHeight = obj.optInt("windowHeight", 840).coerceIn(680, 2160),
                    windowX = obj.optInt("windowX", -1),
                    windowY = obj.optInt("windowY", -1),
                    enableHarnessAuditLog = obj.optBoolean("enableHarnessAuditLog", true),
                    enableHarnessMemory = obj.optBoolean("enableHarnessMemory", true)
                )
            }
        } catch (_: Exception) {
            DesktopConfig(downloadsDir = defaultDownloadsDir().absolutePath)
        }
    }

    fun saveConfig(config: DesktopConfig) {
        configFile.parentFile?.mkdirs()
        val rulesArr = JSONArray()
        config.watchRules.forEach { rule ->
            rulesArr.put(JSONObject().apply {
                put("id", rule.id)
                put("repoFullName", rule.repoFullName)
                put("branch", rule.branch)
                put("localPath", rule.localPath)
                put("outputType", rule.outputType.name)
                put("skipCi", rule.skipCi)
                put("autoPush", rule.autoPush)
                put("enabled", rule.enabled)
                put("lastTriggeredAt", rule.lastTriggeredAt)
            })
        }
        if (config.token.isNotBlank()) {
            secretVault.saveToken(config.token)
        } else {
            secretVault.clearToken()
        }
        val obj = JSONObject().apply {
            put("tokenStorage", if (config.token.isNotBlank()) "dpapi-vault" else "none")
            put("oauthClientId", config.oauthClientId)
            put("lastRepoFullName", config.lastRepoFullName)
            put("downloadsDir", config.downloadsDir)
            put("lastSeenVersion", config.lastSeenVersion)
            put("layoutMode", config.layoutMode.name)
            put("autoDownloadArtifacts", config.autoDownloadArtifacts)
            put("watchRules", rulesArr)
            put("defaultCliProvider", config.defaultCliProvider)
            put("defaultPermissionMode", config.defaultPermissionMode)
            put("agyExecutablePath", config.agyExecutablePath)
            put("codexExecutablePath", config.codexExecutablePath)
            put("opencodeExecutablePath", config.opencodeExecutablePath)
            put("defaultAgentModel", config.defaultAgentModel)
            put("windowWidth", config.windowWidth)
            put("windowHeight", config.windowHeight)
            put("windowX", config.windowX)
            put("windowY", config.windowY)
            put("enableHarnessAuditLog", config.enableHarnessAuditLog)
            put("enableHarnessMemory", config.enableHarnessMemory)
        }
        configFile.writeText(obj.toString(2), Charsets.UTF_8)
    }

    fun defaultDownloadsDir(): File {
        val dir = File(System.getProperty("user.home"), "Downloads/BuildBox")
        dir.mkdirs()
        return dir
    }

    private fun requestBuilder(url: String, token: String): Request.Builder {
        return Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "BuildBox-Desktop/${BuildDesktopConfig.APP_VERSION}")
    }

    private fun parseNextLink(linkHeader: String?): String? {
        if (linkHeader.isNullOrBlank()) return null
        val parts = linkHeader.split(",")
        for (part in parts) {
            val segs = part.split(";")
            if (segs.size >= 2 && segs.any { it.trim().equals("rel=\"next\"", ignoreCase = true) }) {
                val urlPart = segs[0].trim()
                if (urlPart.startsWith("<") && urlPart.endsWith(">")) {
                    return urlPart.substring(1, urlPart.length - 1)
                }
            }
        }
        return null
    }

    private suspend fun executeGetWithCacheAndRateLimit(url: String, token: String): Pair<Int, String> {
        var attempt = 0
        while (true) {
            attempt++
            val cached = etagCache[url]
            val reqB = requestBuilder(url, token).get()
            if (cached != null) {
                reqB.header("If-None-Match", cached.first)
            }
            client.newCall(reqB.build()).execute().use { resp ->
                if (resp.code == 304 && cached != null) {
                    return 200 to cached.second
                }
                if ((resp.code == 429 || (resp.code == 403 && resp.header("X-RateLimit-Remaining") == "0")) && attempt <= 2) {
                    val retryAfterSec = resp.header("Retry-After")?.toLongOrNull()
                    val resetEpochSec = resp.header("X-RateLimit-Reset")?.toLongOrNull()
                    val waitMs = when {
                        retryAfterSec != null -> retryAfterSec.coerceIn(1L, 15L) * 1000L
                        resetEpochSec != null -> ((resetEpochSec * 1000L) - System.currentTimeMillis()).coerceIn(1000L, 15_000L)
                        else -> 2000L * attempt
                    }
                    delay(waitMs)
                    return@use
                }
                val body = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    val etag = resp.header("ETag")
                    if (!etag.isNullOrBlank() && body.length <= 2 * 1024 * 1024) {
                        etagCache[url] = etag to body
                    }
                }
                return resp.code to body
            }
        }
    }

    private suspend fun fetchPaginatedArray(
        initialUrl: String,
        token: String,
        maxPages: Int = 5,
        arrayKey: String? = null
    ): List<JSONObject> {
        val items = ArrayList<JSONObject>()
        var nextUrl: String? = initialUrl
        var page = 0
        while (nextUrl != null && page < maxPages) {
            page++
            val req = requestBuilder(nextUrl, token).get().build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("GitHub API error (${resp.code}): ${extractApiMessage(body)}")
                }
                val arr = if (arrayKey != null) {
                    JSONObject(body).optJSONArray(arrayKey) ?: JSONArray()
                } else {
                    JSONArray(body)
                }
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let(items::add)
                }
                nextUrl = parseNextLink(resp.header("Link"))
            }
        }
        return items
    }


    suspend fun startOAuthDeviceFlow(
        clientId: String,
        scopes: String = "repo workflow"
    ): Result<OAuthDevicePrompt> = withContext(Dispatchers.IO) {
        runCatching {
            val form = FormBody.Builder()
                .add("client_id", clientId.trim())
                .add("scope", scopes)
                .build()
            val req = Request.Builder()
                .url("https://github.com/login/device/code")
                .header("Accept", "application/json")
                .header("User-Agent", "BuildBox-Desktop/2.0.0")
                .post(form)
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("فشل بدء OAuth (${resp.code}): ${extractApiMessage(body)}")
                }
                val o = JSONObject(body)
                if (o.has("error")) {
                    error(o.optString("error_description", o.getString("error")))
                }
                OAuthDevicePrompt(
                    deviceCode = o.getString("device_code"),
                    userCode = o.getString("user_code"),
                    verificationUri = o.optString("verification_uri", "https://github.com/login/device"),
                    expiresIn = o.optInt("expires_in", 900),
                    interval = o.optInt("interval", 5)
                )
            }
        }
    }

    suspend fun pollOAuthDeviceToken(
        clientId: String,
        prompt: OAuthDevicePrompt
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            var waitSeconds = prompt.interval.coerceAtLeast(5)
            val deadline = System.currentTimeMillis() + (prompt.expiresIn.coerceAtLeast(60) * 1000L)
            while (System.currentTimeMillis() < deadline) {
                delay(waitSeconds * 1000L)
                val form = FormBody.Builder()
                    .add("client_id", clientId.trim())
                    .add("device_code", prompt.deviceCode)
                    .add("grant_type", "urn:ietf:params:oauth:grant-type:device_code")
                    .build()
                val req = Request.Builder()
                    .url("https://github.com/login/oauth/access_token")
                    .header("Accept", "application/json")
                    .header("User-Agent", "BuildBox-Desktop/2.0.0")
                    .post(form)
                    .build()
                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    val o = JSONObject(body)
                    val accessToken = o.optString("access_token", "")
                    if (accessToken.isNotBlank()) {
                        return@runCatching accessToken
                    }
                    when (o.optString("error", "")) {
                        "authorization_pending" -> Unit
                        "slow_down" -> waitSeconds += 5
                        "expired_token" -> error("انتهت صلاحية رمز التفعيل. حاول مرة أخرى.")
                        "access_denied" -> error("تم رفض التصريح من حساب GitHub.")
                        else -> {
                            val msg = o.optString("error_description", o.optString("error", "خطأ غير معروف"))
                            if (msg.isNotBlank()) error(msg)
                        }
                    }
                }
            }
            error("انتهى وقت انتظار تسجيل الدخول.")
        }
    }


    suspend fun checkForUpdates(
        token: String?,
        repoFullName: String = BuildDesktopConfig.UPDATE_REPO
    ): Result<AppReleaseInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val builder = Request.Builder()
                .url("https://api.github.com/repos/$repoFullName/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", "BuildBox-Desktop/${BuildDesktopConfig.APP_VERSION}")
                .get()
            if (!token.isNullOrBlank()) {
                builder.header("Authorization", "Bearer $token")
            }
            client.newCall(builder.build()).execute().use { resp ->
                if (resp.code == 404) return@runCatching null
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("تعذر فحص التحديثات (${resp.code}): ${extractApiMessage(body)}")
                }
                parseReleaseJson(JSONObject(body), repoFullName)
            }
        }
    }

    suspend fun fetchReleaseByVersion(
        token: String?,
        version: String = BuildDesktopConfig.APP_VERSION,
        repoFullName: String = BuildDesktopConfig.UPDATE_REPO
    ): Result<AppReleaseInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = normalizeVersion(version)
            val candidates = listOf("v$clean", clean).distinct()
            for (tag in candidates) {
                val builder = Request.Builder()
                    .url("https://api.github.com/repos/$repoFullName/releases/tags/$tag")
                    .header("Accept", "application/vnd.github+json")
                    .header("X-GitHub-Api-Version", "2022-11-28")
                    .header("User-Agent", "BuildBox-Desktop/${BuildDesktopConfig.APP_VERSION}")
                    .get()
                if (!token.isNullOrBlank()) {
                    builder.header("Authorization", "Bearer $token")
                }
                client.newCall(builder.build()).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string().orEmpty()
                        return@runCatching parseReleaseJson(JSONObject(body), repoFullName)
                    }
                }
            }
            null
        }
    }

    private fun parseReleaseJson(o: JSONObject, repoFullName: String): AppReleaseInfo {
        val tag = o.optString("tag_name", "")
        val cleanVer = normalizeVersion(tag)
        val assets = o.optJSONArray("assets") ?: JSONArray()
        var zipUrl: String? = null
        var zipName: String? = null
        var zipSize = 0L
        var exeUrl: String? = null
        var exeName: String? = null
        var exeSize = 0L
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            val name = a.optString("name", "")
            val dlUrl = a.optString("browser_download_url", "")
            val size = a.optLong("size", 0L)
            if (name.endsWith(".exe", ignoreCase = true) && exeUrl == null) {
                exeUrl = dlUrl
                exeName = name
                exeSize = size
            } else if (name.endsWith(".zip", ignoreCase = true) && zipUrl == null) {
                zipUrl = dlUrl
                zipName = name
                zipSize = size
            }
        }
        return AppReleaseInfo(
            tagName = tag,
            version = cleanVer,
            notes = o.optString("body", ""),
            htmlUrl = o.optString("html_url", "https://github.com/$repoFullName/releases"),
            portableZipUrl = zipUrl,
            portableZipName = zipName,
            portableZipSizeBytes = zipSize,
            installerExeUrl = exeUrl,
            installerExeName = exeName,
            installerExeSizeBytes = exeSize,
            publishedAt = o.optString("published_at", "").take(10)
        )
    }

    fun isNewerVersion(remoteVersion: String, currentVersion: String = BuildDesktopConfig.APP_VERSION): Boolean {
        val rParts = normalizeVersion(remoteVersion).split(".").map { it.toIntOrNull() ?: 0 }
        val cParts = normalizeVersion(currentVersion).split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    private fun normalizeVersion(raw: String): String {
        return raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .replace(Regex("[^0-9.]"), "")
            .ifBlank { "0.0.0" }
    }

    suspend fun downloadUpdateAsset(
        downloadUrl: String,
        fileName: String,
        token: String?,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updateDir = File(System.getProperty("java.io.tmpdir"), "BuildBoxUpdate")
            updateDir.mkdirs()
            val outFile = File(updateDir, fileName)
            val builder = Request.Builder()
                .url(downloadUrl)
                .header("Accept", "application/octet-stream")
                .header("User-Agent", "BuildBox-Desktop/${BuildDesktopConfig.APP_VERSION}")
                .get()
            if (!token.isNullOrBlank()) {
                builder.header("Authorization", "Bearer $token")
            }
            client.newCall(builder.build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("فشل تحميل التحديث (${resp.code})")
                }
                val body = resp.body ?: error("ملف التحديث فارغ")
                val total = body.contentLength()
                var downloaded = 0L
                val buf = ByteArray(8192)
                body.byteStream().use { input ->
                    FileOutputStream(outFile).use { fos ->
                        while (true) {
                            val read = input.read(buf)
                            if (read == -1) break
                            fos.write(buf, 0, read)
                            downloaded += read
                            if (total > 0) {
                                onProgress(((downloaded * 100) / total).toInt().coerceIn(0, 100))
                            }
                        }
                    }
                }
            }
            onProgress(100)
            outFile
        }
    }

    fun launchUpdateAndExit(downloadedFile: File, onFallbackOpenDir: (File) -> Unit) {
        val isWindows = System.getProperty("os.name").orEmpty().contains("Windows", ignoreCase = true)
        if (!isWindows) {
            onFallbackOpenDir(downloadedFile.parentFile)
            return
        }
        if (downloadedFile.name.endsWith(".exe", ignoreCase = true)) {
            ProcessBuilder(downloadedFile.absolutePath, "--silent", "--launch").start()
            kotlin.system.exitProcess(0)
        } else {
            val appExe = detectPackagedExeDir()
            if (appExe != null) {
                val script = File(downloadedFile.parentFile, "apply_update.bat")
                val targetDir = appExe.parentFile.absolutePath
                val exePath = appExe.absolutePath
                val batText = buildString {
                    appendLine("@echo off")
                    appendLine("timeout /t 2 /nobreak >nul")
                    appendLine("powershell -NoProfile -Command \"Expand-Archive -Path '${downloadedFile.absolutePath}' -DestinationPath '$targetDir' -Force\"")
                    appendLine("start \"\" \"$exePath\"")
                    appendLine("del \"%~f0\"")
                }
                script.writeText(batText, Charsets.UTF_8)
                ProcessBuilder("cmd", "/c", "start", "", "/min", script.absolutePath).start()
                kotlin.system.exitProcess(0)
            } else {
                onFallbackOpenDir(downloadedFile.parentFile)
            }
        }
    }

    private fun detectPackagedExeDir(): File? {
        val candidates = listOfNotNull(
            ProcessHandle.current().info().command().orElse(null)?.let { File(it) },
            File(System.getProperty("user.dir"), "BuildBox.exe")
        )
        return candidates.firstOrNull {
            it.exists() && it.name.equals("BuildBox.exe", ignoreCase = true)
        }
    }


    suspend fun listRunSteps(
        token: String,
        owner: String,
        repo: String,
        runId: Long
    ): List<RunStepItem> = withContext(Dispatchers.IO) {
        try {
            val req = requestBuilder(
                "https://api.github.com/repos/$owner/$repo/actions/runs/$runId/jobs",
                token
            ).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val jobs = JSONObject(resp.body?.string().orEmpty()).optJSONArray("jobs") ?: return@withContext emptyList()
                if (jobs.length() == 0) return@withContext emptyList()
                val steps = jobs.getJSONObject(0).optJSONArray("steps") ?: return@withContext emptyList()
                (0 until steps.length()).map { i ->
                    val s = steps.getJSONObject(i)
                    RunStepItem(
                        name = s.optString("name", "Step"),
                        status = s.optString("status", "queued"),
                        conclusion = if (s.isNull("conclusion")) null else s.optString("conclusion")
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun clearSession() {
        secretVault.clearToken()
        val current = loadConfig()
        saveConfig(current.copy(token = ""))
    }

    suspend fun verifyToken(token: String): Result<UserProfile> = withContext(Dispatchers.IO) {
        runCatching {
            val req = requestBuilder("https://api.github.com/user", token).get().build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("فشل التحقق (${resp.code}): ${extractApiMessage(body)}")
                }
                val obj = JSONObject(body)
                UserProfile(
                    login = obj.getString("login"),
                    name = obj.optString("name", "").ifBlank { obj.getString("login") },
                    avatarUrl = obj.optString("avatar_url", ""),
                    publicRepos = obj.optInt("public_repos", 0),
                    privateRepos = obj.optInt("total_private_repos", 0)
                )
            }
        }
    }

    suspend fun listRepos(token: String): Result<List<RepoItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val objects = fetchPaginatedArray(
                "https://api.github.com/user/repos?sort=updated&per_page=50&affiliation=owner,collaborator",
                token,
                maxPages = 4
            )
            objects.map { o ->
                    val ownerObj = o.getJSONObject("owner")
                    RepoItem(
                        name = o.getString("name"),
                        fullName = o.getString("full_name"),
                        owner = ownerObj.getString("login"),
                        isPrivate = o.optBoolean("private", false),
                        defaultBranch = o.optString("default_branch", "main"),
                        htmlUrl = o.getString("html_url"),
                        updatedAt = o.optString("updated_at", "").take(10),
                        description = o.optString("description", ""),
                        hasPages = o.optBoolean("has_pages", false)
                    )
                }
        }
    }

    suspend fun createRepo(
        token: String,
        name: String,
        isPrivate: Boolean,
        description: String
    ): Result<RepoItem> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("name", name)
                put("private", isPrivate)
                put("description", description)
                put("auto_init", true)
            }
            val req = requestBuilder("https://api.github.com/user/repos", token)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("تعذر إنشاء المستودع (${resp.code}): ${extractApiMessage(body)}")
                }
                val o = JSONObject(body)
                RepoItem(
                    name = o.getString("name"),
                    fullName = o.getString("full_name"),
                    owner = o.getJSONObject("owner").getString("login"),
                    isPrivate = o.optBoolean("private", isPrivate),
                    defaultBranch = o.optString("default_branch", "main"),
                    htmlUrl = o.getString("html_url"),
                    updatedAt = o.optString("updated_at", "").take(10),
                    description = o.optString("description", ""),
                    hasPages = o.optBoolean("has_pages", false)
                )
            }
        }
    }

    suspend fun listWorkflowRuns(
        token: String,
        owner: String,
        repo: String
    ): Result<List<WorkflowRunItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = requestBuilder(
                "https://api.github.com/repos/$owner/$repo/actions/runs?per_page=20",
                token
            ).get().build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("تعذر جلب السجلات (${resp.code}): ${extractApiMessage(body)}")
                }
                val arr = JSONObject(body).getJSONArray("workflow_runs")
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    WorkflowRunItem(
                        id = o.getLong("id"),
                        name = o.optString("name", "Build"),
                        status = o.optString("status", "unknown"),
                        conclusion = if (o.isNull("conclusion")) null else o.optString("conclusion"),
                        createdAt = o.optString("created_at", "").replace("T", " ").take(16),
                        htmlUrl = o.getString("html_url"),
                        headBranch = o.optString("head_branch", "main"),
                        event = o.optString("event", "push"),
                        runNumber = o.optInt("run_number", 0)
                    )
                }
            }
        }
    }

    suspend fun fetchRunLogText(
        token: String,
        owner: String,
        repo: String,
        runId: Long
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val req = requestBuilder(
                "https://api.github.com/repos/$owner/$repo/actions/runs/$runId/logs",
                token
            ).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("تعذر تحميل ملف السجل (${resp.code})")
                }
                val stream = resp.body?.byteStream() ?: error("ملف السجل فارغ")
                val sb = StringBuilder()
                val maxTotalChars = 4 * 1024 * 1024
                var entriesCount = 0
                ZipInputStream(stream.buffered()).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null && entriesCount < 500 && sb.length < maxTotalChars) {
                        entriesCount++
                        if (!entry.isDirectory && entry.name.endsWith(".txt")) {
                            sb.appendLine("=== ${entry.name} ===")
                            val buf = ByteArray(8192)
                            val entryOut = java.io.ByteArrayOutputStream()
                            var entryRead = 0
                            while (entryRead < 1024 * 1024) {
                                val n = zis.read(buf)
                                if (n <= 0) break
                                entryOut.write(buf, 0, n)
                                entryRead += n
                            }
                            sb.appendLine(HarnessSecretRedactor.redact(entryOut.toString(Charsets.UTF_8.name())))
                        }
                        entry = zis.nextEntry
                    }
                }
                sb.toString()
            }
        }
    }

    suspend fun listArtifacts(
        token: String,
        owner: String,
        repo: String,
        runId: Long
    ): Result<List<ArtifactItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = requestBuilder(
                "https://api.github.com/repos/$owner/$repo/actions/runs/$runId/artifacts",
                token
            ).get().build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("تعذر جلب المخرجات (${resp.code})")
                }
                val arr = JSONObject(body).getJSONArray("artifacts")
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    ArtifactItem(
                        id = o.getLong("id"),
                        name = o.getString("name"),
                        sizeBytes = o.optLong("size_in_bytes", 0L),
                        archiveDownloadUrl = o.getString("archive_download_url"),
                        expired = o.optBoolean("expired", false)
                    )
                }
            }
        }
    }

    suspend fun downloadArtifact(
        token: String,
        artifact: ArtifactItem,
        destDir: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            destDir.mkdirs()
            val outFile = File(destDir, "${artifact.name}.zip")
            val req = requestBuilder(artifact.archiveDownloadUrl, token).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("فشل التحميل (${resp.code})")
                }
                val input = resp.body?.byteStream() ?: error("البيانات فارغة")
                FileOutputStream(outFile).use { fos ->
                    input.copyTo(fos)
                }
            }
            outFile
        }
    }

    suspend fun getPagesStatus(
        token: String,
        owner: String,
        repo: String
    ): PagesStatus = withContext(Dispatchers.IO) {
        try {
            val req = requestBuilder("https://api.github.com/repos/$owner/$repo/pages", token)
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    PagesStatus(enabled = false, url = null, status = null)
                } else {
                    val o = JSONObject(resp.body?.string().orEmpty())
                    PagesStatus(
                        enabled = true,
                        url = o.optString("html_url", "").ifBlank { null },
                        status = o.optString("status", "")
                    )
                }
            }
        } catch (_: Exception) {
            PagesStatus(enabled = false, url = null, status = null)
        }
    }

    suspend fun enableGitHubPages(
        token: String,
        owner: String,
        repo: String,
        branch: String = "main"
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("source", JSONObject().apply {
                    put("branch", branch)
                    put("path", "/")
                })
            }
            val req = requestBuilder("https://api.github.com/repos/$owner/$repo/pages", token)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful && resp.code != 409) {
                    error("تعذر تفعيل GitHub Pages (${resp.code}): ${extractApiMessage(body)}")
                }
                if (resp.code == 409) {
                    "https://$owner.github.io/$repo/"
                } else {
                    JSONObject(body).optString("html_url", "https://$owner.github.io/$repo/")
                }
            }
        }
    }

    suspend fun pushProject(
        token: String,
        owner: String,
        repo: String,
        branch: String,
        sourcePath: File,
        outputType: BuildOutputType?,
        isPagesOnly: Boolean,
        skipCi: Boolean,
        enableGitHubReleases: Boolean = false,
        autoBumpVersion: Boolean = false,
        releaseNotes: String = "",
        customCommitMessage: String? = null,
        onLog: (String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            onLog("قراءة الملفات من: ${sourcePath.name}...")
            val rawFiles = collectProjectFiles(sourcePath)
            if (rawFiles.isEmpty()) {
                error("لم يتم العثور على ملفات صالحة في المسار المحدد.")
            }

            val finalFiles = rawFiles.toMutableMap()
            if (!isPagesOnly && !skipCi && enableGitHubReleases && releaseNotes.isNotBlank()) {
                finalFiles[".github/RELEASE_NOTES.md"] = releaseNotes.trim().toByteArray(Charsets.UTF_8)
                onLog("تم إرفاق ملاحظات الإصدار في .github/RELEASE_NOTES.md")
            }
            if (!isPagesOnly && !skipCi && autoBumpVersion) {
                onLog("تفعيل رفع رقم الإصدار التلقائي في دورة البناء...")
            }
            if (!isPagesOnly && outputType != null && !skipCi) {
                val hasWorkflow = finalFiles.keys.any { it.startsWith(".github/workflows/") }
                if (!hasWorkflow) {
                    val wf = generateWorkflowYaml(finalFiles.keys, outputType)
                    finalFiles[".github/workflows/${outputType.workflowFileName}"] =
                        wf.toByteArray(Charsets.UTF_8)
                    onLog("تم توليد ملف Workflow تلقائياً: ${outputType.workflowFileName}")
                }
            }

            onLog("عدد الملفات المراد رفعها: ${finalFiles.size}")
            val headSha = getHeadCommitSha(token, owner, repo, branch)
            val baseTreeSha = getCommitTreeSha(token, owner, repo, headSha)

            val treeArray = JSONArray()
            var count = 0
            for ((relPath, bytes) in finalFiles) {
                count++
                if (count % 10 == 0 || count == finalFiles.size) {
                    onLog("جاري رفع الملفات ($count / ${finalFiles.size})...")
                }
                val blobSha = createBlob(token, owner, repo, bytes)
                treeArray.put(JSONObject().apply {
                    put("path", relPath)
                    put("mode", "100644")
                    put("type", "blob")
                    put("sha", blobSha)
                })
            }

            onLog("إنشاء شجرة Git الجديدة...")
            val newTreeSha = createTree(token, owner, repo, baseTreeSha, treeArray)
            val commitMsg = customCommitMessage?.trim()?.takeIf { it.isNotBlank() } ?: if (skipCi) {
                "Update source files via BuildBox Desktop [skip ci]"
            } else if (isPagesOnly) {
                "Deploy static site via BuildBox Desktop"
            } else {
                "Push project for ${outputType?.label ?: "Build"} via BuildBox Desktop"
            }

            val newCommitSha = createCommit(token, owner, repo, commitMsg, newTreeSha, headSha)
            updateRef(token, owner, repo, branch, newCommitSha)
            onLog("تم الرفع بنجاح! Commit: ${newCommitSha.take(7)}")
            newCommitSha
        }
    }

    fun collectProjectFiles(source: File): Map<String, ByteArray> {
        val ignoredDirs = setOf(
            ".git", ".gradle", ".idea", "build", "node_modules",
            "__pycache__", ".venv", "venv", "dist", "target", ".dart_tool",
            "dist-out", "dist-out-installer"
        )
        val maxEntries = 10_000
        val maxFileBytes = 25 * 1024 * 1024
        val maxTotalBytes = 250L * 1024 * 1024
        var totalBytes = 0L
        val result = linkedMapOf<String, ByteArray>()

        if (source.isFile && source.extension.equals("zip", ignoreCase = true)) {
            val rawEntries = linkedMapOf<String, ByteArray>()
            ZipInputStream(source.inputStream().buffered()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val norm = entry.name.replace("\\", "/").trimStart('/')
                    val parts = norm.split('/')
                    if (!entry.isDirectory && norm.isNotBlank() &&
                        parts.none { it in ignoredDirs || it == ".." || it == "." } &&
                        !SecretExclusionRules.isSensitiveUploadPath(norm)
                    ) {
                        if (rawEntries.size >= maxEntries) {
                            error("تجاوز الأرشيف الحد الأقصى للملفات ($maxEntries).")
                        }
                        val baos = java.io.ByteArrayOutputStream()
                        val buf = ByteArray(8192)
                        var entryBytes = 0
                        while (true) {
                            val n = zis.read(buf)
                            if (n <= 0) break
                            entryBytes += n
                            totalBytes += n
                            if (entryBytes > maxFileBytes) error("تجاوز الملف $norm الحد الأقصى (25 MB).")
                            if (totalBytes > maxTotalBytes) error("تجاوز إجمالي حجم المشروع الحد الأقصى (250 MB).")
                            baos.write(buf, 0, n)
                        }
                        rawEntries[norm] = baos.toByteArray()
                    }
                    entry = zis.nextEntry
                }
            }
            val nonWrapperDirs = setOf(
                "src", "app", "desktop", "lib", "libs", "test", "tests",
                "assets", "res", "docs", "gradle", ".github", "installer",
                "installer-wpf", "scripts", "config", "public", "static", "resources"
            )
            val topDirs = rawEntries.keys.mapNotNull { it.substringBefore('/', "").ifBlank { null } }.toSet()
            val allNested = rawEntries.keys.all { '/' in it }
            val stripPrefix = if (allNested && topDirs.size == 1 && topDirs.first().lowercase() !in nonWrapperDirs) {
                "${topDirs.first()}/"
            } else {
                ""
            }
            for ((k, v) in rawEntries) {
                val rel = if (stripPrefix.isNotEmpty()) k.removePrefix(stripPrefix) else k
                if (rel.isNotBlank() && !SecretExclusionRules.isSensitiveUploadPath(rel)) {
                    result[rel] = v
                }
            }
        } else if (source.isDirectory) {
            source.walkTopDown()
                .onEnter { dir ->
                    dir.name !in ignoredDirs && !java.nio.file.Files.isSymbolicLink(dir.toPath())
                }
                .filter { it.isFile && !java.nio.file.Files.isSymbolicLink(it.toPath()) }
                .forEach { file ->
                    val rel = file.relativeTo(source).invariantSeparatorsPath
                    if (rel.isNotBlank() && !SecretExclusionRules.isSensitiveUploadPath(rel)) {
                        if (result.size >= maxEntries) error("تجاوز المشروع الحد الأقصى للملفات ($maxEntries).")
                        val len = file.length()
                        if (len > maxFileBytes) error("تجاوز الملف $rel الحد الأقصى (25 MB).")
                        totalBytes += len
                        if (totalBytes > maxTotalBytes) error("تجاوز إجمالي حجم المشروع الحد الأقصى (250 MB).")
                        result[rel] = file.readBytes()
                    }
                }
        }
        return result
    }

    private fun generateWorkflowYaml(paths: Set<String>, outputType: BuildOutputType): String {
        val hasGradle = paths.any { it.endsWith("build.gradle") || it.endsWith("build.gradle.kts") }
        val hasDesktopModule = paths.any { it.startsWith("desktop/") }
        val hasPython = paths.any { it.endsWith("requirements.txt") || it.endsWith(".py") }
        val hasNode = paths.any { it.endsWith("package.json") }
        val hasDotnet = paths.any { it.endsWith(".csproj") || it.endsWith(".sln") }

        return when (outputType) {
            BuildOutputType.WINDOWS_APP -> when {
                hasDesktopModule -> """
                    name: Build Windows Desktop
                    on:
                      push:
                        branches: ["main", "master"]
                      workflow_dispatch:
                    jobs:
                      build-windows:
                        runs-on: windows-latest
                        steps:
                          - uses: actions/checkout@v4
                          - uses: actions/setup-java@v5
                            with:
                              distribution: temurin
                              java-version: "21"
                          - uses: gradle/actions/setup-gradle@v4
                            with:
                              gradle-version: "9.3.1"
                          - run: gradle :desktop:createDistributable --no-daemon --stacktrace
                          - shell: pwsh
                            run: |
                              New-Item -ItemType Directory -Force -Path dist-out | Out-Null
                              Compress-Archive -Path "desktop/build/compose/binaries/main/app/*" -DestinationPath "dist-out/App-Windows-Portable.zip" -Force
                          - uses: actions/upload-artifact@v4
                            with:
                              name: Windows-App
                              path: dist-out/*
                """.trimIndent()

                hasPython -> """
                    name: Build Windows EXE (Python)
                    on:
                      push:
                        branches: ["main", "master"]
                      workflow_dispatch:
                    jobs:
                      build-windows:
                        runs-on: windows-latest
                        steps:
                          - uses: actions/checkout@v4
                          - uses: actions/setup-python@v5
                            with:
                              python-version: "3.11"
                          - run: |
                              python -m pip install --upgrade pip pyinstaller
                              if (Test-Path requirements.txt) { pip install -r requirements.txt }
                              ${'$'}entry = Get-ChildItem -Filter "*.py" | Select-Object -First 1
                              pyinstaller --onefile --windowed ${'$'}entry.FullName
                          - uses: actions/upload-artifact@v4
                            with:
                              name: Windows-EXE
                              path: dist/*.exe
                """.trimIndent()

                hasDotnet -> """
                    name: Build Windows (.NET)
                    on:
                      push:
                        branches: ["main", "master"]
                      workflow_dispatch:
                    jobs:
                      build-windows:
                        runs-on: windows-latest
                        steps:
                          - uses: actions/checkout@v4
                          - uses: actions/setup-dotnet@v4
                            with:
                              dotnet-version: "8.0.x"
                          - run: dotnet publish -c Release -r win-x64 --self-contained true -o out
                          - uses: actions/upload-artifact@v4
                            with:
                              name: Windows-App
                              path: out/**
                """.trimIndent()

                hasNode -> """
                    name: Build Windows (Node/Electron)
                    on:
                      push:
                        branches: ["main", "master"]
                      workflow_dispatch:
                    jobs:
                      build-windows:
                        runs-on: windows-latest
                        steps:
                          - uses: actions/checkout@v4
                          - uses: actions/setup-node@v4
                            with:
                              node-version: "20"
                          - run: npm install && npm run build --if-present
                          - uses: actions/upload-artifact@v4
                            with:
                              name: Windows-App
                              path: dist/**
                """.trimIndent()

                else -> """
                    name: Build Windows App
                    on:
                      push:
                        branches: ["main", "master"]
                      workflow_dispatch:
                    jobs:
                      build-windows:
                        runs-on: windows-latest
                        steps:
                          - uses: actions/checkout@v4
                          - uses: actions/upload-artifact@v4
                            with:
                              name: Windows-Source
                              path: .
                """.trimIndent()
            }

            BuildOutputType.APK_DEBUG, BuildOutputType.APK_RELEASE -> {
                val task = if (outputType == BuildOutputType.APK_RELEASE) "assembleRelease" else "assembleDebug"
                val apkDir = if (outputType == BuildOutputType.APK_RELEASE) "release" else "debug"
                if (hasGradle) {
                    """
                    name: Build Android APK
                    on:
                      push:
                        branches: ["main", "master"]
                      workflow_dispatch:
                    jobs:
                      build:
                        runs-on: ubuntu-latest
                        steps:
                          - uses: actions/checkout@v4
                          - uses: actions/setup-java@v5
                            with:
                              distribution: temurin
                              java-version: "21"
                          - uses: android-actions/setup-android@v3
                          - uses: gradle/actions/setup-gradle@v4
                            with:
                              gradle-version: "9.3.1"
                          - run: gradle :app:$task --no-daemon --stacktrace
                          - uses: actions/upload-artifact@v4
                            with:
                              name: Android-APK-$apkDir
                              path: app/build/outputs/apk/$apkDir/*.apk
                    """.trimIndent()
                } else {
                    """
                    name: Build Android App
                    on:
                      push:
                        branches: ["main", "master"]
                      workflow_dispatch:
                    jobs:
                      build:
                        runs-on: ubuntu-latest
                        steps:
                          - uses: actions/checkout@v4
                          - uses: subosito/flutter-action@v2
                            with:
                              channel: "stable"
                          - run: flutter build apk --$apkDir
                          - uses: actions/upload-artifact@v4
                            with:
                              name: Flutter-APK
                              path: build/app/outputs/flutter-apk/*.apk
                    """.trimIndent()
                }
            }
        }
    }

    private fun getHeadCommitSha(token: String, owner: String, repo: String, branch: String): String {
        val req = requestBuilder("https://api.github.com/repos/$owner/$repo/git/ref/heads/$branch", token)
            .get().build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) error("تعذر قراءة فرع $branch (${resp.code})")
            return JSONObject(body).getJSONObject("object").getString("sha")
        }
    }

    private fun getCommitTreeSha(token: String, owner: String, repo: String, commitSha: String): String {
        val req = requestBuilder("https://api.github.com/repos/$owner/$repo/git/commits/$commitSha", token)
            .get().build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) error("تعذر قراءة Commit (${resp.code})")
            return JSONObject(body).getJSONObject("tree").getString("sha")
        }
    }

    private fun createBlob(token: String, owner: String, repo: String, bytes: ByteArray): String {
        val payload = JSONObject().apply {
            put("content", Base64.getEncoder().encodeToString(bytes))
            put("encoding", "base64")
        }
        val req = requestBuilder("https://api.github.com/repos/$owner/$repo/git/blobs", token)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) error("تعذر رفع ملف (${resp.code}): ${extractApiMessage(body)}")
            return JSONObject(body).getString("sha")
        }
    }

    private fun createTree(
        token: String,
        owner: String,
        repo: String,
        baseTreeSha: String,
        treeArray: JSONArray
    ): String {
        val payload = JSONObject().apply {
            put("base_tree", baseTreeSha)
            put("tree", treeArray)
        }
        val req = requestBuilder("https://api.github.com/repos/$owner/$repo/git/trees", token)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) error("تعذر إنشاء Tree (${resp.code}): ${extractApiMessage(body)}")
            return JSONObject(body).getString("sha")
        }
    }

    private fun createCommit(
        token: String,
        owner: String,
        repo: String,
        message: String,
        treeSha: String,
        parentSha: String
    ): String {
        val payload = JSONObject().apply {
            put("message", message)
            put("tree", treeSha)
            put("parents", JSONArray().put(parentSha))
        }
        val req = requestBuilder("https://api.github.com/repos/$owner/$repo/git/commits", token)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) error("تعذر إنشاء Commit (${resp.code}): ${extractApiMessage(body)}")
            return JSONObject(body).getString("sha")
        }
    }

    private fun updateRef(
        token: String,
        owner: String,
        repo: String,
        branch: String,
        commitSha: String
    ) {
        val payload = JSONObject().apply {
            put("sha", commitSha)
            put("force", false)
        }
        val req = requestBuilder("https://api.github.com/repos/$owner/$repo/git/refs/heads/$branch", token)
            .patch(payload.toString().toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.code == 409 || resp.code == 422) {
                error("تعارض في الفرع ($branch): توجد تحديثات أحدث على GitHub. اسحب التعديلات أولاً قبل الرفع.")
            }
            if (!resp.isSuccessful) error("تعذر تحديث الفرع (${resp.code}): ${extractApiMessage(body)}")
        }
    }

    private fun extractApiMessage(body: String): String {
        return try {
            JSONObject(body).optString("message", body.take(160))
        } catch (_: Exception) {
            body.take(160)
        }
    }

    suspend fun inspectProjectSource(sourcePath: File): ProjectInspection = withContext(Dispatchers.IO) {
        val ignoredDirs = setOf(".git", ".gradle", "build", "node_modules", ".idea", "dist-out", "dist-out-installer")
        val names = mutableListOf<String>()
        var totalSize = 0L

        if (sourcePath.isDirectory) {
            sourcePath.walkTopDown()
                .onEnter { dir -> dir.name !in ignoredDirs }
                .filter { it.isFile }
                .forEach { f ->
                    names += f.relativeTo(sourcePath).invariantSeparatorsPath.lowercase()
                    totalSize += f.length()
                }
        } else if (sourcePath.isFile && sourcePath.extension.equals("zip", ignoreCase = true)) {
            totalSize = sourcePath.length()
            java.util.zip.ZipInputStream(sourcePath.inputStream().buffered()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val norm = entry.name.replace("\\", "/").lowercase()
                        if (ignoredDirs.none { norm.contains("/$it/") || norm.startsWith("$it/") }) {
                            names += norm
                            if (entry.size > 0) totalSize += entry.size
                        }
                    }
                    entry = zis.nextEntry
                }
            }
        }

        val hasWorkflow = names.any { it.contains(".github/workflows/") && (it.endsWith(".yml") || it.endsWith(".yaml")) }
        val isFlutter = names.any { it.endsWith("pubspec.yaml") }
        val isDesktopCompose = names.any { it.endsWith("desktop/build.gradle.kts") || it.contains("compose.desktop") }
        val isAndroid = names.any { it.endsWith("androidmanifest.xml") || it.endsWith("app/build.gradle.kts") || it.endsWith("app/build.gradle") }
        val isWeb = names.any { it.endsWith("index.html") } && !isAndroid && !isFlutter && !isDesktopCompose

        val (framework, suggested) = when {
            isFlutter -> "Flutter (Android / Multiplatform)" to BuildOutputType.APK_DEBUG
            isDesktopCompose -> "Compose Multiplatform (Windows EXE)" to BuildOutputType.WINDOWS_APP
            isAndroid -> "Android (Gradle / Kotlin)" to BuildOutputType.APK_DEBUG
            isWeb -> "موقع ويب ثابت (HTML/CSS/JS)" to BuildOutputType.WINDOWS_APP
            else -> "مشروع مخصص" to BuildOutputType.WINDOWS_APP
        }

        ProjectInspection(
            detectedFramework = framework,
            suggestedOutputType = suggested,
            fileCount = names.size,
            totalSizeBytes = totalSize,
            hasExistingWorkflow = hasWorkflow
        )
    }


    // ─────────────────────────────────────────────────────────────────────────────
    // GitHub Releases Manager
    // ─────────────────────────────────────────────────────────────────────────────
    suspend fun listReleases(token: String, owner: String, repo: String): Result<List<GitHubReleaseItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = requestBuilder("https://api.github.com/repos/$owner/$repo/releases?per_page=30", token).get().build()
                client.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (!res.isSuccessful) error("تعذر جلب الإصدارات: ${extractApiMessage(body)}")
                    val arr = JSONArray(body)
                    (0 until arr.length()).map { i ->
                        val o = arr.getJSONObject(i)
                        val assetsArr = o.optJSONArray("assets") ?: JSONArray()
                        val assets = (0 until assetsArr.length()).map { j ->
                            val a = assetsArr.getJSONObject(j)
                            ReleaseAssetItem(
                                id = a.getLong("id"),
                                name = a.getString("name"),
                                sizeBytes = a.optLong("size", 0L),
                                downloadCount = a.optInt("download_count", 0),
                                downloadUrl = a.optString("browser_download_url", "")
                            )
                        }
                        GitHubReleaseItem(
                            id = o.getLong("id"),
                            tagName = o.optString("tag_name", ""),
                            name = o.optString("name", "").ifBlank { o.optString("tag_name", "") },
                            body = o.optString("body", ""),
                            htmlUrl = o.optString("html_url", ""),
                            publishedAt = o.optString("published_at", o.optString("created_at", "")).take(10),
                            isDraft = o.optBoolean("draft", false),
                            isPrerelease = o.optBoolean("prerelease", false),
                            assets = assets
                        )
                    }
                }
            }
        }

    suspend fun createRelease(
        token: String,
        owner: String,
        repo: String,
        tagName: String,
        name: String,
        body: String,
        isDraft: Boolean = false,
        isPrerelease: Boolean = false
    ): Result<GitHubReleaseItem> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("tag_name", tagName.trim())
                put("name", name.trim().ifBlank { tagName.trim() })
                put("body", body.trim())
                put("draft", isDraft)
                put("prerelease", isPrerelease)
                put("generate_release_notes", body.isBlank())
            }
            val req = requestBuilder("https://api.github.com/repos/$owner/$repo/releases", token)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { res ->
                val respBody = res.body?.string().orEmpty()
                if (!res.isSuccessful) error("فشل إنشاء الإصدار: ${extractApiMessage(respBody)}")
                val o = JSONObject(respBody)
                GitHubReleaseItem(
                    id = o.getLong("id"),
                    tagName = o.optString("tag_name", tagName),
                    name = o.optString("name", name),
                    body = o.optString("body", body),
                    htmlUrl = o.optString("html_url", ""),
                    publishedAt = o.optString("published_at", o.optString("created_at", "")).take(10),
                    isDraft = o.optBoolean("draft", false),
                    isPrerelease = o.optBoolean("prerelease", false)
                )
            }
        }
    }

    suspend fun deleteRelease(token: String, owner: String, repo: String, releaseId: Long): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = requestBuilder("https://api.github.com/repos/$owner/$repo/releases/$releaseId", token)
                    .delete()
                    .build()
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) {
                        val body = res.body?.string().orEmpty()
                        error("تعذر حذف الإصدار: ${extractApiMessage(body)}")
                    }
                }
            }
        }

    // ─────────────────────────────────────────────────────────────────────────────
    // GitHub Actions Secrets & Local Keystore Generator
    // ─────────────────────────────────────────────────────────────────────────────
    suspend fun listRepoSecrets(token: String, owner: String, repo: String): Result<List<RepoSecretItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = requestBuilder("https://api.github.com/repos/$owner/$repo/actions/secrets?per_page=100", token)
                    .get()
                    .build()
                client.newCall(req).execute().use { res ->
                    val body = res.body?.string().orEmpty()
                    if (!res.isSuccessful) error("تعذر جلب الأسرار: ${extractApiMessage(body)}")
                    val arr = JSONObject(body).optJSONArray("secrets") ?: JSONArray()
                    (0 until arr.length()).map { i ->
                        val o = arr.getJSONObject(i)
                        RepoSecretItem(
                            name = o.getString("name"),
                            updatedAt = o.optString("updated_at", "").take(10)
                        )
                    }
                }
            }
        }

    suspend fun putRepoSecret(
        token: String,
        owner: String,
        repo: String,
        secretName: String,
        secretValue: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanName = secretName.trim().uppercase().replace(" ", "_")
            require(cleanName.isNotBlank()) { "اسم السر فارغ" }

            val pkReq = requestBuilder("https://api.github.com/repos/$owner/$repo/actions/secrets/public-key", token)
                .get()
                .build()
            val (keyId, publicKeyB64) = client.newCall(pkReq).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful) error("تعذر جلب المفتاح العام للتشفير: ${extractApiMessage(body)}")
                val obj = JSONObject(body)
                obj.getString("key_id") to obj.getString("key")
            }

            val encryptedValue = SealedBoxCrypto.sealBase64(secretValue, publicKeyB64)

            val payload = JSONObject().apply {
                put("encrypted_value", encryptedValue)
                put("key_id", keyId)
            }
            val putReq = requestBuilder("https://api.github.com/repos/$owner/$repo/actions/secrets/$cleanName", token)
                .put(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(putReq).execute().use { res ->
                if (!res.isSuccessful) {
                    val body = res.body?.string().orEmpty()
                    error("فشل حفظ السر $cleanName: ${extractApiMessage(body)}")
                }
            }
        }
    }

    suspend fun deleteRepoSecret(token: String, owner: String, repo: String, secretName: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = requestBuilder("https://api.github.com/repos/$owner/$repo/actions/secrets/$secretName", token)
                    .delete()
                    .build()
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) {
                        val body = res.body?.string().orEmpty()
                        error("تعذر حذف السر: ${extractApiMessage(body)}")
                    }
                }
            }
        }

    suspend fun generateLocalKeystore(
        outputFile: File,
        alias: String,
        storePassword: String,
        keyPassword: String,
        commonName: String = "BuildBox Developer"
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(alias.isNotBlank()) { "اسم الـ Alias مطلوب" }
            require(storePassword.length >= 6) { "كلمة مرور Keystore يجب أن تكون 6 أحرف على الأقل" }
            require(keyPassword.length >= 6) { "كلمة مرور المفتاح يجب أن تكون 6 أحرف على الأقل" }

            outputFile.parentFile?.mkdirs()
            if (outputFile.exists()) outputFile.delete()

            val javaHome = System.getProperty("java.home")
            val isWin = System.getProperty("os.name").lowercase().contains("win")
            val keytoolExe = File(javaHome, "bin/" + if (isWin) "keytool.exe" else "keytool")
            val cmd = if (keytoolExe.exists()) keytoolExe.absolutePath else "keytool"

            val pb = ProcessBuilder(
                cmd,
                "-genkeypair",
                "-v",
                "-keystore", outputFile.absolutePath,
                "-alias", alias.trim(),
                "-keyalg", "RSA",
                "-keysize", "2048",
                "-validity", "10000",
                "-storepass:env", "BUILDBOX_KS_STOREPASS",
                "-keypass:env", "BUILDBOX_KS_KEYPASS",
                "-dname", "CN=${commonName.replace(",", " ")}, O=BuildBox, C=EG"
            ).redirectErrorStream(true)
            pb.environment()["BUILDBOX_KS_STOREPASS"] = storePassword
            pb.environment()["BUILDBOX_KS_KEYPASS"] = keyPassword
            val proc = pb.start()

            val outText = proc.inputStream.bufferedReader().readText()
            val finished = proc.waitFor(30, TimeUnit.SECONDS)
            if (!finished) {
                proc.descendants().forEach { it.destroyForcibly() }
                proc.destroyForcibly()
                error("انتهت مهلة إنشاء Keystore عبر keytool.")
            }
            val exitCode = proc.exitValue()
            if (exitCode != 0 || !outputFile.exists()) {
                error("تعذر إنشاء Keystore عبر keytool (رمز $exitCode): ${HarnessSecretRedactor.redact(outText).take(240)}")
            }
            outputFile
        }
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // Starter Templates
    // ─────────────────────────────────────────────────────────────────────────────
    fun availableTemplates(): List<StarterTemplate> = listOf(
        StarterTemplate(
            id = "android_kotlin",
            name = "تطبيق أندرويد (Kotlin + Compose)",
            subtitle = "مشروع Android Gradle حديث جاهز لبناء Debug وRelease APK سحابياً.",
            frameworkTag = "Android / Kotlin",
            outputType = BuildOutputType.APK_DEBUG
        ),
        StarterTemplate(
            id = "compose_desktop",
            name = "تطبيق سطح مكتب (Compose Windows)",
            subtitle = "تطبيق Windows بواجهة Compose Multiplatform جاهز لإنتاج EXE.",
            frameworkTag = "Compose Desktop",
            outputType = BuildOutputType.WINDOWS_APP
        ),
        StarterTemplate(
            id = "flutter_app",
            name = "تطبيق Flutter متكامل",
            subtitle = "هيكل مشروع Flutter جاهز لبناء APK مباشر عبر GitHub Actions.",
            frameworkTag = "Flutter / Dart",
            outputType = BuildOutputType.APK_DEBUG
        ),
        StarterTemplate(
            id = "static_web",
            name = "موقع ويب حديث (HTML/CSS/JS)",
            subtitle = "صفحة هبوط داكنة متجاوبة جاهزة للنشر الفوري على GitHub Pages.",
            frameworkTag = "Static Web",
            outputType = BuildOutputType.WINDOWS_APP,
            isWeb = true
        )
    )

    suspend fun pushStarterTemplate(
        token: String,
        owner: String,
        repo: String,
        branch: String,
        template: StarterTemplate,
        appName: String,
        onLog: (String) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTitle = appName.trim().ifBlank { repo }
            val pkg = cleanTitle.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "myapp" }
            onLog("توليد ملفات قالب: ${template.name}...")

            val files = linkedMapOf<String, ByteArray>()
            when (template.id) {
                "android_kotlin" -> {
                    files["settings.gradle.kts"] = """
                        pluginManagement {
                            repositories { google(); mavenCentral(); gradlePluginPortal() }
                        }
                        dependencyResolutionManagement {
                            repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
                            repositories { google(); mavenCentral() }
                        }
                        rootProject.name = "$cleanTitle"
                        include(":app")
                    """.trimIndent().toByteArray()
                    files["build.gradle.kts"] = """
                        plugins {
                            id("com.android.application") version "8.5.2" apply false
                            id("org.jetbrains.kotlin.android") version "2.0.21" apply false
                        }
                    """.trimIndent().toByteArray()
                    files["gradle.properties"] = "org.gradle.jvmargs=-Xmx2048m\nandroid.useAndroidX=true\n".toByteArray()
                    files["app/build.gradle.kts"] = """
                        plugins {
                            id("com.android.application")
                            id("org.jetbrains.kotlin.android")
                        }
                        android {
                            namespace = "com.buildbox.$pkg"
                            compileSdk = 34
                            defaultConfig {
                                applicationId = "com.buildbox.$pkg"
                                minSdk = 24
                                targetSdk = 34
                                versionCode = 1
                                versionName = "1.0.0"
                            }
                            compileOptions {
                                sourceCompatibility = JavaVersion.VERSION_17
                                targetCompatibility = JavaVersion.VERSION_17
                            }
                            kotlinOptions { jvmTarget = "17" }
                        }
                        dependencies {
                            implementation("androidx.core:core-ktx:1.13.1")
                            implementation("androidx.appcompat:appcompat:1.7.0")
                        }
                    """.trimIndent().toByteArray()
                    files["app/src/main/AndroidManifest.xml"] = """
                        <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                            <application android:label="$cleanTitle" android:theme="@style/Theme.AppCompat.DayNight.NoActionBar">
                                <activity android:name=".MainActivity" android:exported="true">
                                    <intent-filter>
                                        <action android:name="android.intent.action.MAIN" />
                                        <category android:name="android.intent.category.LAUNCHER" />
                                    </intent-filter>
                                </activity>
                            </application>
                        </manifest>
                    """.trimIndent().toByteArray()
                    files["app/src/main/java/com/buildbox/$pkg/MainActivity.kt"] = """
                        package com.buildbox.$pkg

                        import android.os.Bundle
                        import android.widget.TextView
                        import androidx.appcompat.app.AppCompatActivity

                        class MainActivity : AppCompatActivity() {
                            override fun onCreate(savedInstanceState: Bundle?) {
                                super.onCreate(savedInstanceState)
                                val tv = TextView(this).apply {
                                    text = "Welcome to $cleanTitle"
                                    textSize = 20f
                                    setPadding(48, 96, 48, 48)
                                }
                                setContentView(tv)
                            }
                        }
                    """.trimIndent().toByteArray()
                }
                "compose_desktop" -> {
                    files["settings.gradle.kts"] = "rootProject.name = \"$cleanTitle\"\n".toByteArray()
                    files["build.gradle.kts"] = """
                        import org.jetbrains.compose.desktop.application.dsl.TargetFormat
                        plugins {
                            kotlin("jvm") version "2.0.21"
                            id("org.jetbrains.compose") version "1.7.0"
                            id("org.jetbrains.kotlin.plugin.compose") version "2.0.21"
                        }
                        repositories { mavenCentral(); google() }
                        dependencies { implementation(compose.desktop.currentOs) }
                        compose.desktop {
                            application {
                                mainClass = "MainKt"
                                nativeDistributions {
                                    targetFormats(TargetFormat.Exe)
                                    packageName = "$pkg"
                                    packageVersion = "1.0.0"
                                }
                            }
                        }
                    """.trimIndent().toByteArray()
                    files["src/main/kotlin/Main.kt"] = """
                        import androidx.compose.foundation.background
                        import androidx.compose.foundation.layout.*
                        import androidx.compose.material.Text
                        import androidx.compose.ui.Alignment
                        import androidx.compose.ui.Modifier
                        import androidx.compose.ui.graphics.Color
                        import androidx.compose.ui.unit.sp
                        import androidx.compose.ui.window.Window
                        import androidx.compose.ui.window.application

                        fun main() = application {
                            Window(onCloseRequest = ::exitApplication, title = "$cleanTitle") {
                                Box(Modifier.fillMaxSize().background(Color(0xFF09090B)), contentAlignment = Alignment.Center) {
                                    Text("$cleanTitle — Built with BuildBox", color = Color.White, fontSize = 20.sp)
                                }
                            }
                        }
                    """.trimIndent().toByteArray()
                }
                "flutter_app" -> {
                    files["pubspec.yaml"] = """
                        name: $pkg
                        description: $cleanTitle starter built with BuildBox
                        version: 1.0.0+1
                        environment:
                          sdk: '>=3.2.0 <4.0.0'
                        dependencies:
                          flutter:
                            sdk: flutter
                        flutter:
                          uses-material-design: true
                    """.trimIndent().toByteArray()
                    files["lib/main.dart"] = """
                        import 'package:flutter/material.dart';

                        void main() => runApp(const MyApp());

                        class MyApp extends StatelessWidget {
                          const MyApp({super.key});
                          @override
                          Widget build(BuildContext context) {
                            return MaterialApp(
                              title: '$cleanTitle',
                              theme: ThemeData.dark(),
                              home: Scaffold(
                                appBar: AppBar(title: const Text('$cleanTitle')),
                                body: const Center(child: Text('Built with BuildBox Desktop')),
                              ),
                            );
                          }
                        }
                    """.trimIndent().toByteArray()
                }
                else -> {
                    files["index.html"] = """
                        <!doctype html>
                        <html lang="ar" dir="rtl">
                        <head>
                          <meta charset="UTF-8" />
                          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                          <title>$cleanTitle</title>
                          <link rel="stylesheet" href="style.css" />
                        </head>
                        <body>
                          <main class="hero">
                            <span class="badge">BuildBox Pages</span>
                            <h1>$cleanTitle</h1>
                            <p>تم إنشاء هذا الموقع ونشره مباشرة عبر BuildBox Desktop.</p>
                          </main>
                        </body>
                        </html>
                    """.trimIndent().toByteArray()
                    files["style.css"] = """
                        body { margin: 0; font-family: system-ui, sans-serif; background: #000; color: #f4f4f5; display: grid; place-items: center; min-height: 100vh; }
                        .hero { text-align: center; padding: 2rem; border: 1px solid #222229; border-radius: 14px; background: #0f0f13; max-width: 520px; }
                        .badge { display: inline-block; padding: 4px 12px; border-radius: 999px; background: #172554; color: #60a5fa; font-size: 12px; }
                        h1 { margin: 14px 0 8px; font-size: 28px; }
                        p { color: #a1a1aa; line-height: 1.6; }
                    """.trimIndent().toByteArray()
                }
            }

            if (!template.isWeb) {
                val wfName = template.outputType.workflowFileName
                files[".github/workflows/$wfName"] = generateWorkflowYaml(files.keys, template.outputType).toByteArray(Charsets.UTF_8)
            } else {
                files[".github/workflows/deploy-pages.yml"] = """
                    name: Deploy Static Pages
                    on:
                      push:
                        branches: [ "$branch" ]
                    permissions:
                      contents: read
                      pages: write
                      id-token: write
                    jobs:
                      deploy:
                        environment:
                          name: github-pages
                          url: ${'$'}{{ steps.deployment.outputs.page_url }}
                        runs-on: ubuntu-latest
                        steps:
                          - uses: actions/checkout@v4
                          - uses: actions/configure-pages@v5
                          - uses: actions/upload-pages-artifact@v3
                            with:
                              path: '.'
                          - id: deployment
                            uses: actions/deploy-pages@v4
                """.trimIndent().toByteArray()
            }

            onLog("رفع ${files.size} ملفاً إلى $owner/$repo ($branch)...")
            val headSha = getHeadCommitSha(token, owner, repo, branch)
            val baseTreeSha = getCommitTreeSha(token, owner, repo, headSha)
            val treeArray = JSONArray()
            files.entries.forEach { (p, bytes) ->
                val blobSha = createBlob(token, owner, repo, bytes)
                treeArray.put(JSONObject().apply {
                    put("path", p)
                    put("mode", "100644")
                    put("type", "blob")
                    put("sha", blobSha)
                })
            }
            val newTreeSha = createTree(token, owner, repo, baseTreeSha, treeArray)
            val newCommitSha = createCommit(token, owner, repo, "Scaffold ${template.id} via BuildBox", newTreeSha, headSha)
            updateRef(token, owner, repo, branch, newCommitSha)
            onLog("تم إنشاء المشروع وبدء النشر بنجاح.")
        }
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // Directory Watch Signature Helper
    // ─────────────────────────────────────────────────────────────────────────────
    fun computeDirectorySignature(dir: File): Pair<Int, Long> {
        if (!dir.exists()) return 0 to 0L
        if (dir.isFile) return 1 to (dir.lastModified() xor (dir.length() shl 12))
        val ignored = setOf(".git", ".gradle", "build", "node_modules", ".idea", "dist-out")
        var count = 0
        var hash = 17L
        dir.walkTopDown()
            .onEnter { it.name !in ignored }
            .filter { it.isFile }
            .forEach { f ->
                count++
                hash = hash * 31L + f.lastModified() + f.length()
            }
        return count to hash
    }

}
