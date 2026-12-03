package com.imzako.wuwa.login;

import java.util.List;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.imzako.wuwa.config.WuwaProperties;

@RestController
class ForceUpdateController {

    private static final String NO_UPDATE_PAGE = """
            <!doctype html>
            <html lang="zh-Hans">
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width, initial-scale=1">
              <title>Wuthering Waves</title>
            </head>
            <body></body>
            </html>
            """;

    private final WuwaProperties properties;

    ForceUpdateController(WuwaProperties properties) {
        this.properties = properties;
    }

    @GetMapping(value = {
            "/force_update/UpdateDesc.html",
            "/force_update/UpdateJs.html"
    }, produces = MediaType.TEXT_HTML_VALUE)
    ResponseEntity<String> noPackageUpdate(HttpServletRequest request) {
        if (!isLoginPort(request)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .contentType(MediaType.TEXT_HTML)
                .body(NO_UPDATE_PAGE);
    }

    @GetMapping(value = "/force_update/OptionalUpdate.json", produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<OptionalUpdateResponse> noOptionalUpdate(HttpServletRequest request) {
        if (!isLoginPort(request)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new OptionalUpdateResponse(0, List.of()));
    }

    private boolean isLoginPort(HttpServletRequest request) {
        int port = request.getLocalPort();
        return port != properties.configPort() && port != properties.controlPort();
    }

    record OptionalUpdateResponse(long version, List<Object> packageConfig) {
    }
}
