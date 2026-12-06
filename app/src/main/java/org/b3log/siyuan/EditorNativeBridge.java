package org.b3log.siyuan;

import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

public final class EditorNativeBridge {
    private static final String NATIVE_NAME = "siyuanEditorNative";
    private static final Map<String, Method> METHODS = editorMethods();

    private final JSAndroid implementation;
    private final String capability = UUID.randomUUID().toString();

    EditorNativeBridge(final JSAndroid implementation) {
        this.implementation = implementation;
    }

    static void register(final WebView webView, final JSAndroid implementation) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            return;
        }

        final EditorNativeBridge bridge = new EditorNativeBridge(implementation);
        WebViewCompat.addDocumentStartJavaScript(webView, bridge.bootstrap(), Collections.singleton(ClipboardImagePolicy.ORIGIN));
        webView.addJavascriptInterface(bridge, NATIVE_NAME);
    }

    String bootstrap() {
        // 原生入口在所有框架中可见，只有本地编辑器或授权页的顶层脚本持有调用凭据。
        return String.format(Locale.ROOT, """
                (() => {
                    if (window !== window.top ||
                        !["/check-auth", "/stage/build/mobile/", "/stage/build/mobile/index.html",
                          "/stage/build/desktop/", "/stage/build/desktop/index.html"].includes(location.pathname)) return;
                    const native = window.siyuanEditorNative;
                    if (!native) return;
                    const invoke = native.invoke.bind(native);
                    const stringify = JSON.stringify;
                    const parse = JSON.parse;
                    const capability = %s;
                    const bridge = Object.create(null);
                    for (const name of %s) {
                        bridge[name] = (...args) => {
                            const result = invoke(capability, name, stringify(args));
                            if (result) return parse(result)[0];
                        };
                    }
                    Object.defineProperty(window, "JSAndroid", {value: Object.freeze(bridge)});
                })();
                """, JSONObject.quote(capability), new JSONArray(METHODS.keySet()));
    }

    @JavascriptInterface
    public String invoke(final String suppliedCapability, final String name, final String arguments) {
        if (suppliedCapability == null || suppliedCapability.length() != capability.length()
                || !MessageDigest.isEqual(capability.getBytes(StandardCharsets.UTF_8),
                suppliedCapability.getBytes(StandardCharsets.UTF_8)) || name == null || arguments == null) {
            return "";
        }
        final Method method = METHODS.get(name);
        if (method == null) {
            return "";
        }
        try {
            final JSONArray input = new JSONArray(arguments);
            final Class<?>[] types = method.getParameterTypes();
            if (input.length() != types.length) {
                return "";
            }
            final Object[] values = new Object[types.length];
            for (int i = 0; i < types.length; i++) {
                final Object value = input.get(i);
                if (types[i] == String.class && (value instanceof String || value == JSONObject.NULL)) {
                    values[i] = value == JSONObject.NULL ? null : value;
                } else if (types[i] == boolean.class && value instanceof Boolean) {
                    values[i] = value;
                } else if (types[i] == int.class && value instanceof Number number) {
                    values[i] = number.intValue();
                } else {
                    return "";
                }
            }
            final Object result = method.invoke(implementation, values);
            return method.getReturnType() == void.class ? "" : new JSONArray().put(result).toString();
        } catch (final ReflectiveOperationException | JSONException e) {
            Utils.logError("EditorNativeBridge", "native call failed: " + name, e);
            return "";
        }
    }

    private static Map<String, Method> editorMethods() {
        final Map<String, Method> methods = new TreeMap<>();
        for (final Method method : JSAndroid.class.getDeclaredMethods()) {
            if (method.isAnnotationPresent(JavascriptInterface.class)) {
                methods.put(method.getName(), method);
            }
        }
        return Collections.unmodifiableMap(methods);
    }
}
