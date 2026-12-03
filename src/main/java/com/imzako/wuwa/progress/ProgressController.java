package com.imzako.wuwa.progress;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.imzako.wuwa.admin.ControlPanelController;
import com.imzako.wuwa.assets.AssetException;
import com.imzako.wuwa.progress.ProgressQueryService.ProgressSnapshot;

@RestController
@RequestMapping("/api/progress")
public class ProgressController {

    private final ProgressQueryService queries;

    public ProgressController(ProgressQueryService queries) {
        this.queries = queries;
    }

    @GetMapping
    ProgressSnapshot snapshot(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object uid = session == null ? null : session.getAttribute(ControlPanelController.SESSION_UID);
        if (!(uid instanceof Long value)) {
            throw new AssetException(HttpStatus.UNAUTHORIZED, "AUTH_REQUIRED", "请先登录控制面板");
        }
        return queries.snapshot(value);
    }
}
