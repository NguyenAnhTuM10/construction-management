package com.example.construction_management.security;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Chỉ có trong test: cố ý không khai báo quyền, để kiểm rằng như vậy thì bị từ chối. */
@RestController
@RequestMapping(UndeclaredEndpointController.PATH)
public class UndeclaredEndpointController {

    static final String PATH = "/test-only/undeclared";
    static final String SECRET = "du-lieu-khong-duoc-lo";

    @GetMapping
    public String read() {
        return SECRET;
    }

    @PostMapping
    public String write() {
        return SECRET;
    }
}
