package io.github.kenner23016.roadguard.data.repository;

import io.github.kenner23016.roadguard.R;

import android.content.Context;
import android.content.SharedPreferences;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;
import java.util.HashMap;
import java.util.Map;

/** Borrador del perfil por UID, para recuperar registros incompletos tras fallos de red. */
public final class ProfileRecovery {
    private ProfileRecovery() {}

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("roadguard_profile_drafts", Context.MODE_PRIVATE);
    }

    public static void storeDraft(Context context, String uid, String name) {
        prefs(context).edit().putString(uid, name).apply();
    }

    public static void clearDraft(Context context, String uid) {
        prefs(context).edit().remove(uid).apply();
    }

    public static void retryIfNeeded(Context context, FirebaseUser user) {
        String uid = user.getUid();
        String pendingName = prefs(context).getString(uid, null);
        if (pendingName == null || user.getEmail() == null) return;
        Context appContext = context.getApplicationContext();
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        // SERVER evita decidir con un cache local incompleto; no pisar perfiles existentes.
        db.collection("usuarios")
                .document(uid)
                .get(Source.SERVER)
                .addOnSuccessListener(
                        snapshot -> {
                            if (snapshot.exists()) {
                                // Si había un cambio de nombre pendiente, se envía como merge.
                                Map<String, Object> patch = new HashMap<>();
                                patch.put("id", uid);
                                patch.put("nombreCompleto", pendingName);
                                patch.put("correo", user.getEmail());
                                patch.put("fechaActualizacion", FieldValue.serverTimestamp());
                                db.collection("usuarios")
                                        .document(uid)
                                        .set(
                                                patch,
                                                com.google.firebase.firestore.SetOptions.merge())
                                        .addOnSuccessListener(
                                                unused -> clearDraft(appContext, uid));
                            } else {
                                Map<String, Object> profile = new HashMap<>();
                                profile.put("id", uid);
                                profile.put("nombreCompleto", pendingName);
                                profile.put("correo", user.getEmail());
                                profile.put("fechaCreacion", FieldValue.serverTimestamp());
                                profile.put("fechaActualizacion", FieldValue.serverTimestamp());
                                db.collection("usuarios")
                                        .document(uid)
                                        .set(profile)
                                        .addOnSuccessListener(
                                                unused -> clearDraft(appContext, uid));
                            }
                        });
    }
}
