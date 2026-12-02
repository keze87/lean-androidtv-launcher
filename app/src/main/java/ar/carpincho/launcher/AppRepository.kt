package ar.carpincho.launcher

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Build
import android.provider.Settings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale

object AppRepository {

    suspend fun loadInstalledApps(context: Context): List<InstalledApp> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val selfPkg = context.packageName
        val appsMap = linkedMapOf<String, InstalledApp>()

        fun collect(intent: Intent, type: AppType, loadBanner: Boolean) {
            val resolveInfos = queryActivitiesCompat(pm, intent)
            for (ri in resolveInfos) {
                val activityInfo = ri.activityInfo ?: continue
                val appInfo = activityInfo.applicationInfo
                val pkg = activityInfo.packageName ?: continue
                if (pkg == selfPkg || appsMap.containsKey(pkg)) continue
                if (!activityInfo.enabled || !appInfo.enabled) continue

                val label = try {
                    ri.loadLabel(pm).toString().trim().ifEmpty { pkg }
                } catch (_: Exception) {
                    pkg
                }

                val icon = try {
                    ri.loadIcon(pm)
                } catch (_: Exception) {
                    continue
                }

                val banner = if (loadBanner) {
                    try {
                        activityInfo.loadBanner(pm) ?: pm.getApplicationBanner(pkg)
                    } catch (_: Exception) {
                        null
                    }
                } else {
                    null
                }

                appsMap[pkg] = InstalledApp(
                    packageName = pkg,
                    label = label,
                    type = type,
                    banner = banner,
                    icon = icon
                )
            }
        }

        try {
            // 1. Apps nativas de Android TV (Leanback)
            collect(
                intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER),
                type = AppType.TV,
                loadBanner = true
            )
            // 2. Apps móviles / sideloaded no declaradas como Leanback
            collect(
                intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
                type = AppType.MOBILE,
                loadBanner = false
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Retorna lo recolectado hasta el momento ante fallos puntuales de PackageManager
        }

        val collator = Collator.getInstance(Locale.forLanguageTag("es-AR")).apply {
            strength = Collator.PRIMARY
        }
        appsMap.values.sortedWith { a, b ->
            val byType = a.type.compareTo(b.type)
            if (byType != 0) byType
            else {
                val byLabel = collator.compare(a.label, b.label)
                if (byLabel != 0) byLabel else a.packageName.compareTo(b.packageName)
            }
        }
    }

    fun launchApp(context: Context, app: InstalledApp): AppLaunchResult {
        val pm = context.packageManager
        val intent = try {
            if (app.type == AppType.TV) {
                pm.getLeanbackLaunchIntentForPackage(app.packageName)
                    ?: pm.getLaunchIntentForPackage(app.packageName)
            } else {
                pm.getLaunchIntentForPackage(app.packageName)
                    ?: pm.getLeanbackLaunchIntentForPackage(app.packageName)
            }
        } catch (_: Exception) {
            null
        } ?: return AppLaunchResult.Failed("No se encontró actividad de inicio para ${app.label}")

        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            AppLaunchResult.Launched
        } catch (_: ActivityNotFoundException) {
            AppLaunchResult.Failed("${app.label} no se puede abrir o fue desinstalada")
        } catch (_: SecurityException) {
            AppLaunchResult.Failed("Android bloqueó la apertura de ${app.label}")
        } catch (_: Exception) {
            AppLaunchResult.Failed("Error al abrir ${app.label}")
        }
    }

    fun openAppSettings(context: Context, app: InstalledApp): Boolean {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", app.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openDefaultLauncherSettings(context: Context): Boolean {
        val candidates = listOf(
            Intent(Settings.ACTION_HOME_SETTINGS),
            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
                return true
            } catch (_: Exception) {
                // Intenta el siguiente ajuste disponible según versión de Android TV
            }
        }
        return false
    }

    @Suppress("DEPRECATION")
    private fun queryActivitiesCompat(pm: PackageManager, intent: Intent): List<ResolveInfo> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            pm.queryIntentActivities(intent, 0)
        }
}