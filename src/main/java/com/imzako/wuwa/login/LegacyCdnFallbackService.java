package com.imzako.wuwa.login;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.imzako.wuwa.config.WuwaProperties;

@Service
public class LegacyCdnFallbackService {

    private static final int MAX_METADATA_BYTES = 16 * 1024 * 1024;

    private final URI upstreamRoot;
    private final HttpClient httpClient;

    @Autowired
    public LegacyCdnFallbackService(WuwaProperties properties) {
        this(
                URI.create(properties.upstreamCdnUrl()),
                HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(10))
                        .followRedirects(HttpClient.Redirect.NORMAL)
                        .build());
    }

    LegacyCdnFallbackService(URI upstreamRoot, HttpClient httpClient) {
        String root = upstreamRoot.toString();
        this.upstreamRoot = URI.create(root.endsWith("/") ? root : root + "/");
        this.httpClient = httpClient;
    }

    public UpstreamResponse fetch(String requestPath, String range) throws IOException, InterruptedException {
        URI target = resolveTarget(requestPath);
        HttpRequest.Builder request = HttpRequest.newBuilder(target)
                .timeout(Duration.ofSeconds(30))
                .GET();
        if (range != null && !range.isBlank()) {
            request.header("Range", range);
        }

        HttpResponse<InputStream> response = httpClient.send(request.build(), HttpResponse.BodyHandlers.ofInputStream());
        byte[] body;
        try (InputStream input = response.body()) {
            body = input.readNBytes(MAX_METADATA_BYTES + 1);
        }
        if (body.length > MAX_METADATA_BYTES) {
            throw new IOException("Upstream metadata exceeds " + MAX_METADATA_BYTES + " bytes: " + target);
        }
        return new UpstreamResponse(response.statusCode(), body, response.headers().map(), target);
    }

    private URI resolveTarget(String requestPath) throws IOException {
        if (requestPath == null || requestPath.isBlank() || "/".equals(requestPath)
                || requestPath.startsWith("//") || requestPath.indexOf('\\') >= 0) {
            throw new IOException("Invalid CDN fallback path: " + requestPath);
        }

        String relative = requestPath.startsWith("/") ? requestPath.substring(1) : requestPath;
        URI relativeUri;
        try {
            relativeUri = URI.create(relative);
        } catch (IllegalArgumentException exception) {
            throw new IOException("Invalid CDN fallback path: " + requestPath, exception);
        }
        String decodedPath = relativeUri.getPath();
        if (relativeUri.isAbsolute() || relativeUri.getAuthority() != null
                || relativeUri.getQuery() != null || relativeUri.getFragment() != null
                || decodedPath == null || List.of(decodedPath.split("/", -1)).contains("..")) {
            throw new IOException("Invalid CDN fallback path: " + requestPath);
        }

        URI target = upstreamRoot.resolve(relativeUri).normalize();
        if (!Objects.equals(target.getScheme(), upstreamRoot.getScheme())
                || !Objects.equals(target.getAuthority(), upstreamRoot.getAuthority())
                || !target.getPath().startsWith(upstreamRoot.getPath())) {
            throw new IOException("CDN fallback escaped upstream root: " + requestPath);
        }
        return target;
    }

    public record UpstreamResponse(int status, byte[] body, Map<String, List<String>> headers, URI target) {
    }
}
