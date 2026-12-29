package io.github.suzukinatsume.stackedsignal;

import android.util.Log;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.database.ContentObserver;
import android.provider.Settings;
import java.lang.reflect.Field;
import java.lang.reflect.Constructor;
import io.github.libxposed.api.XposedModule;
import com.suzuki.leicacamerahook.Config;
import java.lang.reflect.Method;

public final class StackedSignal extends XposedModule {
    private static final String TAG = "StackedSignal";
    private static final String MOBILE = "com.android.systemui.statusbar.pipeline.mobile.";

    @Override public void onPackageLoaded(PackageLoadedParam param) {
        if (!param.isFirstPackage()) return;
        try {
            switch (param.getPackageName()) {
                case "com.android.camera":
                    new com.suzuki.leicacamerahook.LeicaCameraHook(this).install(param);
                    break;
                case "com.miui.screenrecorder":
                    new com.suzuki.recorder120.Recorder120(this).install(param);
                    break;
            }
        } catch (Exception | LinkageError e) {
            Log.w(TAG, "Optional feature unavailable in " + param.getPackageName(), e);
        }
    }

    @Override public void onPackageReady(PackageReadyParam param) {
        if ("com.miui.securitycenter".equals(param.getPackageName())) {
            BatteryDetails.install(this, param.getClassLoader());
            return;
        }
        if ("com.android.settings".equals(param.getPackageName())) {
            try {
                Log.i(TAG, "Settings loaded");
                ClassLoader cl = param.getClassLoader();
                SharedPreferences prefs = preferences();
                try {
                    hook(cl.loadClass("com.android.settings.MiuiDisplaySettings")
                            .getDeclaredMethod("onCreate", android.os.Bundle.class)).intercept(chain -> {
                        Object result = chain.proceed();
                        if (Config.isVisualEffects(prefs)) {
                            try { Controls.add(chain.getThisObject(), cl, true); }
                            catch (Exception | LinkageError e) { Log.w(TAG, "Visual controls", e); }
                        }
                        return result;
                    });
                } catch (Exception | LinkageError e) { Log.w(TAG, "Display hook", e); }
                hook(cl.loadClass("com.android.settings.NotificationStatusBarSettings")
                        .getDeclaredMethod("onCreate", android.os.Bundle.class)).intercept(chain -> {
                    Object result = chain.proceed();
                    if (Config.isStackedSignal(prefs)) {
                        try { Controls.add(chain.getThisObject(), cl, false); Log.i(TAG, "Controls added"); }
                        catch (Exception | LinkageError e) { Log.w(TAG, "Settings rows", e); }
                    }
                    return result;
                });
            } catch (Exception | LinkageError e) { Log.w(TAG, "Settings hook", e); }
            return;
        }
        if (!"com.android.systemui".equals(param.getPackageName())) return;
        ClassLoader loader = param.getClassLoader();
        SharedPreferences prefs = preferences();
        installVisualMaster(prefs);
        installSlotOrder(loader);
        installTintSync(loader);
        installAnimGuard(loader);
        try {
            Class<?> flow = loader.loadClass("kotlinx.coroutines.flow.Flow");
            Method factory = loader.loadClass("kotlinx.coroutines.flow.StateFlowKt")
                    .getDeclaredMethod("MutableStateFlow", Object.class);
            factory.setAccessible(true);
            Object enabled = factory.invoke(null, Config.isStackedSignal(prefs));
            if (!flow.isInstance(enabled)) return;
            Object style = factory.invoke(null, 4);
            observe(prefs, enabled, style);
            installRefresh(loader, flow, style);
            installBars(loader);
            // The view model still combines this flag with iconsAreAllVisible.
            for (String impl : new String[]{"MobileIconsInteractorImpl", "MobileIconsInteractorKairosAdapter"}) {
                try {
                    Method gate = loader.loadClass(MOBILE + "domain.interactor." + impl)
                            .getDeclaredMethod("isStackable");
                    if (gate.getReturnType() != flow) continue;
                    hook(gate).intercept(chain -> {
                        Log.i(TAG, "Stacking available via " + impl);
                        return enabled;
                    });
                } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                    Log.w(TAG, impl, e);
                }
            }
            for (java.lang.reflect.Constructor<?> ctor : loader.loadClass(MOBILE + "ui.viewmodel.MobileIconsViewModel").getDeclaredConstructors())
                deoptimize(ctor);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            Log.w(TAG, "Stacking unavailable", e);
        }
    }

    private volatile int bars = 4;

    // Re-emit the subscription list on a style change. flatMapLatest rebuilds
    // the stacked model even if the radios have not emitted a new signal.
    private void installRefresh(ClassLoader loader, Class<?> flow, Object style) {
        try {
            Class<?> fn = loader.loadClass("kotlin.jvm.functions.Function3");
            Method combine = loader.loadClass("kotlinx.coroutines.flow.FlowKt")
                    .getDeclaredMethod("flowCombine", flow, flow, fn);
            combine.setAccessible(true);
            Object keepList = java.lang.reflect.Proxy.newProxyInstance(loader, new Class<?>[]{fn},
                    (proxy, method, args) -> {
                        switch (method.getName()) {
                            case "invoke": return args[0];
                            case "hashCode": return System.identityHashCode(proxy);
                            case "equals": return proxy == args[0];
                            default: return "StackedSignalRefresh";
                        }
                    });
            hook(combine).intercept(chain -> {
                Object fnArg = chain.getArg(2);
                if (fnArg != null && fnArg.getClass().getName().equals(MOBILE +
                        "ui.viewmodel.StackedMobileIconViewModelImpl$iconViewModelFlow$1")) {
                    Object[] args = chain.getArgs().toArray();
                    try {
                        args[0] = combine.invoke(null, args[0], style, keepList);
                        Log.i(TAG, "Style flow connected");
                    } catch (Exception e) { Log.w(TAG, "Style flow", e); }
                    return chain.proceed(args);
                }
                return chain.proceed();
            });
            for (Constructor<?> ctor : loader.loadClass(MOBILE +
                    "ui.viewmodel.StackedMobileIconViewModelImpl").getDeclaredConstructors()) deoptimize(ctor);
        } catch (Exception | LinkageError e) { Log.w(TAG, "Live style", e); }
    }

    private SharedPreferences preferences() {
        try {
            return getRemotePreferences(Config.PREFS_NAME);
        } catch (RuntimeException | LinkageError e) {
            Log.w(TAG, "Remote preferences unavailable", e);
            return null;
        }
    }

    private void installVisualMaster(SharedPreferences prefs) {
        Handler handler = new Handler(Looper.getMainLooper());
        handler.post(() -> {
            try {
                Context ctx = (Context) Class.forName("android.app.ActivityThread")
                        .getMethod("currentApplication").invoke(null);
                Runnable sync = () -> {
                    boolean enabled = Config.isVisualEffects(prefs);
                    Settings.Secure.putInt(ctx.getContentResolver(), Controls.VISUAL_MASTER, enabled ? 1 : 0);
                    Log.i(TAG, "Visual master=" + enabled);
                };
                sync.run();
                if (prefs != null) {
                    prefs.registerOnSharedPreferenceChangeListener((shared, key) -> {
                        if (Config.KEY_ENABLED.equals(key) || Config.KEY_VISUAL_EFFECTS.equals(key))
                            handler.post(sync);
                    });
                }
            } catch (Exception | LinkageError e) { Log.w(TAG, "Visual master sync", e); }
        });
    }

    private void observe(SharedPreferences prefs, Object flow, Object style) throws ReflectiveOperationException {
        Handler handler = new Handler(Looper.getMainLooper());
        Method update = flow.getClass().getMethod("setValue", Object.class);
        update.setAccessible(true);
        handler.post(() -> {
            try {
                Context ctx = (Context) Class.forName("android.app.ActivityThread")
                        .getMethod("currentApplication").invoke(null);
                ContentObserver observer = new ContentObserver(handler) {
                    @Override public void onChange(boolean self) {
                        try {
                            bars = Controls.read(ctx, Controls.FOUR) ? 4 : 5;
                            boolean on = Config.isStackedSignal(prefs) && Controls.read(ctx, Controls.STACK);
                            update.invoke(style, bars);
                            update.invoke(flow, on);
                            Log.i(TAG, "Stack=" + on + ", bars=" + bars);
                        } catch (Exception e) { Log.w(TAG, "Refresh", e); }
                    }
                };
                for (String key : new String[]{Controls.STACK, Controls.FOUR})
                    ctx.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(key), false, observer);
                if (prefs != null) {
                    prefs.registerOnSharedPreferenceChangeListener((shared, key) -> {
                        if (Config.KEY_ENABLED.equals(key) || Config.KEY_STACKED_SIGNAL.equals(key))
                            observer.onChange(false);
                    });
                }
                observer.onChange(false);
            } catch (Exception e) { Log.w(TAG, "Observer", e); }
        });
    }

    private void installBars(ClassLoader cl) throws ReflectiveOperationException {
        Class<?> dual = cl.loadClass(MOBILE + "ui.model.DualSim");
        Class<?> cell = cl.loadClass(MOBILE + "domain.model.SignalIconModel$CellularTypeIconModel$Cellular");
        Constructor<?> ctor = cell.getDeclaredConstructor(int.class, int.class, boolean.class, boolean.class);
        ctor.setAccessible(true);
        Field primary = field(dual, "primary"), secondary = field(dual, "secondary");
        Field level = field(cell, "level"), count = field(cell, "numberOfLevels");
        Field warn = field(cell, "showExclamationMark"), change = field(cell, "carrierNetworkChange");
        Method parse = cl.loadClass(MOBILE + "ui.model.DualSimKt").getDeclaredMethod("tryParseDualSim", java.util.List.class);
        hook(parse).intercept(chain -> {
            Object pair = chain.proceed();
            if (pair == null) return null;
            try {
                // Only replace the two icons in the newly created stacked model.
                int n = bars;
                for (Field side : new Field[]{primary, secondary}) {
                    Object old = side.get(pair);
                    int max = Math.max(1, count.getInt(old) - 1);
                    int value = Math.min(n, Math.max(0, Math.round(level.getInt(old) * (float)n / max)));
                    side.set(pair, ctor.newInstance(value, n + 1, warn.getBoolean(old), change.getBoolean(old)));
                }
            } catch (Exception e) { Log.w(TAG, "Signal model", e); }
            return pair;
        });
    }

    private static Field field(Class<?> type, String name) throws NoSuchFieldException {
        Field f = type.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private void installSlotOrder(ClassLoader loader) {
        try {
            Class<?> list = loader.loadClass("com.android.systemui.statusbar.phone.ui.StatusBarIconList");
            Class<?> slot = loader.loadClass(list.getName() + "$Slot");
            Field slots = field(list, "mSlots");
            Field name = field(slot, "mName");
            Constructor<?> create = slot.getDeclaredConstructor(String.class);
            create.setAccessible(true);
            hook(list.getDeclaredMethod("findOrInsertSlot", String.class)).intercept(chain -> {
                if ("stacked_mobile".equals(chain.getArg(0))) {
                    try {
                        // Insert only before the first holder is bound. Never move a live view.
                        java.util.ArrayList<?> items = (java.util.ArrayList<?>) slots.get(chain.getThisObject());
                        int wifi = -1;
                        for (int i = 0; i < items.size(); i++) {
                            Object key = name.get(items.get(i));
                            if ("stacked_mobile".equals(key)) return i;
                            if ("wifi".equals(key)) wifi = i;
                        }
                        if (wifi >= 0) {
                            @SuppressWarnings("unchecked")
                            java.util.ArrayList<Object> target = (java.util.ArrayList<Object>) items;
                            target.add(wifi, create.newInstance("stacked_mobile"));
                            Log.i(TAG, "Placed stacked_mobile before wifi");
                            return wifi;
                        }
                    } catch (Exception e) { Log.w(TAG, "Using stock slot order", e); }
                }
                return chain.proceed();
            });
        } catch (Exception | LinkageError e) { Log.w(TAG, "Slot order unavailable", e); }
    }

    // HyperOS status bar headers (CcFakeStatusBarIcons, CcStatusBarIcons, Keyguard/Shade headers)
    // drive icon colors via MiuiLightDarkIconManager -> ModernStatusBarView.onLightDarkTintChanged,
    // which dispatches to ModernStatusBarViewBinding.onDarkChanged(int, boolean, boolean).
    // AOSP's SingleBindableStatusBarComposeIconView binding (used by stacked_mobile) never overrides
    // MIUI's onDarkChanged and only listens to onIconTintChanged/onDecorTintChanged, leaving the
    // stacked signal icon stuck at its initial white (-1) during Control Center animations on light apps.
    private void installTintSync(ClassLoader loader) {
        try {
            Class<?> modern = loader.loadClass(
                    "com.android.systemui.statusbar.pipeline.shared.ui.view.ModernStatusBarView");
            Class<?> composeIcon = loader.loadClass(
                    "com.android.systemui.statusbar.pipeline.shared.ui.view.SingleBindableStatusBarComposeIconView");
            Class<?> ext = loader.loadClass("com.android.systemui.statusbar.DarkIconDispatcherExt");
            Class<?> bindingClass = loader.loadClass(
                    "com.android.systemui.statusbar.pipeline.shared.ui.binder.ModernStatusBarViewBinding");
            Field areasField = field(modern, "mAreas");
            Field tintField = field(modern, "mTint");
            Field intensityField = field(modern, "mDarkIntensity");
            Field bindingField = field(modern, "binding");
            Method extGetTint = ext.getDeclaredMethod(
                    "getTint", java.util.Collection.class, android.view.View.class, int.class);
            extGetTint.setAccessible(true);
            Method extGetDarkIntensity = ext.getDeclaredMethod(
                    "getDarkIntensity", java.util.ArrayList.class, android.view.View.class, float.class);
            extGetDarkIntensity.setAccessible(true);
            Method onIconTintChanged = bindingClass.getDeclaredMethod("onIconTintChanged", int.class, int.class);
            Method onDecorTintChanged = bindingClass.getDeclaredMethod("onDecorTintChanged", int.class);
            Method onLightDark = modern.getDeclaredMethod(
                    "onLightDarkTintChanged", int.class, int.class, boolean.class);
            hook(onLightDark).intercept(chain -> {
                Object result = chain.proceed();
                Object view = chain.getThisObject();
                if (!composeIcon.isInstance(view)) return result;
                try {
                    Object binding = bindingField.get(view);
                    if (binding == null) return result;
                    int lightColor = (Integer) chain.getArg(0);
                    int darkColor = (Integer) chain.getArg(1);
                    boolean useTint = (Boolean) chain.getArg(2);
                    Object areas = areasField.get(view);
                    int tintColor = (Integer) extGetTint.invoke(null, areas, view, tintField.getInt(view));
                    float intensity = (Float) extGetDarkIntensity.invoke(
                            null, areas, view, intensityField.getFloat(view));
                    int resolved = (useTint && tintColor != 0)
                            ? tintColor : (intensity == 0f ? lightColor : darkColor);
                    if (resolved == 0) return result;
                    onIconTintChanged.invoke(binding, resolved, resolved);
                    onDecorTintChanged.invoke(binding, resolved);
                } catch (Exception | LinkageError e) {
                    Log.w(TAG, "Stacked signal tint sync", e);
                }
                return result;
            });
            Log.i(TAG, "Stacked signal tint sync installed");
        } catch (Exception | LinkageError e) {
            Log.w(TAG, "Stacked signal tint sync unavailable", e);
        }
    }

    // MiuiStatusIconContainer runs Folme appear/disappear animations (alpha=0, scale=0.4, blur=30
    // via View.setMiSelfBlur) once Home screen status bar animations become active after unlock.
    // SingleBindableStatusBarComposeIconView hosts an async ComposeView whose size can be 0x0
    // during measurement/visibility changes; StatusBarIconAnimHelper.setBlurRadius skips
    // setMiSelfBlur(0) when width==0 || height==0 while resetting blurRadius=0, leaving the
    // native RenderNode permanently blurred (and/or stuck at alpha=0/scale=0.4) on Home screen.
    private void installAnimGuard(ClassLoader loader) {
        try {
            Class<?> modern = loader.loadClass(
                    "com.android.systemui.statusbar.pipeline.shared.ui.view.ModernStatusBarView");
            Class<?> composeIcon = loader.loadClass(
                    "com.android.systemui.statusbar.pipeline.shared.ui.view.SingleBindableStatusBarComposeIconView");
            Class<?> animCompanion = loader.loadClass(
                    "com.android.systemui.statusbar.anim.MiuiStatusBarIconAnimatorController$Companion");
            Class<?> folmeHandler = loader.loadClass(
                    "com.android.systemui.statusbar.anim.MiuiStatusBarIconAnimatorController$FolmeHandler");
            Class<?> folmeState = loader.loadClass(
                    "com.android.systemui.statusbar.anim.MiuiStatusBarFolmeViewState");

            hook(modern.getDeclaredMethod("setBlurRadius", int.class)).intercept(chain -> {
                if (composeIcon.isInstance(chain.getThisObject()) && (Integer) chain.getArg(0) != 0) {
                    return null;
                }
                return chain.proceed();
            });

            hook(animCompanion.getDeclaredMethod("initAppearAnimation", android.view.View.class))
                    .intercept(chain -> {
                        Object arg = chain.getArg(0);
                        if (composeIcon.isInstance(arg)) {
                            android.view.View v = (android.view.View) arg;
                            v.setAlpha(1.0f);
                            v.setScaleX(1.0f);
                            v.setScaleY(1.0f);
                            return null;
                        }
                        return chain.proceed();
                    });

            for (String m : new String[]{"appearAnimation", "hideIslandAnimation"}) {
                try {
                    deoptimize(folmeHandler.getDeclaredMethod(m, android.view.View.class, folmeState));
                } catch (ReflectiveOperationException | RuntimeException e) {
                    Log.w(TAG, "Deoptimize " + m, e);
                }
            }
            Log.i(TAG, "Stacked signal anim guard installed");
        } catch (Exception | LinkageError e) {
            Log.w(TAG, "Stacked signal anim guard unavailable", e);
        }
    }
}
