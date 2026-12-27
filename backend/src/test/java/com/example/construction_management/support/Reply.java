package com.example.construction_management.support;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

/** Một response HTTP đã đọc hết thân. */
public record Reply(int status, String body) {

    private static final ObjectMapper JSON = new ObjectMapper();

    public JsonNode json() {
        try {
            return JSON.readTree(body);
        } catch (JsonProcessingException e) {
            throw new AssertionError("Thân response không phải JSON (status " + status + "): " + body, e);
        }
    }

    public JsonNode data() {
        return json().path("data");
    }

    public boolean is2xx() {
        return status / 100 == 2;
    }

    public static List<String> keys(JsonNode object) {
        List<String> keys = new ArrayList<>();
        object.fieldNames().forEachRemaining(keys::add);
        return keys;
    }

    @Override
    public String toString() {
        return status + " " + body;
    }
}
