package com.gungun.download;

import dev.brahmkshatriya.echo.common.clients.DownloadClient;
import dev.brahmkshatriya.echo.common.models.DownloadContext;
import dev.brahmkshatriya.echo.common.models.EchoMediaItem;
import dev.brahmkshatriya.echo.common.models.NetworkRequest;
import dev.brahmkshatriya.echo.common.models.Progress;
import dev.brahmkshatriya.echo.common.models.Streamable;
import dev.brahmkshatriya.echo.common.settings.Setting;
import dev.brahmkshatriya.echo.common.settings.Settings;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlinx.coroutines.flow.MutableStateFlow;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Lightweight DownloadClient implementation for Gungun.
 * Downloads direct HTTP audio streams without native FFmpeg dependencies.
 */
public final class GungunDownloadClient implements DownloadClient {

    private static final int CONNECT_TIMEOUT_MS = 15_000;
    private static final int READ_TIMEOUT_MS = 60_000;
    private static final int MAX_REDIRECTS = 5;
    private static final int BUFFER_SIZE = 32 * 1024;
    private static final String DEFAULT_USER_AGENT = "GungunMusic/1.0 (Android)";

    private Settings settings;

    public GungunDownloadClient() {
    }

    @Override
    public void setSettings(Settings settings) {
        this.settings = settings;
    }

    @Override
    public Object getSettingItems(Continuation<? super List<? extends Setting>> continuation) {
        return Collections.emptyList();
    }

    @Override
    public Object onInitialize(Continuation<? super Unit> continuation) {
        return Unit.INSTANCE;
    }

    @Override
    public Object onExtensionSelected(Continuation<? super Unit> continuation) {
        return Unit.INSTANCE;
    }

    @Override
    public Object getDownloadTracks(
            String id,
            EchoMediaItem item,
            EchoMediaItem context,
            Continuation<? super List<DownloadContext>> continuation
    ) {
        return Collections.emptyList();
    }

    @Override
    public int getConcurrentDownloads() {
        return 2;
    }

    @Override
    public Object selectServer(
            DownloadContext context,
            Continuation<? super Streamable> continuation
    ) {
        return null;
    }

    @Override
    public Object selectSources(
            DownloadContext context,
            Streamable.Media.Server server,
            Continuation<? super List<? extends Streamable.Source>> continuation
    ) {
        if (server == null || server.getSources() == null || server.getSources().isEmpty()) {
            return Collections.emptyList();
        }
        List<Streamable.Source.Http> audioCandidates = new ArrayList<>();
        List<Streamable.Source.Http> fallbackCandidates = new ArrayList<>();
        for (Streamable.Source source : server.getSources()) {
            if (source instanceof Streamable.Source.Http) {
                Streamable.Source.Http http = (Streamable.Source.Http) source;
                NetworkRequest req = http.getRequest();
                if (req == null || req.getUrl() == null) continue;
                String url = req.getUrl();
                if (!url.startsWith("https://") && !url.startsWith("http://")) continue;
                if (!http.isVideo() && !http.isLive()) {
                    audioCandidates.add(http);
                } else if (!http.isLive()) {
                    fallbackCandidates.add(http);
                }
            }
        }
        Comparator<Streamable.Source.Http> byQualityDesc =
                (a, b) -> Integer.compare(b.getQuality(), a.getQuality());
        audioCandidates.sort(byQualityDesc);
        fallbackCandidates.sort(byQualityDesc);

        if (!audioCandidates.isEmpty()) {
            return Collections.singletonList(audioCandidates.get(0));
        }
        if (!fallbackCandidates.isEmpty()) {
            return Collections.singletonList(fallbackCandidates.get(0));
        }
        return Collections.emptyList();
    }

    @Override
    public Object download(
            MutableStateFlow<Progress> progress,
            DownloadContext context,
            Streamable.Source source,
            Continuation<? super File> continuation
    ) {
        if (!(source instanceof Streamable.Source.Http)) {
            throw new IllegalArgumentException("Unsupported stream source type for download.");
        }
        Streamable.Source.Http httpSource = (Streamable.Source.Http) source;
        NetworkRequest request = httpSource.getRequest();
        if (request == null || request.getUrl() == null || request.getUrl().trim().isEmpty()) {
            throw new IllegalArgumentException("Missing download URL.");
        }
        try {
            return downloadHttp(progress, request);
        } catch (IOException e) {
            throw new RuntimeException(e.getMessage() != null ? e.getMessage() : "HTTP download failed", e);
        }
    }

    @Override
    public Object merge(
            MutableStateFlow<Progress> progress,
            DownloadContext context,
            List<? extends File> files,
            Continuation<? super File> continuation
    ) {
        if (files == null || files.isEmpty()) {
            throw new IllegalArgumentException("No files to merge.");
        }
        return files.get(0);
    }

    @Override
    public Object tag(
            MutableStateFlow<Progress> progress,
            DownloadContext context,
            File file,
            Continuation<? super File> continuation
    ) {
        return file;
    }

    private File downloadHttp(MutableStateFlow<Progress> progress, NetworkRequest request) throws IOException {
        String currentUrl = request.getUrl();
        Map<String, String> headers = request.getHeaders();
        HttpURLConnection conn = null;

        for (int redirectCount = 0; redirectCount <= MAX_REDIRECTS; redirectCount++) {
            URL url = new URL(currentUrl);
            conn = (HttpURLConnection) url.openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setRequestMethod("GET");

            boolean hasUserAgent = false;
            if (headers != null) {
                for (Map.Entry<String, String> entry : headers.entrySet()) {
                    String k = entry.getKey();
                    String v = entry.getValue();
                    if (k == null || v == null) continue;
                    if (k.equalsIgnoreCase("User-Agent")) hasUserAgent = true;
                    conn.setRequestProperty(k, v);
                }
            }
            if (!hasUserAgent) {
                conn.setRequestProperty("User-Agent", DEFAULT_USER_AGENT);
            }

            int code = conn.getResponseCode();
            if (code == HttpURLConnection.HTTP_MOVED_PERM
                    || code == HttpURLConnection.HTTP_MOVED_TEMP
                    || code == HttpURLConnection.HTTP_SEE_OTHER
                    || code == 307
                    || code == 308) {
                String location = conn.getHeaderField("Location");
                conn.disconnect();
                if (location == null || location.trim().isEmpty()) {
                    throw new IOException("Redirect without Location header (HTTP " + code + ").");
                }
                currentUrl = new URL(url, location).toString();
                continue;
            }

            if (code < 200 || code >= 300) {
                String msg = conn.getResponseMessage();
                conn.disconnect();
                throw new IOException("Download failed: HTTP " + code + (msg != null ? " " + msg : ""));
            }

            String contentType = conn.getContentType();
            String ext = guessExtension(contentType, currentUrl);
            long contentLength = conn.getContentLengthLong();
            File outFile = File.createTempFile("gungun_dl_", "." + ext);

            long downloaded = 0L;
            long startMs = System.currentTimeMillis();
            long lastEmitMs = 0L;
            byte[] buffer = new byte[BUFFER_SIZE];

            try (InputStream in = new BufferedInputStream(conn.getInputStream(), BUFFER_SIZE);
                 OutputStream out = new BufferedOutputStream(new FileOutputStream(outFile), BUFFER_SIZE)) {
                int read;
                while ((read = in.read(buffer)) != -1) {
                    out.write(buffer, 0, read);
                    downloaded += read;
                    long now = System.currentTimeMillis();
                    if (progress != null && (now - lastEmitMs >= 200L || read == 0)) {
                        long elapsedSec = Math.max(1L, (now - startMs) / 1000L);
                        long speed = downloaded / elapsedSec;
                        long pct = contentLength > 0L ? (downloaded * 100L) / contentLength : 0L;
                        progress.setValue(new Progress(contentLength, pct, speed));
                        lastEmitMs = now;
                    }
                }
                out.flush();
            } catch (IOException e) {
                outFile.delete();
                throw e;
            } finally {
                conn.disconnect();
            }

            if (downloaded <= 0L || !outFile.isFile() || outFile.length() == 0L) {
                outFile.delete();
                throw new IOException("Downloaded file was empty.");
            }
            if (progress != null) {
                long elapsedSec = Math.max(1L, (System.currentTimeMillis() - startMs) / 1000L);
                progress.setValue(new Progress(downloaded, 100L, downloaded / elapsedSec));
            }
            return outFile;
        }
        if (conn != null) conn.disconnect();
        throw new IOException("Too many redirects while downloading audio.");
    }

    static String guessExtension(String contentType, String url) {
        if (contentType != null) {
            String ct = contentType.toLowerCase(Locale.US);
            if (ct.contains("mpeg") || ct.contains("mp3")) return "mp3";
            if (ct.contains("webm")) return "webm";
            if (ct.contains("opus")) return "opus";
            if (ct.contains("ogg")) return "ogg";
            if (ct.contains("flac")) return "flac";
            if (ct.contains("mp4") || ct.contains("m4a") || ct.contains("aac")) return "m4a";
        }
        if (url != null) {
            String clean = url.toLowerCase(Locale.US).split("\\?")[0];
            if (clean.endsWith(".mp3")) return "mp3";
            if (clean.endsWith(".webm")) return "webm";
            if (clean.endsWith(".opus")) return "opus";
            if (clean.endsWith(".ogg")) return "ogg";
            if (clean.endsWith(".flac")) return "flac";
            if (clean.endsWith(".m4a") || clean.endsWith(".mp4")) return "m4a";
        }
        return "m4a";
    }
}
