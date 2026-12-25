package com.gungun.download;

import android.util.Log;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Lightweight DownloadClient implementation for Stealth.
 * Downloads direct HTTP audio streams with Range support and 403 fallback headers,
 * without native FFmpeg dependencies.
 */
public final class GungunDownloadClient implements DownloadClient {

    private static final String TAG = "GungunDownload";
    private static final int CONNECT_TIMEOUT_MS = 15_000;
    private static final int READ_TIMEOUT_MS = 60_000;
    private static final int MAX_REDIRECTS = 5;
    private static final int BUFFER_SIZE = 32 * 1024;
    private static final long CHUNK_SIZE_BYTES = 1024L * 1024L; // 1 MB chunks for Range downloads
    private static final String CHROME_UA =
            "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36";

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
        Comparator<Streamable.Source.Http> byM4aThenQuality = (a, b) -> {
            boolean aM4a = isPreferredM4a(a);
            boolean bM4a = isPreferredM4a(b);
            if (aM4a != bM4a) {
                return aM4a ? -1 : 1;
            }
            return Integer.compare(b.getQuality(), a.getQuality());
        };
        audioCandidates.sort(byM4aThenQuality);
        fallbackCandidates.sort(byM4aThenQuality);

        if (!audioCandidates.isEmpty()) {
            Streamable.Source.Http chosen = audioCandidates.get(0);
            logD("Selected source quality=" + chosen.getQuality()
                    + " m4aPreferred=" + isPreferredM4a(chosen)
                    + " title=" + chosen.getTitle()
                    + " host=" + safeHost(chosen.getRequest().getUrl()));
            return Collections.singletonList(chosen);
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
            return downloadWithFallbacks(progress, request);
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

    private File downloadWithFallbacks(MutableStateFlow<Progress> progress, NetworkRequest request) throws IOException {
        String url = request.getUrl();
        boolean isGoogleVideo = isGoogleVideoUrl(url);
        Map<String, String> originalHeaders = copyHeaders(request.getHeaders());

        logD("Starting download host=" + safeHost(url)
                + " isGoogleVideo=" + isGoogleVideo
                + " headerKeys=" + originalHeaders.keySet());

        List<Map<String, String>> attempts = new ArrayList<>();
        // Attempt 1: original headers (+ Accept/Identity + default UA if missing)
        attempts.add(buildHeaders(originalHeaders, null, false));
        // Attempt 2: with YouTube Music Referer/Origin + Chrome UA (common fix for 403 on googlevideo)
        if (isGoogleVideo) {
            attempts.add(buildHeaders(originalHeaders, CHROME_UA, true));
            // Attempt 3: clean headers with only Chrome UA (avoids mismatched source headers triggering 403)
            attempts.add(buildHeaders(Collections.emptyMap(), CHROME_UA, false));
        } else {
            attempts.add(buildHeaders(Collections.emptyMap(), CHROME_UA, false));
        }

        IOException lastError = null;
        for (int i = 0; i < attempts.size(); i++) {
            Map<String, String> hdrs = attempts.get(i);
            boolean useRange = isGoogleVideo;
            try {
                logD("Attempt #" + (i + 1) + " range=" + useRange + " keys=" + hdrs.keySet());
                return downloadSingleAttempt(progress, url, hdrs, useRange);
            } catch (HttpStatusException e) {
                lastError = e;
                logW("Attempt #" + (i + 1) + " failed HTTP " + e.statusCode + ": " + e.getMessage());
                if (e.statusCode != 403 && e.statusCode != 401 && e.statusCode != 416) {
                    throw e;
                }
            } catch (IOException e) {
                lastError = e;
                logW("Attempt #" + (i + 1) + " IO error: " + e.getMessage());
                if (i == attempts.size() - 1) throw e;
            }
        }
        throw lastError != null ? lastError : new IOException("Download failed.");
    }

    private File downloadSingleAttempt(
            MutableStateFlow<Progress> progress,
            String initialUrl,
            Map<String, String> headers,
            boolean useChunkedRange
    ) throws IOException {
        if (!useChunkedRange) {
            return downloadStream(progress, initialUrl, headers, null);
        }

        // First probe chunk: bytes=0-(CHUNK_SIZE-1)
        String firstRange = "bytes=0-" + (CHUNK_SIZE_BYTES - 1);
        HttpURLConnection conn = openFollowingRedirects(initialUrl, headers, firstRange);
        int code = conn.getResponseCode();
        String finalUrl = conn.getURL().toString();
        if (code < 200 || code >= 300) {
            String msg = conn.getResponseMessage();
            conn.disconnect();
            throw new HttpStatusException(code, "Download failed: HTTP " + code + (msg != null ? " " + msg : ""));
        }

        String contentType = conn.getContentType();
        String ext = guessExtension(contentType, finalUrl);
        long totalLength = parseTotalLength(conn, code);
        File outFile = File.createTempFile("gungun_dl_", "." + ext);
        long startMs = System.currentTimeMillis();
        long downloaded = 0L;

        try (OutputStream out = new BufferedOutputStream(new FileOutputStream(outFile), BUFFER_SIZE)) {
            downloaded += copyAndClose(conn, out, progress, totalLength, downloaded, startMs);

            // If server returned 206 Partial Content and we know total length, fetch remaining chunks
            if (code == HttpURLConnection.HTTP_PARTIAL && totalLength > 0L && downloaded < totalLength) {
                while (downloaded < totalLength) {
                    long end = Math.min(totalLength - 1, downloaded + CHUNK_SIZE_BYTES - 1);
                    String range = "bytes=" + downloaded + "-" + end;
                    HttpURLConnection nextConn = openFollowingRedirects(finalUrl, headers, range);
                    int nextCode = nextConn.getResponseCode();
                    if (nextCode != HttpURLConnection.HTTP_PARTIAL && nextCode != HttpURLConnection.HTTP_OK) {
                        String msg = nextConn.getResponseMessage();
                        nextConn.disconnect();
                        throw new HttpStatusException(nextCode, "Download failed at " + downloaded + ": HTTP " + nextCode + (msg != null ? " " + msg : ""));
                    }
                    long chunkBytes = copyAndClose(nextConn, out, progress, totalLength, downloaded, startMs);
                    if (chunkBytes <= 0L) break;
                    downloaded += chunkBytes;
                }
            }
            out.flush();
        } catch (IOException e) {
            outFile.delete();
            throw e;
        }

        if (downloaded <= 0L || !outFile.isFile() || outFile.length() == 0L) {
            outFile.delete();
            throw new IOException("Downloaded file was empty.");
        }
        if (progress != null) {
            long elapsedSec = Math.max(1L, (System.currentTimeMillis() - startMs) / 1000L);
            progress.setValue(new Progress(downloaded, 100L, downloaded / elapsedSec));
        }
        logD("Download complete file=" + outFile.getName() + " bytes=" + downloaded);
        return outFile;
    }

    private File downloadStream(
            MutableStateFlow<Progress> progress,
            String initialUrl,
            Map<String, String> headers,
            String rangeHeader
    ) throws IOException {
        HttpURLConnection conn = openFollowingRedirects(initialUrl, headers, rangeHeader);
        int code = conn.getResponseCode();
        String finalUrl = conn.getURL().toString();
        if (code < 200 || code >= 300) {
            String msg = conn.getResponseMessage();
            conn.disconnect();
            throw new HttpStatusException(code, "Download failed: HTTP " + code + (msg != null ? " " + msg : ""));
        }

        String contentType = conn.getContentType();
        String ext = guessExtension(contentType, finalUrl);
        long contentLength = conn.getContentLengthLong();
        File outFile = File.createTempFile("gungun_dl_", "." + ext);
        long startMs = System.currentTimeMillis();
        long downloaded;

        try (OutputStream out = new BufferedOutputStream(new FileOutputStream(outFile), BUFFER_SIZE)) {
            downloaded = copyAndClose(conn, out, progress, contentLength, 0L, startMs);
            out.flush();
        } catch (IOException e) {
            outFile.delete();
            throw e;
        }

        if (downloaded <= 0L || !outFile.isFile() || outFile.length() == 0L) {
            outFile.delete();
            throw new IOException("Downloaded file was empty.");
        }
        if (progress != null) {
            long elapsedSec = Math.max(1L, (System.currentTimeMillis() - startMs) / 1000L);
            progress.setValue(new Progress(downloaded, 100L, downloaded / elapsedSec));
        }
        logD("Download complete file=" + outFile.getName() + " bytes=" + downloaded);
        return outFile;
    }

    private HttpURLConnection openFollowingRedirects(
            String initialUrl,
            Map<String, String> headers,
            String rangeHeader
    ) throws IOException {
        String currentUrl = initialUrl;
        for (int redirectCount = 0; redirectCount <= MAX_REDIRECTS; redirectCount++) {
            URL url = new URL(currentUrl);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setRequestMethod("GET");

            for (Map.Entry<String, String> entry : headers.entrySet()) {
                conn.setRequestProperty(entry.getKey(), entry.getValue());
            }
            if (rangeHeader != null && !rangeHeader.isEmpty()) {
                conn.setRequestProperty("Range", rangeHeader);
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
            return conn;
        }
        throw new IOException("Too many redirects while downloading audio.");
    }

    private long copyAndClose(
            HttpURLConnection conn,
            OutputStream out,
            MutableStateFlow<Progress> progress,
            long totalLength,
            long alreadyDownloaded,
            long startMs
    ) throws IOException {
        long written = 0L;
        long lastEmitMs = 0L;
        byte[] buffer = new byte[BUFFER_SIZE];
        try (InputStream in = new BufferedInputStream(conn.getInputStream(), BUFFER_SIZE)) {
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
                written += read;
                long now = System.currentTimeMillis();
                if (progress != null && now - lastEmitMs >= 200L) {
                    long currentTotal = alreadyDownloaded + written;
                    long elapsedSec = Math.max(1L, (now - startMs) / 1000L);
                    long pct = totalLength > 0L ? Math.min(100L, (currentTotal * 100L) / totalLength) : 0L;
                    progress.setValue(new Progress(totalLength, pct, currentTotal / elapsedSec));
                    lastEmitMs = now;
                }
            }
        } finally {
            conn.disconnect();
        }
        return written;
    }

    private static long parseTotalLength(HttpURLConnection conn, int code) {
        if (code == HttpURLConnection.HTTP_PARTIAL) {
            String cr = conn.getHeaderField("Content-Range");
            if (cr != null) {
                int slash = cr.lastIndexOf('/');
                if (slash >= 0 && slash + 1 < cr.length()) {
                    String totalStr = cr.substring(slash + 1).trim();
                    if (!"*".equals(totalStr)) {
                        try {
                            return Long.parseLong(totalStr);
                        } catch (NumberFormatException ignored) {
                        }
                    }
                }
            }
        }
        return conn.getContentLengthLong();
    }

    private static Map<String, String> copyHeaders(Map<String, String> src) {
        Map<String, String> out = new LinkedHashMap<>();
        if (src == null) return out;
        for (Map.Entry<String, String> e : src.entrySet()) {
            if (e.getKey() != null && e.getValue() != null) {
                out.put(e.getKey(), e.getValue());
            }
        }
        return out;
    }

    private static Map<String, String> buildHeaders(
            Map<String, String> base,
            String overrideUserAgent,
            boolean addYtOriginReferer
    ) {
        Map<String, String> out = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : base.entrySet()) {
            String k = e.getKey();
            if (overrideUserAgent != null && k.equalsIgnoreCase("User-Agent")) continue;
            if (k.equalsIgnoreCase("Range")) continue;
            out.put(k, e.getValue());
        }
        if (overrideUserAgent != null) {
            out.put("User-Agent", overrideUserAgent);
        } else if (!containsHeaderIgnoreCase(out, "User-Agent")) {
            out.put("User-Agent", CHROME_UA);
        }
        if (!containsHeaderIgnoreCase(out, "Accept")) {
            out.put("Accept", "*/*");
        }
        if (!containsHeaderIgnoreCase(out, "Accept-Encoding")) {
            out.put("Accept-Encoding", "identity");
        }
        if (addYtOriginReferer) {
            if (!containsHeaderIgnoreCase(out, "Origin")) {
                out.put("Origin", "https://music.youtube.com");
            }
            if (!containsHeaderIgnoreCase(out, "Referer")) {
                out.put("Referer", "https://music.youtube.com/");
            }
        }
        return out;
    }

    private static boolean containsHeaderIgnoreCase(Map<String, String> map, String name) {
        for (String key : map.keySet()) {
            if (key.equalsIgnoreCase(name)) return true;
        }
        return false;
    }

    private static boolean isGoogleVideoUrl(String url) {
        if (url == null) return false;
        String lower = url.toLowerCase(Locale.US);
        return lower.contains("googlevideo.com") || lower.contains("youtube.com");
    }

    private static String safeHost(String url) {
        try {
            return new URL(url).getHost();
        } catch (Exception e) {
            return "unknown";
        }
    }

    private static void logD(String msg) {
        try {
            Log.d(TAG, msg);
        } catch (Throwable ignored) {
        }
    }

    private static void logW(String msg) {
        try {
            Log.w(TAG, msg);
        } catch (Throwable ignored) {
        }
    }

    private static final class HttpStatusException extends IOException {
        final int statusCode;

        HttpStatusException(int statusCode, String message) {
            super(message);
            this.statusCode = statusCode;
        }
    }

    private static boolean isPreferredM4a(Streamable.Source.Http source) {
        String url = source.getRequest() != null && source.getRequest().getUrl() != null
                ? source.getRequest().getUrl().toLowerCase(Locale.US)
                : "";
        String title = source.getTitle() != null ? source.getTitle().toLowerCase(Locale.US) : "";
        if (title.contains("m4a") || title.contains("mp4") || title.contains("aac")) return true;
        if (url.contains("mime=audio%2fmp4") || url.contains("mime=audio/mp4")) return true;
        if (url.contains("itag=140") || url.contains("itag=141") || url.contains("itag=139") || url.contains("itag=256") || url.contains("itag=258")) return true;
        String cleanPath = url.split("\\?")[0];
        return cleanPath.endsWith(".m4a") || cleanPath.endsWith(".mp4") || cleanPath.endsWith(".aac");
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
