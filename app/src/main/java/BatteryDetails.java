package io.github.suzukinatsume.stackedsignal;

import android.os.Bundle;
import android.os.Message;
import android.util.Log;
import android.content.SharedPreferences;
import io.github.libxposed.api.XposedModule;
import com.suzuki.leicacamerahook.Config;
import java.lang.reflect.Method;

final class BatteryDetails {
    private static final String TAG = "PeridotBattery";
    private static final String PAGE = "com.miui.powercenter.nightcharge.ChargeProtectFragment";

    static void install(XposedModule module, ClassLoader loader) {
        SharedPreferences loadedPrefs;
        try {
            loadedPrefs = module.getRemotePreferences(Config.PREFS_NAME);
        } catch (RuntimeException | LinkageError e) {
            Log.w(TAG, "Remote preferences unavailable", e);
            loadedPrefs = null;
        }
        final SharedPreferences prefs = loadedPrefs;
        try {
            Class<?> page = loader.loadClass(PAGE);
            Class<?> handler = loader.loadClass(PAGE + "$d");
            Method details = handler.getDeclaredMethod("b");
            details.setAccessible(true);
            // Use the domestic refresh path, then run the original ERP refresh too.
            module.hook(loader.loadClass("nh.g").getDeclaredMethod("N")).intercept(chain -> {
                if (!Config.isBatteryDetails(prefs)) return chain.proceed();
                for (StackTraceElement frame : Thread.currentThread().getStackTrace()) {
                    if (PAGE.equals(frame.getClassName()) || (PAGE + "$d").equals(frame.getClassName()))
                        return false;
                }
                return chain.proceed();
            });
            Method create = page.getDeclaredMethod("onCreatePreferences", Bundle.class, String.class);
            Method refresh = handler.getDeclaredMethod("handleMessage", Message.class);
            module.deoptimize(create);
            module.deoptimize(refresh);
            module.hook(refresh).intercept(chain -> {
                Message message = (Message) chain.getArg(0);
                Object result = chain.proceed();
                if (message.what != 1) return result;
                try {
                    Object receiver = chain.getThisObject();
                    Object fragment = ((java.lang.ref.Reference<?>) field(receiver, "a")).get();
                    if (fragment == null || page.getMethod("getActivity").invoke(fragment) == null)
                        return result;
                    boolean enabled = Config.isBatteryDetails(prefs);
                    if (enabled) details.invoke(receiver);
                    Object group = field(fragment, "c");
                    Class<?> pref = loader.loadClass("androidx.preference.Preference");
                    Method add = group.getClass().getMethod("addPreference", pref);
                    Class<?> source = loader.loadClass("xh.o");
                    for (String key : new String[]{"g", "h", "i"}) {
                        Object row = field(fragment, key);
                        boolean show = enabled;
                        if (show && !key.equals("g")) {
                            String value = (String) source.getDeclaredMethod(key.equals("h") ? "e" : "m").invoke(null);
                            show = validDate(value);
                        }
                        if (!show) {
                            if (pref.getMethod("getParent").invoke(row) == group) {
                                group.getClass().getMethod("removePreference", pref).invoke(group, row);
                            }
                        } else if (pref.getMethod("getParent").invoke(row) == null) {
                            add.invoke(group, row);
                        }
                    }
                    if (enabled) Log.i(TAG, "Combined battery details");
                } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                    Log.w(TAG, "Cannot refresh details", e);
                }
                return result;
            });
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            Log.w(TAG, "Battery details hook setup incomplete", e);
        }
    }

    private static Object field(Object owner, String name) throws ReflectiveOperationException {
        java.lang.reflect.Field f = owner.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(owner);
    }

    private static boolean validDate(String value) {
        if (value == null || !value.matches("[0-9]{8}")) return false;
        try {
            java.time.LocalDate.parse(value, java.time.format.DateTimeFormatter.BASIC_ISO_DATE);
            return true;
        } catch (java.time.DateTimeException ignored) {
            return false;
        }
    }
}
