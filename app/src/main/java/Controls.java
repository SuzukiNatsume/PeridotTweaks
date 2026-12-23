package io.github.suzukinatsume.stackedsignal;

import android.content.Context;
import android.provider.Settings;
import java.lang.reflect.*;

final class Controls {
    static final String STACK = "suzuki_stack_mobile";
    static final String FOUR = "suzuki_stack_four_bars";
    static final String VISUAL_MASTER = "peridot_visual_master";

    static boolean read(Context c, String key) {
        return Settings.Secure.getInt(c.getContentResolver(), key, 1) != 0;
    }

    static void add(Object fragment, ClassLoader loader, boolean visual) throws ReflectiveOperationException {
        Field field = fragment.getClass().getDeclaredField(visual ? "sreenCategory" : "mStatusBarCategory");
        field.setAccessible(true);
        Object group = field.get(fragment);
        if (group == null) return;
        Context c = (Context) group.getClass().getMethod("getContext").invoke(group);
        Class<?> pref = loader.loadClass("androidx.preference.Preference");
        Class<?> toggle = loader.loadClass("miuix.preference.CheckBoxPreference");
        Class<?> listener = loader.loadClass("androidx.preference.Preference$OnPreferenceChangeListener");
        boolean zh = c.getResources().getConfiguration().getLocales().get(0).getLanguage().equals("zh");
        if (visual) {
            Object category = loader.loadClass("miuix.preference.PreferenceCategory")
                    .getConstructor(Context.class, android.util.AttributeSet.class).newInstance(c, null);
            pref.getMethod("setTitle", CharSequence.class).invoke(category, zh ? "视觉效果" : "Visual effects");
            int order = (int) pref.getMethod("getOrder").invoke(group);
            pref.getMethod("setOrder", int.class).invoke(category, order);
            Object parent = pref.getMethod("getParent").invoke(group);
            parent.getClass().getMethod("addPreference", pref).invoke(parent, category);
            group = category;
        }
        Object four = toggle.getConstructor(Context.class).newInstance(c);
        Object stack = toggle.getConstructor(Context.class).newInstance(c);
        Method enable = pref.getMethod("setEnabled", boolean.class);
        for (Object row : new Object[]{stack, four}) {
            boolean main = row == stack;
            String key = main ? STACK : FOUR;
            String title = main ? (zh ? "双卡信号堆叠" : "Stack dual SIM signals")
                    : (zh ? "四段式信号" : "Four-bar signals");
            if (visual) {
                key = main ? "peridot_app_blur" : "peridot_font_animation";
                title = main ? (zh ? "应用启动模糊" : "App launch blur")
                        : (zh ? "字体动画" : "Font animations");
            }
            final String setting = key;
            pref.getMethod("setPersistent", boolean.class).invoke(row, false);
            pref.getMethod("setKey", String.class).invoke(row, key);
            pref.getMethod("setTitle", CharSequence.class).invoke(row, title);
            if (!visual && !main) pref.getMethod("setSummary", CharSequence.class).invoke(row,
                    zh ? "关闭后使用五段式堆叠信号" : "Turn off for five bars per SIM");
            if (visual && !main) pref.getMethod("setSummary", CharSequence.class).invoke(row,
                    zh ? "部分应用需要重新启动才会生效" : "Some apps need to restart to apply changes");
            toggle.getMethod("setChecked", boolean.class).invoke(row, read(c, key));
            Object callback = Proxy.newProxyInstance(loader, new Class<?>[]{listener}, (proxy, method, args) -> {
                if (method.getName().equals("hashCode")) return System.identityHashCode(proxy);
                if (method.getName().equals("equals")) return proxy == args[0];
                if (method.getName().equals("toString")) return setting;
                try {
                    boolean value = (Boolean) args[1];
                    boolean ok = Settings.Secure.putInt(c.getContentResolver(), setting, value ? 1 : 0);
                    if (ok && !visual && main) enable.invoke(four, value);
                    return ok;
                } catch (Exception e) {
                    android.util.Log.w("StackedSignal", setting, e);
                    return false;
                }
            });
            pref.getMethod("setOnPreferenceChangeListener", listener).invoke(row, callback);
            group.getClass().getMethod("addPreference", pref).invoke(group, row);
        }
        if (!visual) enable.invoke(four, read(c, STACK));
    }
}
