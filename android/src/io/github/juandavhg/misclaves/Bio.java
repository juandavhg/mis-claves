package io.github.juandavhg.misclaves;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.CancellationSignal;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyPermanentlyInvalidatedException;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.concurrent.Executor;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Entrada con huella (o rostro, si el celular lo tiene como biometría "fuerte").
 *
 * La clave maestra se guarda cifrada con una llave AES del almacén seguro de Android
 * (Android Keystore). Esa llave no sale nunca del chip de seguridad y Android solo la deja
 * usar justo después de una huella válida. Si alguien registra una huella nueva en el
 * celular, la llave se invalida sola y hay que volver a entrar con la clave maestra.
 * Requiere Android 11 o más nuevo.
 */
final class Bio {
    interface Done { void done(boolean ok, String msg); }
    interface Got { void got(String password, String msg); }
    private interface Step { void ok(Cipher c) throws Exception; void fail(String msg); }

    private static final String ALIAS = "misclaves_huella";
    private static final String PREFS = "huella";
    private static final int AUTH = BiometricManager.Authenticators.BIOMETRIC_STRONG;

    private Bio() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static boolean available(Context c) {
        if (Build.VERSION.SDK_INT < 30) return false;
        BiometricManager bm = c.getSystemService(BiometricManager.class);
        return bm != null && bm.canAuthenticate(AUTH) == BiometricManager.BIOMETRIC_SUCCESS;
    }

    static boolean enabled(Context c) {
        return Build.VERSION.SDK_INT >= 30 && prefs(c).contains("ct");
    }

    static void disable(Context c) {
        prefs(c).edit().clear().commit();
        try {
            KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
            ks.load(null);
            ks.deleteEntry(ALIAS);
        } catch (Exception ignored) {
        }
    }

    static void enable(final Activity a, final String password, final Done d) {
        if (!available(a)) {
            d.done(false, "Este celular no tiene una huella registrada, o no es compatible.");
            return;
        }
        try {
            disable(a);
            KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
            kg.init(new KeyGenParameterSpec.Builder(ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .setUserAuthenticationRequired(true)
                    .setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
                    .setInvalidatedByBiometricEnrollment(true)
                    .build());
            SecretKey key = kg.generateKey();
            Cipher ci = Cipher.getInstance("AES/GCM/NoPadding");
            ci.init(Cipher.ENCRYPT_MODE, key);
            prompt(a, "Activar la huella", ci, new Step() {
                public void ok(Cipher c) throws Exception {
                    byte[] ct = c.doFinal(password.getBytes(StandardCharsets.UTF_8));
                    prefs(a).edit()
                            .putString("ct", Base64.encodeToString(ct, Base64.NO_WRAP))
                            .putString("iv", Base64.encodeToString(c.getIV(), Base64.NO_WRAP))
                            .commit();
                    d.done(true, "");
                }
                public void fail(String msg) {
                    disable(a);
                    d.done(false, msg);
                }
            });
        } catch (Exception e) {
            disable(a);
            d.done(false, "No se pudo activar la huella en este celular.");
        }
    }

    static void unlock(final Activity a, final Got g) {
        if (!enabled(a)) { g.got(null, "off"); return; }
        Cipher ci;
        final byte[] ct;
        try {
            ct = Base64.decode(prefs(a).getString("ct", ""), Base64.NO_WRAP);
            byte[] iv = Base64.decode(prefs(a).getString("iv", ""), Base64.NO_WRAP);
            KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
            ks.load(null);
            SecretKey key = (SecretKey) ks.getKey(ALIAS, null);
            if (key == null) throw new KeyPermanentlyInvalidatedException();
            ci = Cipher.getInstance("AES/GCM/NoPadding");
            ci.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, iv));
        } catch (KeyPermanentlyInvalidatedException e) {
            disable(a);
            g.got(null, "invalid");
            return;
        } catch (Exception e) {
            disable(a);
            g.got(null, "invalid");
            return;
        }
        prompt(a, "Mis Claves", ci, new Step() {
            public void ok(Cipher c) throws Exception {
                g.got(new String(c.doFinal(ct), StandardCharsets.UTF_8), "");
            }
            public void fail(String msg) {
                g.got(null, msg);
            }
        });
    }

    private static void prompt(Activity a, String title, Cipher ci, final Step step) {
        Executor ex = a.getMainExecutor();
        final boolean[] finished = {false};
        BiometricPrompt p = new BiometricPrompt.Builder(a)
                .setTitle(title)
                .setSubtitle("Ponga el dedo en el lector de huella")
                .setAllowedAuthenticators(AUTH)
                .setConfirmationRequired(false)
                .setNegativeButton("Usar clave maestra", ex, (dialog, which) -> {
                    if (!finished[0]) { finished[0] = true; step.fail("cancel"); }
                })
                .build();
        p.authenticate(new BiometricPrompt.CryptoObject(ci), new CancellationSignal(), ex,
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r) {
                        if (finished[0]) return;
                        finished[0] = true;
                        try {
                            step.ok(r.getCryptoObject().getCipher());
                        } catch (Exception e) {
                            step.fail("No se pudo leer. Entre con la clave maestra.");
                        }
                    }

                    @Override
                    public void onAuthenticationError(int code, CharSequence text) {
                        if (finished[0]) return;
                        finished[0] = true;
                        boolean canceled = code == BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED
                                || code == BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                                || code == 13; // botón "Usar clave maestra"
                        step.fail(canceled ? "cancel" : String.valueOf(text));
                    }
                });
    }
}
