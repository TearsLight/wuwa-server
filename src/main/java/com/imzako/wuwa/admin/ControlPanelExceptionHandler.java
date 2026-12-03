package com.imzako.wuwa.admin;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.imzako.wuwa.assets.AssetController;
import com.imzako.wuwa.assets.AssetException;
import com.imzako.wuwa.progress.ProgressController;

@RestControllerAdvice(assignableTypes = {
        ControlPanelController.class, AssetController.class, ProgressController.class
})
class ControlPanelExceptionHandler {

    @ExceptionHandler(AccountException.class)
    ResponseEntity<Map<String, String>> accountError(AccountException exception) {
        return ResponseEntity.status(exception.status())
                .body(Map.of("code", exception.code(), "message", exception.getMessage()));
    }

    @ExceptionHandler(AssetException.class)
    ResponseEntity<Map<String, String>> assetError(AssetException exception) {
        return ResponseEntity.status(exception.status())
                .body(Map.of("code", exception.code(), "message", exception.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Map<String, String>> validationError() {
        return ResponseEntity.badRequest()
                .body(Map.of("code", "INVALID_REQUEST", "message", "请检查邮箱和密码格式"));
    }
}
