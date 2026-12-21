package com.pasajes.legalizacion;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public final class AppUpdateService extends JobService {
    private static final String TAG = "AppUpdateService";
    private static final String RELEASE_URL =
            "https://api.github.com/repos/JohnAlexanderFernandez/Legalizaci-n-pasajes/releases/latest";
    private static final String CHANNEL_ID = "app_updates";
    private static final int PERIODIC_JOB_ID = 8201;
    private static final int NOTIFICATION_ID = 8202;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public static void schedulePeriodicCheck(Context context) {
        JobScheduler scheduler = context.getSystemService(JobScheduler.class);
        if (scheduler == null) {
            Log.e(TAG, "No se pudo programar la revisión de actualizaciones: JobScheduler no disponible.");
            return;
        }

        JobInfo job = new JobInfo.Builder(PERIODIC_JOB_ID,
                new ComponentName(context, AppUpdateService.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(TimeUnit.HOURS.toMillis(6), TimeUnit.HOURS.toMillis(1))
                .setPersisted(true)
                .build();
        if (scheduler.schedule(job) != JobScheduler.RESULT_SUCCESS) {
            Log.e(TAG, "No se pudo programar la revisión periódica de actualizaciones.");
        }
    }

    public static void checkForUpdates(Context context) {
        Context appContext = context.getApplicationContext();
        Thread checkThread = new Thread(() -> {
            try {
                checkLatestRelease(appContext);
            } catch (IOException | JSONException error) {
                Log.e(TAG, "No se pudo consultar la versión más reciente.", error);
            }
        }, "app-update-check");
        checkThread.start();
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        executor.execute(() -> {
            boolean retry = false;
            try {
                checkLatestRelease(this);
            } catch (IOException | JSONException error) {
                Log.e(TAG, "Falló la revisión periódica de actualizaciones.", error);
                retry = true;
            }
            jobFinished(params, retry);
        });
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }

    @Override
    public void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }

    private static void checkLatestRelease(Context context) throws IOException, JSONException {
        HttpURLConnection connection = (HttpURLConnection) new URL(RELEASE_URL).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(10000);
        connection.setRequestProperty("Accept", "application/vnd.github+json");
        connection.setRequestProperty("User-Agent", "LegalizacionPasajes-Android");
        try {
            int status = connection.getResponseCode();
            if (status == HttpURLConnection.HTTP_NOT_FOUND) {
                Log.i(TAG, "Aún no hay una publicación de Android disponible.");
                return;
            }
            if (status != HttpURLConnection.HTTP_OK) {
                throw new IOException("GitHub respondió HTTP " + status + ".");
            }

            StringBuilder response = new StringBuilder();
            try (InputStream input = connection.getInputStream();
                 BufferedReader reader = new BufferedReader(
                         new InputStreamReader(input, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }
            }
            notifyIfNewerVersion(context, new JSONObject(response.toString()));
        } finally {
            connection.disconnect();
        }
    }

    private static void notifyIfNewerVersion(Context context, JSONObject release)
            throws JSONException {
        String tag = release.getString("tag_name");
        int availableVersion;
        try {
            availableVersion = Integer.parseInt(tag.replaceFirst("^v", ""));
        } catch (NumberFormatException error) {
            Log.w(TAG, "Se ignoró la publicación con una etiqueta de versión inválida: " + tag);
            return;
        }

        long installedVersion;
        try {
            PackageInfo packageInfo = context.getPackageManager()
                    .getPackageInfo(context.getPackageName(), 0);
            installedVersion = packageInfo.getLongVersionCode();
        } catch (PackageManager.NameNotFoundException error) {
            Log.e(TAG, "No se pudo leer la versión instalada.", error);
            return;
        }
        if (availableVersion <= installedVersion) {
            return;
        }

        String downloadUrl = findApkDownloadUrl(release.optJSONArray("assets"));
        if (downloadUrl == null) {
            Log.w(TAG, "La publicación " + tag + " no incluye LegalizacionPasajes.apk.");
            return;
        }
        postUpdateNotification(context, tag, downloadUrl);
    }

    private static String findApkDownloadUrl(JSONArray assets) throws JSONException {
        if (assets == null) {
            return null;
        }
        for (int index = 0; index < assets.length(); index++) {
            JSONObject asset = assets.getJSONObject(index);
            if ("LegalizacionPasajes.apk".equals(asset.optString("name"))) {
                return asset.getString("browser_download_url");
            }
        }
        return null;
    }

    private static void postUpdateNotification(Context context, String tag, String downloadUrl) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) {
            Log.e(TAG, "No se pudo mostrar el aviso: NotificationManager no disponible.");
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            Log.i(TAG, "El usuario no autorizó las notificaciones de actualizaciones.");
            return;
        }

        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                "Actualizaciones de la aplicación", NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription("Avisos cuando haya una nueva versión de Legalización de pasajes.");
        manager.createNotificationChannel(channel);

        Intent downloadIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(downloadUrl));
        PendingIntent pendingIntent = PendingIntent.getActivity(context, 0, downloadIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification notification = new Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_update)
                .setContentTitle("Actualización disponible")
                .setContentText("La versión " + tag + " está lista para instalar.")
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build();
        manager.notify(NOTIFICATION_ID, notification);
    }
}
