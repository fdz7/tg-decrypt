package com.tgdecrypt

import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam

/**
 * Modulo LSPosed (API moderna, io.github.libxposed): dentro il processo di
 * Telegram azzera il FLAG_SECURE quando una vista viene aggiunta alla
 * finestra, cosi il blocco screenshot (chat segrete, chat «no screenshots»,
 * media a scomparsa) smette di produrre screenshot neri.
 *
 * Senza LSPosed questa classe sta ferma e l'app resta comunque utilissima
 * per la decriptazione dei .enc.
 */
class SecureHook : XposedModule() {

    override fun onPackageReady(param: PackageReadyParam) {
        if (param.packageName != TgPaths.TG_PKG) return
        val cl = param.classLoader
        val wmg = runCatching { cl.loadClass("android.view.WindowManagerGlobal") }.getOrNull() ?: return
        val lpClass = WindowManager.LayoutParams::class.java
        val view = View::class.java
        val group = ViewGroup::class.java
        val intPrim: Class<*> = Integer.TYPE
        // prova le due overload di addView, dalla piu completa
        val sigs: List<Array<Class<*>>> = listOf(
            arrayOf(view, group, lpClass, intPrim),
            arrayOf(view, group, lpClass),
        )
        for (sig in sigs) {
            val method = runCatching { wmg.getDeclaredMethod("addView", *sig) }.getOrNull() ?: continue
            hook(method).intercept(object : XposedInterface.Hooker {
                override fun intercept(chain: XposedInterface.Chain): Any? {
                    val lp = runCatching { chain.getArg(2) as WindowManager.LayoutParams }.getOrNull()
                    lp?.let { it.flags = it.flags and FLAG_SECURE.inv() }
                    return chain.proceed()
                }
            })
            return
        }
    }

    companion object {
        private const val FLAG_SECURE = 0x00002000
    }
}
